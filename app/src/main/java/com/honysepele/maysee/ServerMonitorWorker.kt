package com.honysepele.maysee

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class ServerMonitorWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        ApiClient.initialize(applicationContext)
        val prefs = applicationContext.getSharedPreferences("maysee_monitor", Context.MODE_PRIVATE)
        try {
            val status = ApiClient.status()
            val issues = buildList {
                status.services.filter { !it.second }.forEach { add("Layanan ${it.first} tidak aktif") }
                if (status.disk.percent >= 90.0) add("Penyimpanan hampir penuh (${status.disk.percent.toInt()}%)")
                if (status.ram.percent >= 90.0) add("RAM hampir penuh (${status.ram.percent.toInt()}%)")
                if (status.cpuPercent >= 95.0) add("CPU sangat tinggi (${status.cpuPercent.toInt()}%)")
            }
            val signature = issues.sorted().joinToString("|")
            val previous = prefs.getString("last_alert", "").orEmpty()
            if (signature != previous) {
                if (issues.isNotEmpty()) notify("Peringatan server Maysee", issues.joinToString("\n"))
                else if (previous.isNotBlank()) notify("Server Maysee pulih", "Layanan server kembali normal.")
                prefs.edit().putString("last_alert", signature).apply()
            }
            Result.success()
        } catch (e: Exception) {
            val message = "Server tidak dapat dijangkau: ${e.message ?: "koneksi gagal"}"
            if (prefs.getString("last_alert", "") != "UNREACHABLE") {
                notify("Server Maysee terkendala", message)
                prefs.edit().putString("last_alert", "UNREACHABLE").apply()
            }
            Result.retry()
        }
    }

    private fun notify(title: String, message: String) {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Pemantauan server", NotificationManager.IMPORTANCE_HIGH))
        }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message.replace('\n', ' '))
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        try { NotificationManagerCompat.from(applicationContext).notify(7310, notification) }
        catch (_: SecurityException) { }
    }

    companion object {
        private const val CHANNEL = "maysee_server_monitor"
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ServerMonitorWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "maysee-server-monitor", ExistingPeriodicWorkPolicy.UPDATE, request
            )
        }
    }
}
