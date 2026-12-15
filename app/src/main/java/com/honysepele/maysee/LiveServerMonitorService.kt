package com.honysepele.maysee

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Persistent foreground monitor. Observes the API; it cannot restart a Termux process. */
class LiveServerMonitorService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private lateinit var manager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        manager = getSystemService(NotificationManager::class.java)
        createChannel()
        startForeground(NOTIFICATION_ID, notification("Menghubungkan ke server…", false))
        monitorJob = scope.launch {
            var previousOnline: Boolean? = null
            while (isActive) {
                val result = try {
                    val started = System.nanoTime()
                    val status = ApiClient.status()
                    val latency = (System.nanoTime() - started) / 1_000_000
                    val proxy = status.services.firstOrNull { it.first.equals("proxy", true) }?.second
                    val tunnel = status.services.firstOrNull { it.first.equals("cloudflared", true) }?.second
                    val detail = buildString {
                        append("API aktif • ${latency} ms")
                        if (proxy != null) append(if (proxy) " • SOCKS5 aktif" else " • SOCKS5 mati")
                        if (tunnel != null) append(if (tunnel) " • Tunnel aktif" else " • Tunnel mati")
                    }
                    true to detail
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    false to "Server tidak terjangkau • ${e.message?.take(90) ?: "koneksi gagal"}"
                }
                val online = result.first
                manager.notify(NOTIFICATION_ID, notification(result.second, online))
                if (previousOnline != null && previousOnline != online) {
                    manager.notify(
                        EVENT_NOTIFICATION_ID,
                        NotificationCompat.Builder(this@LiveServerMonitorService, CHANNEL_ID)
                            .setSmallIcon(R.mipmap.ic_launcher)
                            .setContentTitle(if (online) "Maysee server pulih" else "Maysee server terputus")
                            .setContentText(if (online) "Koneksi server kembali aktif." else "Server tidak merespons. Periksa Termux.")
                            .setPriority(NotificationCompat.PRIORITY_HIGH)
                            .setAutoCancel(true)
                            .build()
                    )
                }
                previousOnline = online
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Maysee • Live server", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Notifikasi tetap untuk memantau koneksi server Maysee"
                    setShowBadge(false)
                }
            )
        }
    }

    private fun notification(detail: String, online: Boolean): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(if (online) "Maysee • Server ONLINE" else "Maysee • Memantau server")
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        monitorJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "maysee_live_server"
        private const val NOTIFICATION_ID = 7320
        private const val EVENT_NOTIFICATION_ID = 7321
        private const val POLL_INTERVAL_MS = 5_000L
    }
}
