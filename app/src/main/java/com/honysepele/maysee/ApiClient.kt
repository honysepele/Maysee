package com.honysepele.maysee

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.net.Proxy
import java.net.InetSocketAddress
import java.net.Authenticator
import java.net.PasswordAuthentication
import java.util.concurrent.TimeUnit

/**
 * Semua nilai koneksi (API_BASE, API_TOKEN, API_HEADER) berasal dari BuildConfig,
 * yang diisi saat build dari GitHub Secrets atau local.properties.
 */
data class ApiConnectionConfig(val base: String, val token: String, val header: String)
data class Socks5Config(
    val host: String = "",
    val port: Int = 1080,
    val username: String = "maysee",
    val password: String = "",
)

object ApiClient {
    @Volatile private var apiBase: String = BuildConfig.API_BASE.ifBlank { "http://127.0.0.1:9090" }
    @Volatile private var apiToken: String = BuildConfig.API_TOKEN
    @Volatile private var apiHeader: String = BuildConfig.API_HEADER.ifBlank { "X-Token" }

    fun initialize(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences("maysee_connection", Context.MODE_PRIVATE)
        apiBase = prefs.getString("api_base", null) ?: BuildConfig.API_BASE.ifBlank { "http://127.0.0.1:9090" }
        apiToken = prefs.getString("api_token", null) ?: BuildConfig.API_TOKEN
        apiHeader = prefs.getString("api_header", null) ?: BuildConfig.API_HEADER.ifBlank { "X-Token" }
    }

    fun currentConfig(): ApiConnectionConfig = ApiConnectionConfig(apiBase, apiToken, apiHeader)

    fun currentSocks5Config(context: Context): Socks5Config {
        val p = context.applicationContext.getSharedPreferences("maysee_connection", Context.MODE_PRIVATE)
        return Socks5Config(
            host = p.getString("socks_host", "").orEmpty(),
            port = p.getInt("socks_port", 1080),
            username = p.getString("socks_user", "maysee").orEmpty(),
            password = p.getString("socks_password", "").orEmpty(),
        )
    }

    fun saveSocks5Config(context: Context, config: Socks5Config) {
        require(config.host.isNotBlank()) { "Alamat proxy server wajib diisi" }
        require(config.port in 1..65535) { "Port proxy tidak valid" }
        require(config.username.isNotBlank() && config.password.isNotBlank()) {
            "Username dan password SOCKS5 wajib diisi"
        }
        context.applicationContext.getSharedPreferences("maysee_connection", Context.MODE_PRIVATE)
            .edit()
            .putString("socks_host", config.host.trim())
            .putInt("socks_port", config.port)
            .putString("socks_user", config.username.trim())
            .putString("socks_password", config.password)
            .apply()
    }

    /**
     * Tes koneksi internet keluar melalui SOCKS5 Maysee.
     * Hanya request milik aplikasi ini yang memakai proxy; bukan VPN seluruh perangkat.
     */
    suspend fun testSocks5(config: Socks5Config): String = withContext(Dispatchers.IO) {
        require(config.host.isNotBlank()) { "Alamat proxy belum diisi" }
        require(config.port in 1..65535) { "Port proxy tidak valid" }
        val proxy = Proxy(Proxy.Type.SOCKS, InetSocketAddress(config.host.trim(), config.port))
        synchronized(SOCKS_AUTH_LOCK) {
            val previous = Authenticator.getDefault()
            Authenticator.setDefault(object : Authenticator() {
                override fun getPasswordAuthentication(): PasswordAuthentication? {
                    return if (requestorType == RequestorType.PROXY &&
                        requestingHost.equals(config.host.trim(), ignoreCase = true) &&
                        requestingPort == config.port
                    ) PasswordAuthentication(config.username, config.password.toCharArray()) else null
                }
            })
            try {
                val proxyClient = OkHttpClient.Builder()
                    .proxy(proxy)
                    .connectTimeout(12, TimeUnit.SECONDS)
                    .readTimeout(12, TimeUnit.SECONDS)
                    .build()
                val req = Request.Builder().url("https://api.ipify.org").get().build()
                proxyClient.newCall(req).execute().use { response ->
                    if (!response.isSuccessful) error("Tes proxy gagal: HTTP ${response.code}")
                    val ip = response.body?.string()?.trim().orEmpty()
                    if (ip.isBlank()) error("Proxy tersambung tetapi IP keluar tidak terbaca")
                    "Internet melalui Maysee aktif. IP keluar: $ip"
                }
            } finally {
                Authenticator.setDefault(previous)
            }
        }
    }

