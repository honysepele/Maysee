package com.honysepele.maysee

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogLevel { INFO, RUN, OK, FAIL }

data class LogLine(val level: LogLevel, val text: String, val time: String)

data class UiState(
    val status: ServerStatus? = null,
    val message: String? = null,
    val error: String? = null,
    val loading: Boolean = true,
    /** Layar loading ASCII tampil selama true. */
    val booting: Boolean = true,
    /** Urutan boot selesai (berhasil atau gagal). */
    val bootDone: Boolean = false,
    val connected: Boolean = false,
    /** LAN, TERSIMPAN, atau TUNNEL. */
    val mode: String = "",
    val latencyMs: Long = 0,
    val progress: Float = 0f,
    val log: List<LogLine> = emptyList(),
    /** null = belum diuji, true = API terjangkau lewat tunnel. */
    val tunnelReady: Boolean? = null,
)

class MayseeViewModel(app: Application) : AndroidViewModel(app) {
    private val appCtx: Context get() = getApplication<Application>().applicationContext
    private val clock = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _hosting = MutableStateFlow(HostingState())
    val hosting: StateFlow<HostingState> = _hosting.asStateFlow()

    init {
        viewModelScope.launch {
            boot()
            pollLoop()
        }
    }

    // ---- Log & progres ----

    private fun log(level: LogLevel, text: String) {
        val line = LogLine(level, text, clock.format(Date()))
        _state.update { it.copy(log = (it.log + line).takeLast(200)) }
    }

    private fun progress(p: Float) {
        _state.update { it.copy(progress = p) }
    }

    // ---- Boot & penyambungan ----

    private suspend fun boot() {
        _state.update {
            it.copy(
                booting = true, bootDone = false, connected = false, loading = true,
                error = null, log = emptyList(), progress = 0f,
            )
        }
        val cfg = ApiClient.currentConfig()
        log(LogLevel.INFO, "maysee boot v1.0")
        log(LogLevel.RUN, "baca konfigurasi")
        progress(0.1f)
        log(LogLevel.OK, "header : ${cfg.header}")
        log(
            if (cfg.token.isBlank()) LogLevel.FAIL else LogLevel.OK,
            "token  : ${cfg.token.ifBlank { "(kosong)" }}",
        )
        val ok = tryRoutes()
        progress(1f)
        if (ok) {
            log(LogLevel.OK, "ONLINE via ${_state.value.mode}")
            delay(1200)
            _state.update { it.copy(booting = false, bootDone = true) }
        } else {
            log(LogLevel.FAIL, "semua jalur gagal")
            _state.update { it.copy(bootDone = true, loading = false) }
        }
    }

    /** Coba tiap jalur berurutan. Berhenti di jalur pertama yang membalas. */
    private suspend fun tryRoutes(): Boolean {
        val routes = Connector.routes(appCtx)
        if (routes.isEmpty()) {
            log(LogLevel.FAIL, "belum ada alamat server (isi di Setting atau tempel URL tunnel)")
            return false
        }
        routes.forEach { log(LogLevel.INFO, "jalur  : ${it.name}  ${it.base}") }
        for ((i, r) in routes.withIndex()) {
            progress(0.2f + 0.7f * i / routes.size)
            log(LogLevel.RUN, "cek ${r.name} ${r.base}/api/status")
            try {
                val p = Connector.probe(r.base)
                log(LogLevel.OK, "${r.name} terhubung (${p.ms} ms)")
                log(LogLevel.OK, "host   : ${p.status.hostname}")
                Connector.adopt(appCtx, r.base)
                _state.update {
                    it.copy(
                        status = p.status, mode = r.name, latencyMs = p.ms,
                        connected = true, loading = false, error = null,
                    )
                }
                val tunnel = p.status.tunnelUrl.trim()
                if (tunnel.isNotBlank()) {
                    Connector.saveTunnel(appCtx, tunnel)
                    log(LogLevel.INFO, "tunnel : $tunnel")
                    if (r.name != "TUNNEL") viewModelScope.launch { checkTunnel(tunnel) }
                }
                return true
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                log(LogLevel.FAIL, "${r.name}: ${Connector.describe(e)}")
            }
        }
        return false
    }

