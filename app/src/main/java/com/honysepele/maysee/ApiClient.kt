package com.honysepele.maysee

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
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

    private fun request(path: String): Request.Builder {
        require(BuildConfig.API_BASE.isNotBlank()) { "API_BASE belum diatur" }
        require(BuildConfig.API_TOKEN.isNotBlank()) { "API_TOKEN belum diatur" }
        return Request.Builder()
            .url("${BuildConfig.API_BASE.trimEnd('/')}/$path")
            .header(BuildConfig.API_HEADER, BuildConfig.API_TOKEN)
    }

    private fun execute(req: Request): String =
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("HTTP ${res.code}")
            res.body?.string().orEmpty()
        }

    suspend fun status(): ServerStatus = withContext(Dispatchers.IO) {
        parseStatus(execute(request("api/status").get().build()))
    }

    /** Endpoint perintah masih placeholder, sesuaikan dengan API server. */
    suspend fun command(cmd: String): String = withContext(Dispatchers.IO) {
        val body = JSONObject().put("command", cmd).toString()
            .toRequestBody("application/json".toMediaType())
        execute(request("api/command").post(body).build())
    }
}
