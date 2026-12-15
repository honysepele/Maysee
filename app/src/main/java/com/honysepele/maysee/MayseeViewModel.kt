package com.honysepele.maysee

import androidx.lifecycle.ViewModel
import android.content.Context
import android.net.Uri
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class UiState(
    val status: ServerStatus? = null,
    val message: String? = null,
    val error: String? = null,
    val loading: Boolean = true,
)

class MayseeViewModel : ViewModel() {
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _hosting = MutableStateFlow(HostingState())
    val hosting: StateFlow<HostingState> = _hosting.asStateFlow()

    init {
        // Polling otomatis tiap 5 detik
        viewModelScope.launch {
            while (isActive) {
                fetch()
                delay(5_000)
            }
        }
    }

    private suspend fun fetch() {
        try {
            val s = ApiClient.status()
            _state.update { it.copy(status = s, error = null, loading = false) }
        } catch (e: Exception) {
            // Sertakan diagnosa konfigurasi agar penyebab gagal terlihat di layar
            val msg = "${e.message ?: "Gagal terhubung"}\n${ApiClient.diagnostics()}"
            _state.update { it.copy(error = msg, loading = false) }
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
                e.message ?: "Gagal"
            }
            _hosting.update { it.copy(busy = false, message = msg) }
            reloadHosting()
        }
    }
}
