package nl.carroautomotive.launcher.phone

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import nl.carroautomotive.launcher.CarroApp
import nl.carroautomotive.launcher.ui.components.Feedback
import nl.carroautomotive.launcher.ui.components.LocalFeedback
import nl.carroautomotive.launcher.ui.theme.CarroTheme

/**
 * Carro Telefoon: eigen app-icoon, maar in dezelfde installatie als de launcher.
 * Als standaard telefoon-app ontvangt hij ook alle Bluetooth-gesprekken (via [CarroInCallService]).
 */
class PhoneActivity : ComponentActivity() {

    private val repo by lazy { (application as CarroApp).phone }
    private var tab by mutableStateOf(PhoneTab.KEYPAD)
    private var prefill by mutableStateOf("")
    /** Alleen geopend voor een gesprek: na ophangen terug naar waar de bestuurder was (bijv. navigatie). */
    private var onlyForCall = false
    private var onlyForCallDecided = false

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { repo.refresh() }
    private val role = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        repo.refresh()
        if (!repo.isDefaultDialer()) toast("Carro is nog niet de standaard telefoon-app.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        handle(intent)
        val sound = (application as CarroApp).sound
        setContent {
            val contacts by repo.contacts.collectAsStateWithLifecycle()
            val recents by repo.recents.collectAsStateWithLifecycle()
            val phones by repo.phones.collectAsStateWithLifecycle()
            val status by repo.status.collectAsStateWithLifecycle()
            val calls by CallManager.calls.collectAsStateWithLifecycle()
            val audio by CallManager.audio.collectAsStateWithLifecycle()
            LaunchedEffect(calls.isEmpty()) {
                if (calls.isEmpty()) {
                    repo.refresh()
                    if (onlyForCall) { delay(900); finish() }
                }
            }
            BackHandler(enabled = calls.isEmpty()) { close() }
            CarroTheme {
                CompositionLocalProvider(LocalFeedback provides Feedback { sound.play(it) }) {
                    PhoneScreen(
                        PhoneUiState(status, contacts, recents, phones, calls, audio, System.currentTimeMillis()),
                        tab, { tab = it }, actions, prefill,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        repo.refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        // Alleen voor een gesprek geopend (en niet al open): na ophangen weer weg
        if (i?.getBooleanExtra(EXTRA_IN_CALL, false) == true) { if (!onlyForCallDecided) onlyForCall = true } else onlyForCall = false
        onlyForCallDecided = true
        val number = i?.data?.takeIf { it.scheme == "tel" }?.schemeSpecificPart
        when (i?.action) {
            Intent.ACTION_DIAL, Intent.ACTION_VIEW -> { tab = PhoneTab.KEYPAD; prefill = number.orEmpty() }
            Intent.ACTION_CALL -> number?.let { actions.call(it) }
        }
    }

    private fun close() {
        if (isTaskRoot) moveTaskToBack(true) else finish()
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    private fun start(i: Intent?) {
        i ?: return toast("Dit scherm is niet beschikbaar op deze headunit.")
        try { startActivity(i) } catch (e: ActivityNotFoundException) { toast("Openen mislukt.") } catch (e: SecurityException) { toast("Geen toegang tot dit scherm.") }
    }

    private val actions = object : PhoneActions {
        override fun close() = this@PhoneActivity.close()
        override fun call(number: String) {
            when (val r = repo.call(number)) {
                PhoneRepository.Placed.Ok -> Unit
                is PhoneRepository.Placed.Open -> start(r.intent)
                is PhoneRepository.Placed.Failed -> toast(r.message)
            }
        }
        override fun answer(id: Int) { CallManager.answer(id) }
        override fun reject(id: Int) { CallManager.reject(id) }
        override fun hangup(id: Int) { CallManager.hangup(id) }
        override fun hold(id: Int, on: Boolean) { CallManager.hold(id, on) }
        override fun dtmf(id: Int, digit: Char) { CallManager.dtmf(id, digit) }
        override fun setMuted(on: Boolean) { CallManager.setMuted(on) }
        override fun setViaPhone(on: Boolean) = CallManager.setViaPhone(on)
        override fun makeDefault() {
            val i = repo.dialerRoleIntent() ?: return toast("Carro is al de standaard telefoon-app.")
            runCatching { role.launch(i) }.onFailure { toast("Instellen lukt niet op deze headunit. Gebruik het PC-installatiescript.") }
        }
        override fun grantPermissions() {
            permissions.launch(
                arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.READ_CALL_LOG, Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE) +
                    (if (Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_CONNECT) else emptyArray()),
            )
        }
        override fun pair() = start(repo.pairIntent())
        override fun allowOverlay() = start(
            Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:$packageName")),
        )
        override fun openVendor(screen: PhoneActions.VendorScreen) {
            val v = repo.status.value.vendor ?: return toast("Geen Bluetooth-app van de headunit gevonden.")
            start(
                repo.open(
                    v,
                    when (screen) {
                        PhoneActions.VendorScreen.DIAL -> v.dial
                        PhoneActions.VendorScreen.CONTACTS -> v.contacts ?: v.dial
                        PhoneActions.VendorScreen.RECENTS -> v.recents ?: v.dial
                        PhoneActions.VendorScreen.DEVICES -> v.devices ?: v.dial
                        PhoneActions.VendorScreen.MUSIC -> v.music
                    },
                ),
            )
        }
    }

    companion object {
        const val EXTRA_IN_CALL = "nl.carroautomotive.launcher.IN_CALL"
    }
}
