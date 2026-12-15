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
import com.honysepele.maysee.Socks5Config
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
    val savedProxy = ApiClient.currentSocks5Config(context)
    var proxyHost by rememberSaveable { mutableStateOf(savedProxy.host) }
    var proxyPort by rememberSaveable { mutableStateOf(savedProxy.port.toString()) }
    var proxyUser by rememberSaveable { mutableStateOf(savedProxy.username) }
    var proxyPassword by rememberSaveable { mutableStateOf(savedProxy.password.ifBlank { saved.token }) }
    var proxyTesting by rememberSaveable { mutableStateOf(false) }
    var proxyMessage by rememberSaveable { mutableStateOf<String?>(null) }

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
        SectionTitle("Internet aplikasi melalui server Maysee", "Atur SOCKS5 server. Tes ini memastikan koneksi internet aplikasi melewati HP server.")
        SettingsField(proxyHost, { proxyHost = it }, "IP server / 127.0.0.1", KeyboardType.Uri)
        SettingsField(proxyPort, { proxyPort = it.filter(Char::isDigit).take(5) }, "Port SOCKS5")
        SettingsField(proxyUser, { proxyUser = it }, "Username SOCKS5")
        SettingsField(proxyPassword, { proxyPassword = it }, "Password SOCKS5", KeyboardType.Password, secret = true)
        Text(
            "Default server: port 1080, username maysee, password API_TOKEN server. Untuk koneksi LAN, kedua HP harus satu Wi-Fi/hotspot. Jika memakai tunnel TCP, alamat lokalnya biasanya 127.0.0.1 dengan port lokal yang diteruskan cloudflared.",
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 8.dp),
        )
        GlassTextButton(
            label = if (proxyTesting) "Menguji internet..." else "Simpan & tes internet melalui server",
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            enabled = !proxyTesting && proxyHost.isNotBlank() && proxyPort.isNotBlank(),
        ) {
            scope.launch {
                proxyTesting = true
                proxyMessage = null
                try {
                    val cfg = Socks5Config(
                        host = proxyHost.trim(),
                        port = proxyPort.toInt(),
                        username = proxyUser.trim(),
                        password = proxyPassword,
                    )
                    ApiClient.saveSocks5Config(context, cfg)
                    proxyMessage = ApiClient.testSocks5(cfg)
                } catch (e: Exception) {
                    proxyMessage = "Proxy belum berhasil: ${e.message ?: "periksa alamat dan kredensial"}"
                } finally {
                    proxyTesting = false
                }
            }
        }
        proxyMessage?.let {
            Text(it, color = if (it.startsWith("Internet melalui")) Mint else Coral, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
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
