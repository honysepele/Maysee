package com.honysepele.maysee.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.honysepele.maysee.ApiClient
import com.honysepele.maysee.MayseeViewModel
import kotlinx.coroutines.launch

@Composable
internal fun SettingsTab(vm: MayseeViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved = ApiClient.currentConfig()
    var base by rememberSaveable { mutableStateOf(saved.base) }
    var token by rememberSaveable { mutableStateOf(saved.token) }
    var header by rememberSaveable { mutableStateOf(saved.header) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var connecting by rememberSaveable { mutableStateOf(false) }
    var connected by rememberSaveable { mutableStateOf(false) }

    GlassCard(Modifier.fillMaxWidth()) {
        SectionTitle("Sambungan server", "Cukup isi alamat server lalu tekan Sambungkan.")
        SettingsField(base, {
            base = it
            connected = false
        }, "Alamat server (URL / IP)", KeyboardType.Uri)
        Text(
            "HP yang sama: http://127.0.0.1:9090\nHP lain satu Wi-Fi: http://IP-LAN:9090\nDari jaringan lain: URL HTTPS Cloudflare yang ditampilkan di Termux.",
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 10.dp),
        )
        GlassTextButton(
            label = if (connecting) "Mengambil URL tunnel..." else "Ambil URL tunnel dari server",
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            enabled = !connecting,
        ) {
            scope.launch {
                connecting = true
                message = null
                try {
                    val current = ApiClient.status()
                    val publicUrl = current.tunnelUrl.trim()
                    if (publicUrl.isBlank()) error("URL tunnel belum tersedia. Jalankan maysee di HP server dan tunggu Cloudflare ONLINE.")
                    ApiClient.saveConfig(context, publicUrl, token, header)
                    base = publicUrl
                    ApiClient.status()
                    connected = true
                    message = "BERHASIL: URL publik Hybrid Yaksa Network tersimpan otomatis."
                    vm.refresh()
                } catch (e: Exception) {
                    message = "Gagal mengambil URL tunnel: ${e.message ?: "periksa server"}"
                } finally {
                    connecting = false
                }
            }
        }
        GlassTextButton(
            label = if (connecting) "Menghubungkan..." else "Sambungkan & simpan",
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            enabled = base.isNotBlank() && !connecting,
        ) {
            scope.launch {
                connecting = true
                message = null
                connected = false
                try {
                    ApiClient.saveConfig(context, base, token, header)
                    ApiClient.status()
                    connected = true
                    message = "BERHASIL: server terbaca. Dashboard dapat memantau server."
                    vm.refresh()
                } catch (e: Exception) {
                    message = "Belum tersambung: ${e.message ?: "periksa URL dan koneksi internet"}"
                } finally {
                    connecting = false
                }
            }
        }
        Text(
            if (connected) "● SERVER TERHUBUNG" else "○ Menunggu sambungan",
            color = if (connected) Mint else Color.White.copy(alpha = 0.75f),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 12.dp),
        )
        message?.let {
            Text(it, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }

    GlassCard(Modifier.fillMaxWidth()) {
        SectionTitle("Token admin (opsional)", "Dashboard pemantauan tidak memerlukan token. Token hanya untuk fitur API yang dilindungi.")
        SettingsField(token, { token = it }, "API Token", KeyboardType.Password, secret = true)
        SettingsField(header, { header = it }, "Nama header (default X-Token)")
        GlassTextButton(
            label = "Simpan token admin",
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            enabled = !connecting,
        ) {
            try {
                ApiClient.saveConfig(context, base, token, header)
                message = "Token admin disimpan di perangkat."
            } catch (e: Exception) {
                message = e.message ?: "Gagal menyimpan token"
            }
        }
    }

    GlassCard(Modifier.fillMaxWidth()) {
        SectionTitle("Akses dari luar jaringan")
        Text(
            "Tekan Ambil URL tunnel dari server untuk mengambil dan menyimpan URL publik secara otomatis. HP server harus sudah menjalankan maysee dan Cloudflare Tunnel ONLINE. Quick Tunnel dapat mengganti URL saat dimulai ulang; ambil ulang jika alamat berubah. Ini akses HTTP/API, bukan VPN seluruh perangkat.",
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun SettingsField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    keyboard: KeyboardType = KeyboardType.Text,
    secret: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 13.sp) },
        singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = Color.White.copy(alpha = 0.8f),
            unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
            focusedLabelColor = Color.White,
            unfocusedLabelColor = Color.White.copy(alpha = 0.6f),
            cursorColor = Color.White,
        ),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    )
}