    private val SOCKS_AUTH_LOCK = Any()

    fun saveConfig(context: Context, base: String, token: String, header: String = "X-Token") {
        val cleanBase = base.trim().trimEnd('/')
        val cleanHeader = header.trim().ifBlank { "X-Token" }
        require(cleanBase.isNotBlank()) { "Alamat API wajib diisi" }
        require(cleanHeader.matches(Regex("^[A-Za-z0-9-]{1,64}$"))) { "Nama header tidak valid" }
        context.applicationContext.getSharedPreferences("maysee_connection", Context.MODE_PRIVATE)
            .edit()
            .putString("api_base", cleanBase)
            .putString("api_token", token.trim())
            .putString("api_header", cleanHeader)
            .apply()
        apiBase = cleanBase
        apiToken = token.trim()
        apiHeader = cleanHeader
    }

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
        val prefix = apiHeader.trim() + ":"
        if (t.startsWith(prefix, ignoreCase = true)) t = t.substring(prefix.length).trim()
        return t
    }

    /**
     * Ringkasan konfigurasi yang tertanam di APK, untuk membantu mencari penyebab gagal.
     * Isi token tidak ditampilkan, hanya panjangnya.
     */
    fun diagnostics(): String {
        val token = cleanToken(apiToken)
        val warnings = buildList {
            if (apiBase.isBlank()) add("API_BASE kosong (secret belum terbaca saat build)")
            if (token.isBlank()) add("API_TOKEN kosong (secret belum terbaca saat build)")
            if (token.contains("sensor", ignoreCase = true)) add("token masih berisi kata 'sensor'")
            if (token.any { it.isWhitespace() }) add("token mengandung spasi")
            if (apiBase.isNotBlank() && !apiBase.contains(":9090")) {
                add("API_BASE tidak memuat port 9090")
            }
        }
        return buildString {
            append("Server: ${normalizeBase(apiBase)}")
            append("\nHeader: ${apiHeader.trim()} | Panjang token: ${token.length}")
            if (warnings.isNotEmpty()) append("\nPeriksa: ${warnings.joinToString("; ")}")
        }
    }

    private fun request(path: String, authenticated: Boolean = true): Request.Builder {
        require(apiBase.isNotBlank()) { "API_BASE belum diatur" }
        val builder = Request.Builder().url("${normalizeBase(apiBase)}/$path")
        if (authenticated) {
            val token = cleanToken(apiToken)
            require(token.isNotBlank()) { "Token diperlukan untuk fitur pengelolaan. Isi token server di Setting." }
            builder.header(apiHeader.trim(), token)
        }
        return builder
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
        parseStatus(execute(request("api/status", authenticated = false).get().build()))
    }

    /** Verify the user-entered token against a protected read-only endpoint. */
    suspend fun verifyToken(): String = withContext(Dispatchers.IO) {
        execute(request("api/auth/check").get().build())
        "Token valid — server berhasil diverifikasi."
    }

    /** Endpoint perintah masih placeholder, sesuaikan dengan API server. */
    suspend fun command(cmd: String): String = withContext(Dispatchers.IO) {
        val body = JSONObject().put("command", cmd).toString().toRequestBody(jsonType)
        execute(request("api/command").post(body).build())
    }

    // ---- Hosting & domain custom (lihat API.md) ----

    suspend fun domains(): List<DomainItem> = withContext(Dispatchers.IO) {
        // Public read-only listing; admin token is only required for mutations.
        parseDomains(execute(request("api/domains", authenticated = false).get().build(), optional = true))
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

    suspend fun uploadWebsite(context: Context, uri: Uri, siteName: String): String = withContext(Dispatchers.IO) {
        val cleanName = siteName.trim().ifBlank { "website" }
        require(cleanName.matches(Regex("^[A-Za-z0-9_-]{1,48}$"))) { "Nama situs hanya boleh huruf, angka, - dan _" }
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("File ZIP tidak dapat dibaca")
        require(bytes.isNotEmpty() && bytes.size <= 32 * 1024 * 1024) { "ZIP kosong atau lebih dari 32 MB" }
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("site_name", cleanName)
            .addFormDataPart("file", "$cleanName.zip", bytes.toRequestBody("application/zip".toMediaType()))
            .build()
        execute(request("api/hosting/upload").post(body).build())
    }

    suspend fun sites(): List<SiteItem> = withContext(Dispatchers.IO) {
        parseSites(execute(request("api/hosting", authenticated = false).get().build(), optional = true))
    }
}
