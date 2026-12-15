package com.honysepele.maysee

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Semua nilai koneksi (API_BASE, API_TOKEN, API_HEADER) berasal dari BuildConfig,
 * yang diisi saat build dari GitHub Secrets atau local.properties.
 */
object ApiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json".toMediaType()

    private val privateHttps = Regex("^https://(192\\.168\\.|10\\.|127\\.|172\\.(1[6-9]|2\\d|3[01])\\.|localhost)")

    /**
     * Rapikan API_BASE:
     * - hapus spasi dan "/" di akhir
     * - buang "/api/status" atau "/api" kalau ikut tertulis
     * - tanpa skema -> http://
     * - https:// ke alamat jaringan lokal (server Flask polos tanpa TLS) -> http://
     */
    private fun normalizeBase(raw: String): String {
        var b = raw.trim().trimEnd('/')
        b = b.removeSuffix("/api/status").removeSuffix("/api").trimEnd('/')
        if (!b.startsWith("http://") && !b.startsWith("https://")) b = "http://$b"
        if (privateHttps.containsMatchIn(b)) b = "http://" + b.removePrefix("https://")
        return b
    }

    /** Buang spasi/baris baru, dan awalan "X-Token:" kalau ikut tertempel di secret. */
    private fun cleanToken(raw: String): String {
        var t = raw.trim()
        val prefix = BuildConfig.API_HEADER.trim() + ":"
        if (t.startsWith(prefix, ignoreCase = true)) t = t.substring(prefix.length).trim()
        return t
    }

    /**
     * Ringkasan konfigurasi yang tertanam di APK, untuk membantu mencari penyebab gagal.
     * Isi token tidak ditampilkan, hanya panjangnya.
     */
    fun diagnostics(): String {
        val token = cleanToken(BuildConfig.API_TOKEN)
        val warnings = buildList {
            if (BuildConfig.API_BASE.isBlank()) add("API_BASE kosong (secret belum terbaca saat build)")
            if (token.isBlank()) add("API_TOKEN kosong (secret belum terbaca saat build)")
            if (token.contains("sensor", ignoreCase = true)) add("token masih berisi kata 'sensor'")
            if (token.any { it.isWhitespace() }) add("token mengandung spasi")
            if (BuildConfig.API_BASE.isNotBlank() && !BuildConfig.API_BASE.contains(":9090")) {
                add("API_BASE tidak memuat port 9090")
            }
        }
        return buildString {
            append("Server: ${normalizeBase(BuildConfig.API_BASE)}")
            append("\nHeader: ${BuildConfig.API_HEADER.trim()} | Panjang token: ${token.length}")
            if (warnings.isNotEmpty()) append("\nPeriksa: ${warnings.joinToString("; ")}")
        }
    }

    private fun request(path: String): Request.Builder {
        require(BuildConfig.API_BASE.isNotBlank()) { "API_BASE belum diatur" }
        val token = cleanToken(BuildConfig.API_TOKEN)
        require(token.isNotBlank()) { "API_TOKEN belum diatur" }
        return Request.Builder()
            .url("${normalizeBase(BuildConfig.API_BASE)}/$path")
            .header(BuildConfig.API_HEADER.trim(), token)
    }

    /** optional = true: 404/501 dianggap fitur belum aktif di server. */
    private fun execute(req: Request, optional: Boolean = false): String =
        client.newCall(req).execute().use { res ->
            if (res.code == 401 || res.code == 403) {
                error("Token ditolak (HTTP ${res.code}). Periksa secret API_TOKEN dan API_HEADER")
            }
            if (optional && (res.code == 404 || res.code == 501)) throw NotActiveException()
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) error("HTTP ${res.code}: ${body.take(120)}")
            body
        }

    suspend fun status(): ServerStatus = withContext(Dispatchers.IO) {
        parseStatus(execute(request("api/status").get().build()))
    }

    /** Endpoint perintah masih placeholder, sesuaikan dengan API server. */
    suspend fun command(cmd: String): String = withContext(Dispatchers.IO) {
        val body = JSONObject().put("command", cmd).toString().toRequestBody(jsonType)
        execute(request("api/command").post(body).build())
    }

    // ---- Hosting & domain custom (lihat API.md) ----

    suspend fun domains(): List<DomainItem> = withContext(Dispatchers.IO) {
        parseDomains(execute(request("api/domains").get().build(), optional = true))
    }

    suspend fun addDomain(domain: String, target: String) {
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("domain", domain).put("target", target)
                .toString().toRequestBody(jsonType)
            execute(request("api/domains").post(body).build(), optional = true)
        }
    }

    suspend fun removeDomain(domain: String) {
        withContext(Dispatchers.IO) {
            val q = URLEncoder.encode(domain, "UTF-8")
            execute(request("api/domains?domain=$q").delete().build(), optional = true)
        }
    }

    suspend fun sites(): List<SiteItem> = withContext(Dispatchers.IO) {
        parseSites(execute(request("api/hosting").get().build(), optional = true))
    }
}
