package com.honysepele.maysee

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UiState(
    val output: String = "Memuat...",
    val error: String? = null,
    val loading: Boolean = false,
)

class MayseeViewModel : ViewModel() {
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() = launchCall { ApiClient.status() }

    fun command(cmd: String) = launchCall { ApiClient.command(cmd) }

    private fun launchCall(block: suspend () -> String) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val result = block()
                _state.value = UiState(output = result.ifBlank { "OK" })
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: "Gagal terhubung") }
            }
        }
    }
}
