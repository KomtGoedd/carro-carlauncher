package nl.carroautomotive.launcher.carplay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Houdt bij of er een telefoon aan de USB-poort hangt (iPhone → CarPlay, Android → Android Auto).
 * Bij aansluiten komt er een event, zodat het startscherm ZLink/CPLink automatisch kan openen.
 */
class CarPlayRepository(private val context: Context) {

    private val usb: UsbManager? = context.getSystemService(UsbManager::class.java)

    private val _phone = MutableStateFlow<PhoneProjection.Phone?>(null)
    val phone: StateFlow<PhoneProjection.Phone?> = _phone.asStateFlow()

    private val _attached = MutableSharedFlow<PhoneProjection.Phone>(extraBufferCapacity = 1)
    /** Telefoon zojuist aangesloten. */
    val attached: SharedFlow<PhoneProjection.Phone> = _attached.asSharedFlow()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val device = i.usbDevice() ?: return rescan()
            val kind = PhoneProjection.classifyUsb(device.vendorId, device.productId) ?: return
            when (i.action) {
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    _phone.value = kind
                    _attached.tryEmit(kind)
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> rescan()
            }
        }
    }

    init {
        runCatching {
            context.registerReceiver(
                receiver,
                IntentFilter().apply {
                    addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                    addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
                },
            )
        }
        rescan()
    }

    fun rescan() {
        _phone.value = runCatching {
            usb?.deviceList?.values?.firstNotNullOfOrNull { PhoneProjection.classifyUsb(it.vendorId, it.productId) }
        }.getOrNull()
    }

    private fun Intent.usbDevice(): UsbDevice? =
        if (Build.VERSION.SDK_INT >= 33) getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
        else @Suppress("DEPRECATION") getParcelableExtra(UsbManager.EXTRA_DEVICE)
}
