package io.github.nutthawutkongsopa.ultrakaraoke

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.PowerManager

/**
 * Keeps the phone awake enough to answer the player while the screen is off or another app is in front: without it
 * Android stops the pings, and the player hangs up after 20 s. The connection itself lives in `RemoteModel`.
 */
class KeepAlive : Service() {
    private var release = {}

    override fun onBind(intent: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "การเชื่อมต่อ", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, packageManager.getLaunchIntentForPackage(packageName), PendingIntent.FLAG_IMMUTABLE)
        val note = Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("รีโมตทำงานอยู่").setContentText("แตะเพื่อเปิดรีโมต").setContentIntent(open).setOngoing(true).build()
        // refused when the app has already left the screen
        if (runCatching { startForeground(1, note) }.isFailure) return stopSelf()

        val cpu = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ultrakaraoke:link")
        @Suppress("DEPRECATION") // its successor only works while the screen is on
        val wifi = (applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager)
            .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "ultrakaraoke:link")
        cpu.acquire() // `RemoteModel` ends this service, at the latest HIDDEN_MS after leaving the screen
        wifi.acquire()
        release = {
            if (cpu.isHeld) cpu.release()
            if (wifi.isHeld) wifi.release()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_NOT_STICKY

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "link"
        /** How long the connection is kept while the app is not on screen. */
        const val HIDDEN_MS = 60 * 60_000L
    }
}