    /** Uji apakah API juga terjangkau lewat tunnel (syarat akses dari luar jaringan). */
    private suspend fun checkTunnel(url: String) {
        log(LogLevel.RUN, "uji akses luar jaringan via tunnel")
        try {
            val p = Connector.probe(Connector.normalize(url, "https"))
            log(LogLevel.OK, "tunnel siap (${p.ms} ms): bisa diakses dari luar jaringan")
            _state.update { it.copy(tunnelReady = true) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            log(LogLevel.FAIL, "tunnel belum meneruskan API: ${Connector.describe(e)}")
            _state.update { it.copy(tunnelReady = false) }
        }
    }

    private suspend fun pollLoop() {
        var fails = 0
        while (currentCoroutineContext().isActive) {
            delay(5_000)
            if (_state.value.booting) continue
            try {
                val t0 = System.nanoTime()
                val s = ApiClient.status()
                val ms = (System.nanoTime() - t0) / 1_000_000
                fails = 0
                _state.update {
                    it.copy(status = s, error = null, loading = false, connected = true, latencyMs = ms)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                fails++
                if (fails >= 2) {
                    fails = 0
                    log(LogLevel.INFO, "sambungan terputus, mencari jalur lain")
                    if (!tryRoutes()) {
                        _state.update { it.copy(connected = false, error = "Server tidak terjangkau") }
                    }
                }
            }
        }
    }

    fun retry() {
        viewModelScope.launch { boot() }
    }

    /** Dipakai dari layar loading saat di luar jaringan: simpan URL tunnel lalu sambungkan ulang. */
    fun useTunnel(url: String) {
        viewModelScope.launch {
            Connector.saveTunnel(appCtx, url)
            boot()
        }
    }

    // ---- Refresh & perintah ----

    private suspend fun fetch() {
        try {
            val t0 = System.nanoTime()
            val s = ApiClient.status()
            val ms = (System.nanoTime() - t0) / 1_000_000
            _state.update {
                it.copy(status = s, error = null, loading = false, connected = true, latencyMs = ms)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            _state.update { it.copy(error = e.message ?: "Gagal terhubung", loading = false) }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            fetch()
        }
    }

    fun command(cmd: String) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, message = null) }
            try {
                val r = ApiClient.command(cmd)
                _state.update { it.copy(message = r.ifBlank { "OK" }) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _state.update { it.copy(error = e.message ?: "Perintah gagal") }
            }
            fetch()
        }
    }

    // ---- Hosting & domain custom ----

    fun loadHosting() {
        viewModelScope.launch { reloadHosting() }
    }

    private suspend fun reloadHosting() {
        val d = load { ApiClient.domains() }
        val s = load { ApiClient.sites() }
        _hosting.update { it.copy(domains = d, sites = s) }
    }

    private suspend fun <T> load(block: suspend () -> T): Feature<T> = try {
        Feature.Ready(block())
    } catch (e: NotActiveException) {
        Feature.NotActive
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Feature.Error(e.message ?: "Gagal memuat")
    }

    fun addDomain(domain: String, target: String) = mutate {
        ApiClient.addDomain(domain, target)
        "Domain $domain ditambahkan"
    }

    fun uploadWebsite(context: Context, uri: Uri, siteName: String) = mutate {
        ApiClient.uploadWebsite(context, uri, siteName)
    }

    fun removeDomain(domain: String) = mutate {
        ApiClient.removeDomain(domain)
        "Domain $domain dihapus"
    }

    private fun mutate(block: suspend () -> String) {
        viewModelScope.launch {
            _hosting.update { it.copy(busy = true, message = null) }
            val msg = try {
                block()
            } catch (e: NotActiveException) {
                "Fitur belum aktif di server"
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                e.message ?: "Gagal"
            }
            _hosting.update { it.copy(busy = false, message = msg) }
            reloadHosting()
        }
    }
}
