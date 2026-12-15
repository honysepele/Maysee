package com.honysepele.maysee

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/** Satu jalur ke server: LAN, alamat tersimpan, atau tunnel Cloudflare. */
data class Route(val name: String, val base: String)

data class ProbeResult(val status: ServerStatus, val ms: Long)

/**
 * Penyambung otomatis. Urutan: LAN -> alamat tersimpan -> tunnel (akses luar jaringan).
 * URL tunnel dipelajari dari server saat tersambung lewat LAN, lalu dipakai saat HP
 * berada di luar jaringan server. Tidak mengubah ApiClient.
 */
object Connector {
    private const val PREFS = "maysee_connector"
    private const val KEY_TUNNEL = "tunnel_base"
    private const val KEY_LAN = "lan_base"

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(9, TimeUnit.SECONDS)
        .build()

    private val privateHttps =
        Regex("^https://(192\\.168\\.|10\\.|127\\.|172\\.(1[6-9]|2\\d|3[01])\\.|localhost)")

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Rapikan alamat: buang "/" akhir dan "/api/status", tambah skema, https ke IP lokal jadi http. */
    fun normalize(raw: String, defaultScheme: String = "http"): String {
        var b = raw.trim().trimEnd('/')
        b = b.removeSuffix("/api/status").removeSuffix("/api").trimEnd('/')
        if (b.isBlank()) return ""
        if (!b.startsWith("http://") && !b.startsWith("https://")) b = "$defaultScheme://$b"
        if (privateHttps.containsMatchIn(b)) b = "http://" + b.removePrefix("https://")
        return b
    }

    fun savedTunnel(ctx: Context): String = prefs(ctx).getString(KEY_TUNNEL, "").orEmpty()

    fun saveTunnel(ctx: Context, url: String) {
        val n = normalize(url, "https")
        if (n.isNotBlank()) prefs(ctx).edit().putString(KEY_TUNNEL, n).apply()
    }

    private fun label(base: String, fallback: String) =
        if (base.startsWith("https://")) "TUNNEL" else fallback

    fun routes(ctx: Context): List<Route> {
        val cfg = ApiClient.currentConfig()
        val list = mutableListOf<Route>()
        fun add(name: String, raw: String, scheme: String = "http") {
            val b = normalize(raw, scheme)
            if (b.isNotBlank()) list += Route(label(b, name), b)
        }
        add("LAN", BuildConfig.API_BASE)
        add("LAN", prefs(ctx).getString(KEY_LAN, "").orEmpty())
        add("TERSIMPAN", cfg.base)
        add("TUNNEL", savedTunnel(ctx), "https")
        return list.distinctBy { it.base }
    }

    /** Jadikan jalur ini alamat aktif aplikasi (ApiClient ikut memakainya). */
    fun adopt(ctx: Context, base: String) {
        if (!base.startsWith("https://")) prefs(ctx).edit().putString(KEY_LAN, base).apply()
        val c = ApiClient.currentConfig()
        runCatching { ApiClient.saveConfig(ctx, base, c.token, c.header) }
    }

    /** Tes GET /api/status ke jalur tertentu dan ukur latensinya. */
    suspend fun probe(base: String): ProbeResult = withContext(Dispatchers.IO) {
        val cfg = ApiClient.currentConfig()
        val rb = Request.Builder().url("$base/api/status").get()
        val token = cfg.token.trim()
        if (token.isNotBlank()) rb.header(cfg.header.trim().ifBlank { "X-Token" }, token)
        val t0 = System.nanoTime()
        client.newCall(rb.build()).execute().use { res ->
            if (res.code == 401 || res.code == 403) error("token ditolak (HTTP ${res.code})")
            if (!res.isSuccessful) error("HTTP ${res.code}")
            val body = res.body?.string().orEmpty()
            ProbeResult(parseStatus(body), (System.nanoTime() - t0) / 1_000_000)
        }
    }

    fun describe(e: Throwable): String = when (e) {
        is SocketTimeoutException -> "timeout, server tidak membalas"
        is ConnectException -> "tidak bisa terhubung (satu Wi-Fi dengan server?)"
        is UnknownHostException -> "alamat tidak ditemukan"
        is SSLException -> "TLS gagal (cek http atau https)"
        else -> e.message?.take(100) ?: e::class.java.simpleName
    }
}
