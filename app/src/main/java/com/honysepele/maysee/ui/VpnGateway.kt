package com.honysepele.maysee.ui

import android.app.Activity
import android.content.Context
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.honysepele.maysee.ui.Mint
import com.honysepele.maysee.ui.Coral
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream

private object MayseeWireGuard {
    @Volatile var connected = false
        private set
    @Volatile var backend: GoBackend? = null

    private val tunnel = object : Tunnel {
        override fun getName(): String = "maysee"
        override fun onStateChange(newState: Tunnel.State) {
            connected = newState == Tunnel.State.UP
        }
    }

    fun connect(context: Context, profile: String) {
        val config = ByteArrayInputStream(profile.toByteArray(Charsets.UTF_8)).use { Config.parse(it) }
        val engine = backend ?: GoBackend(context.applicationContext).also { backend = it }
        engine.setState(tunnel, Tunnel.State.UP, config)
        connected = engine.getState(tunnel) == Tunnel.State.UP
    }

    fun disconnect(context: Context) {
        val engine = backend ?: GoBackend(context.applicationContext).also { backend = it }
        engine.setState(tunnel, Tunnel.State.DOWN, null)
        connected = false
    }
}

@Composable
internal fun VpnGatewayCard() {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("maysee_wireguard", Context.MODE_PRIVATE) }
    var profile by remember { mutableStateOf(prefs.getString("client_profile", "").orEmpty()) }
    var connected by remember { mutableStateOf(MayseeWireGuard.connected) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Impor profil WireGuard dari VPS untuk mulai.") }
    var pendingProfile by remember { mutableStateOf<String?>(null) }

    fun startConnection(text: String) {
        if (busy) return
        busy = true
        message = "Mengaktifkan VPN..."
        scope.launch {
            try {
                withContext(Dispatchers.IO) { MayseeWireGuard.connect(context, text) }
                prefs.edit().putString("client_profile", text).apply()
                profile = text
                connected = true
                message = "VPN tersambung melalui WireGuard."
            } catch (e: Exception) {
                connected = false
                message = "Gagal menyambungkan: ${e.message ?: "periksa profil dan endpoint VPS"}"
            } finally {
                busy = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val requested = pendingProfile
        pendingProfile = null
        if (result.resultCode == Activity.RESULT_OK && requested != null) {
            startConnection(requested)
        } else {
            message = "Izin VPN tidak diberikan."
        }
    }

    ColumnCompat {
        Text("Maysee VPN Gateway", fontWeight = FontWeight.SemiBold)
        Text(
            if (connected) "Status: TERHUBUNG" else "Status: BELUM TERHUBUNG",
            color = if (connected) Mint else Coral,
        )
        OutlinedTextField(
            value = profile,
            onValueChange = { profile = it },
            modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
            label = { Text("Profil WireGuard (.conf)") },
            placeholder = { Text("[Interface] ... [Peer] ...") },
            minLines = 7,
            maxLines = 12,
        )
        Text(message, color = Color.White.copy(alpha = 0.78f))
        RowCompat {
            Button(
                enabled = !busy && !connected && profile.isNotBlank(),
                onClick = {
                    val intent = VpnService.prepare(context)
                    if (intent != null) {
                        if (activity == null) {
                            message = "Buka Maysee dari layar aplikasi untuk memberi izin VPN."
                        } else {
                            pendingProfile = profile
                            permissionLauncher.launch(intent)
                        }
                    } else {
                        startConnection(profile)
                    }
                },
            ) { Text(if (busy) "Memproses..." else "Hubungkan VPN") }
            OutlinedButton(
                enabled = !busy && connected,
                onClick = {
                    busy = true
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { MayseeWireGuard.disconnect(context) }
                            connected = false
                            message = "VPN diputus."
                        } catch (e: Exception) {
                            message = "Gagal memutus VPN: ${e.message}"
                        } finally {
                            busy = false
                        }
                    }
                },
            ) { Text("Putuskan") }
        }
        Text(
            "Profil berisi private key dan disimpan lokal di penyimpanan privat aplikasi. Jangan bagikan profil ini.",
            color = Color.White.copy(alpha = 0.62f),
        )
    }
}

// Keep this small card consistent with the existing glass layout without adding a nested card.
@Composable
private fun ColumnCompat(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    androidx.compose.foundation.layout.Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
private fun RowCompat(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    androidx.compose.foundation.layout.Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

