package nl.carroautomotive.launcher.phone

import android.Manifest
import android.annotation.SuppressLint
import android.app.role.RoleManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.Settings
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@Immutable
data class Contact(val id: Long, val name: String, val number: String, val starred: Boolean, val photo: Uri?)

@Immutable
data class BtPhone(val address: String, val name: String, val connected: Boolean)

@Immutable
data class PhoneStatus(
    val route: CallRoute = CallRoute.NONE,
    val isDefaultDialer: Boolean = false,
    val btPhoneAccounts: Int = 0,
    val vendor: VendorBt.Screens? = null,
    val contactsAllowed: Boolean = false,
    val callLogAllowed: Boolean = false,
    val canCall: Boolean = false,
    val bluetoothOn: Boolean = false,
    /** Toestemming 'boven andere apps': belscherm als venster boven de fabriekspopup. */
    val overlayAllowed: Boolean = false,
)

/**
 * Alles wat Carro Telefoon nodig heeft: contacten en recente oproepen (die Android via PBAP van de
 * gekoppelde telefoon binnenhaalt), gekoppelde telefoons, en hoe we bellen (Android of de app van de fabrikant).
 */
class PhoneRepository(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pm = context.packageManager
    private val telecom = context.getSystemService(TelecomManager::class.java)
    val hfp = HfpClient(context).also { CallManager.hfp = it }

    private val _contacts = MutableStateFlow<List<Contact>>(emptyList())
    val contacts: StateFlow<List<Contact>> = _contacts.asStateFlow()

    private val _recents = MutableStateFlow<List<CallEntry>>(emptyList())
    val recents: StateFlow<List<CallEntry>> = _recents.asStateFlow()

    private val _phones = MutableStateFlow<List<BtPhone>>(emptyList())
    val phones: StateFlow<List<BtPhone>> = _phones.asStateFlow()

    private val _status = MutableStateFlow(PhoneStatus())
    val status: StateFlow<PhoneStatus> = _status.asStateFlow()

    private var observing = false
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = refresh()
    }

    init {
        CallManager.nameLookup = { n -> _contacts.value.firstOrNull { PhoneNumbers.same(it.number, n) }?.name }
    }

    private fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    fun refresh() {
        scope.launch {
            _status.value = computeStatus()
            if (granted(Manifest.permission.READ_CONTACTS)) _contacts.value = loadContacts()
            if (granted(Manifest.permission.READ_CALL_LOG)) _recents.value = loadRecents()
            _phones.value = loadPhones()
            if (!observing) startObserving()
        }
    }

    /** Huidige toestand, direct berekend (ook gebruikt door de probleemoplosser in Dev Settings). */
    fun computeStatus(): PhoneStatus {
        val vendor = detectVendor()
        val isDefault = isDefaultDialer()
        val accounts = btPhoneAccounts().size
        return PhoneStatus(
            route = CallRoute.choose(isDefault, accounts, vendor, hfp = hfp.available),
            isDefaultDialer = isDefault,
            btPhoneAccounts = accounts,
            vendor = vendor,
            contactsAllowed = granted(Manifest.permission.READ_CONTACTS),
            callLogAllowed = granted(Manifest.permission.READ_CALL_LOG),
            canCall = granted(Manifest.permission.CALL_PHONE),
            bluetoothOn = runCatching { adapter()?.isEnabled == true }.getOrDefault(false),
            overlayAllowed = Settings.canDrawOverlays(context),
        )
    }

    private fun startObserving() {
        val cr = context.contentResolver
        runCatching {
            if (granted(Manifest.permission.READ_CONTACTS)) cr.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, observer)
            if (granted(Manifest.permission.READ_CALL_LOG)) cr.registerContentObserver(CallLog.Calls.CONTENT_URI, true, observer)
            observing = true
        }
    }

    // ------------------------------------------------------------------ data

    private fun loadContacts(): List<Contact> = runCatching {
        val cols = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.STARRED,
            ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI,
        )
        val out = LinkedHashMap<String, Contact>()
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI, cols, null, null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE NOCASE ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(1)?.trim().orEmpty()
                val number = c.getString(2)?.trim().orEmpty()
                if (name.isEmpty() || number.isEmpty()) continue
                val key = name + "|" + (PhoneNumbers.variants(number).lastOrNull() ?: number)
                if (key in out) continue
                out[key] = Contact(c.getLong(0), name, number, c.getInt(3) == 1, c.getString(4)?.let(Uri::parse))
            }
        }
        out.values.toList()
    }.getOrDefault(emptyList())

    private fun loadRecents(): List<CallEntry> = runCatching {
        val out = ArrayList<CallEntry>()
        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.TYPE, CallLog.Calls.DATE, CallLog.Calls.DURATION),
            null, null, "${CallLog.Calls.DATE} DESC",
        )?.use { c ->
            while (c.moveToNext() && out.size < 200) {
                val type = when (c.getInt(2)) {
                    CallLog.Calls.OUTGOING_TYPE -> CallEntry.Type.OUTGOING
                    CallLog.Calls.MISSED_TYPE -> CallEntry.Type.MISSED
                    CallLog.Calls.REJECTED_TYPE, CallLog.Calls.BLOCKED_TYPE -> CallEntry.Type.REJECTED
                    else -> CallEntry.Type.INCOMING
                }
                out += CallEntry(c.getString(0).orEmpty(), c.getString(1), type, c.getLong(3), c.getLong(4))
            }
        }
        out
    }.getOrDefault(emptyList())

    private fun adapter(): BluetoothAdapter? = context.getSystemService(BluetoothManager::class.java)?.adapter

    @SuppressLint("MissingPermission")
    private fun loadPhones(): List<BtPhone> = runCatching {
        val a = adapter() ?: return emptyList()
        a.bondedDevices.orEmpty()
            .filter { d -> d.bluetoothClass?.majorDeviceClass?.let { it == android.bluetooth.BluetoothClass.Device.Major.PHONE } ?: true }
            .map { d -> BtPhone(d.address, d.name ?: d.address, isConnected(d)) }
            .sortedWith(compareByDescending<BtPhone> { it.connected }.thenBy { it.name.lowercase() })
    }.getOrDefault(emptyList())

    /** BluetoothDevice.isConnected() is verborgen API, maar op elke Android-versie aanwezig. */
    private fun isConnected(d: BluetoothDevice): Boolean =
        runCatching { d.javaClass.getMethod("isConnected").invoke(d) as Boolean }.getOrDefault(false)

    // ------------------------------------------------------------------ route

    fun isDefaultDialer(): Boolean = runCatching { telecom?.defaultDialerPackage == context.packageName }.getOrDefault(false)

    /** Telefoonaccounts die Android aanmaakt voor een gekoppelde telefoon (HFP-client). */
    @SuppressLint("MissingPermission")
    private fun btPhoneAccounts(): List<PhoneAccountHandle> = runCatching {
        telecom?.callCapablePhoneAccounts.orEmpty().filter { h ->
            val p = h.componentName.packageName.lowercase()
            p.contains("bluetooth") || h.componentName.className.lowercase().contains("hfp")
        }
    }.getOrDefault(emptyList())

    fun detectVendor(): VendorBt.Screens? = VendorBt.knownPackages.firstNotNullOfOrNull { pkg ->
        runCatching {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES)
            VendorBt.detect(pkg, info.activities.orEmpty().filter { it.exported }.map { it.name })
        }.getOrNull()
    }

    /** Vraag Android om Carro de standaard telefoon-app te maken. */
    fun dialerRoleIntent(): Intent? = when {
        Build.VERSION.SDK_INT >= 29 -> context.getSystemService(RoleManager::class.java)
            ?.takeIf { it.isRoleAvailable(RoleManager.ROLE_DIALER) && !it.isRoleHeld(RoleManager.ROLE_DIALER) }
            ?.createRequestRoleIntent(RoleManager.ROLE_DIALER)
        else -> @Suppress("DEPRECATION") Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER)
            .putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
    }

    // ------------------------------------------------------------------ acties

    sealed interface Placed {
        data object Ok : Placed
        data class Open(val intent: Intent) : Placed
        data class Failed(val message: String) : Placed
    }

    /** Bel een nummer langs de beste beschikbare route. */
    @SuppressLint("MissingPermission")
    fun call(raw: String): Placed {
        val number = PhoneNumbers.dialable(raw) ?: return Placed.Failed("Ongeldig nummer")
        val s = _status.value
        val uri = Uri.fromParts("tel", number, null)
        if (s.route == CallRoute.HFP) {
            if (hfp.device() == null) return Placed.Failed("Geen telefoon verbonden voor bellen. Verbind je telefoon via Bluetooth.")
            return if (hfp.dial(number)) Placed.Ok else Placed.Failed("Bellen via Bluetooth lukte niet.")
        }
        if (s.route == CallRoute.ANDROID && granted(Manifest.permission.CALL_PHONE)) {
            return runCatching {
                val extras = android.os.Bundle()
                btPhoneAccounts().firstOrNull()?.let { extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, it) }
                telecom!!.placeCall(uri, extras)
                Placed.Ok
            }.getOrElse { Placed.Failed("Bellen mislukt: ${it.message}") }
        }
        s.vendor?.let { v ->
            // Eerst: kan de app van de fabrikant direct een nummer kiezen?
            listOf(Intent.ACTION_CALL, Intent.ACTION_DIAL).forEach { action ->
                val i = Intent(action, uri).setPackage(v.pkg)
                if (action == Intent.ACTION_CALL && !granted(Manifest.permission.CALL_PHONE)) return@forEach
                if (i.resolveActivity(pm) != null) return Placed.Open(i)
            }
            open(v, v.dial)?.let { return Placed.Open(it) }
        }
        return Placed.Failed("Geen telefoon verbonden. Koppel je telefoon via Apparaten.")
    }

    fun open(v: VendorBt.Screens, activity: String?): Intent? =
        activity?.let { Intent().setComponent(ComponentName(v.pkg, it)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

    /** Koppelscherm: dat van de fabrikant (koppelt ook voor bellen), anders Android. */
    fun pairIntent(): Intent =
        _status.value.vendor?.let { open(it, it.devices) } ?: Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
