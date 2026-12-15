package com.honysepele.maysee

import androidx.lifecycle.ViewModel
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
                _state.update { it.copy(error = e.message ?: "Perintah gagal") }
            }
            fetch()
        }
    }
}
