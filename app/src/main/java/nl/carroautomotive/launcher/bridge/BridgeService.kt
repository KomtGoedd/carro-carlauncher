package nl.carroautomotive.launcher.bridge

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder

/** Houdt de BridgeServer draaiend als voorgrond-dienst zodat Android hem niet afsluit. */
class BridgeService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val pin = intent?.getStringExtra(EXTRA_PIN) ?: PIN
        if (server == null) server = BridgeServer(applicationContext, pin).also { it.start() }
        startForeground(1, notification(pin))
        return START_STICKY
    }

    override fun onDestroy() {
        server?.stop(); server = null
        super.onDestroy()
    }

    private fun notification(pin: String): Notification {
        val ch = "carro_bridge"
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(ch, "Carro Bridge", NotificationManager.IMPORTANCE_LOW),
            )
        }
        val ip = wifiIp(this) ?: "?"
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, ch) else @Suppress("DEPRECATION") Notification.Builder(this)
        return b.setContentTitle("Carro Bridge actief")
            .setContentText("Open op je pc: http://$ip:8080  ·  pin $pin")
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setOngoing(true).build()
    }

    companion object {
        const val EXTRA_PIN = "pin"
        @Volatile var server: BridgeServer? = null
        val PIN: String get() = server?.pin ?: "0000"

        fun wifiIp(context: Context): String? = runCatching {
            @Suppress("DEPRECATION")
            val ip = (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).connectionInfo.ipAddress
            if (ip == 0) null else "${ip and 0xff}.${ip shr 8 and 0xff}.${ip shr 16 and 0xff}.${ip shr 24 and 0xff}"
        }.getOrNull()
    }
}
