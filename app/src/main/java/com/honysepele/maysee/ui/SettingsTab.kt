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
    var serverFound by rememberSaveable { mutableStateOf(false) }
    var verified by rememberSaveable { mutableStateOf(false) }

    GlassCard(Modifier.fillMaxWidth()) {
        SectionTitle("Sambungan server", "Langkah 1 — masukkan alamat server lalu tekan Sambungkan.")
        SettingsField(base, {
            base = it
            serverFound = false
            verified = false
        }, "Alamat server (URL / IP)", KeyboardType.Uri)
        Text(
            "HP server yang sama: http://127.0.0.1:9090\nHP lain satu Wi-Fi: http://IP-LAN:9090\nDari luar jaringan: gunakan URL HTTPS tunnel atau VPS.",
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 10.dp),
        )
        GlassTextButton(
            label = if (connecting) "Memeriksa server..." else "1. Sambungkan ke server",
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            enabled = base.isNotBlank() && !connecting,
        ) {
            scope.launch {
                connecting = true
                message = null
                verified = false
                try {
                    ApiClient.saveConfig(context, base, token, header)
                    ApiClient.status()
                    serverFound = true
                    message = "Server ditemukan dan merespons. Lanjutkan dengan token sambungan."
                    vm.refresh()
                } catch (e: Exception) {
                    serverFound = false
                    message = "Belum tersambung: ${e.message ?: "server tidak merespons"}"
                } finally {
                    connecting = false
                }
            }
        }
        Text(
            if (serverFound) "● Server terjangkau" else "○ Server belum diverifikasi",
            color = if (serverFound) Mint else Color.White.copy(alpha = 0.7f),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 12.dp),
        )
        SectionTitle("Token sambungan", "Langkah 2 — masukkan token dari file server/.env.")
        SettingsField(token, {
            token = it
            verified = false
        }, "API Token", KeyboardType.Password, secret = true)
        SettingsField(header, { header = it; verified = false }, "Nama header (default X-Token)")
        GlassTextButton(
            label = if (connecting) "Memverifikasi..." else "2. Verifikasi token",
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            enabled = serverFound && token.isNotBlank() && !connecting,
        ) {
            scope.launch {
                connecting = true
                message = null
                try {
                    ApiClient.saveConfig(context, base, token, header)
                    message = ApiClient.verifyToken()
                    verified = true
                    vm.refresh()
                } catch (e: Exception) {
                    verified = false
                    message = "Token gagal diverifikasi: ${e.message ?: "periksa token dan header"}"
                } finally {
                    connecting = false
                }
            }
        }
        Text(
            if (verified) "● Terhubung penuh — token valid" else "○ Menunggu verifikasi token",
            color = if (verified) Mint else Color.White.copy(alpha = 0.7f),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 10.dp),
        )
        GlassTextButton(
            label = "Simpan pengaturan",
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            enabled = base.isNotBlank() && !connecting,
        ) {
            try {
                ApiClient.saveConfig(context, base, token, header)
                message = "Pengaturan sambungan disimpan di perangkat."
                vm.refresh()
            } catch (e: Exception) {
                message = e.message ?: "Gagal menyimpan konfigurasi"
            }
        }
        message?.let {
            Text(it, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
        }
    }

    GlassCard(Modifier.fillMaxWidth()) {
        SectionTitle("Akses internet / tunnel")
        Text(
            "Untuk akses dari luar Wi-Fi, server harus menjalankan Cloudflare Tunnel atau berada di VPS. URL HTTPS tunnel ditampilkan di dashboard server; salin URL itu ke kolom Alamat server. Quick Tunnel dapat berubah setiap server dimulai ulang. Tunnel hanya menyediakan jalur koneksi jarak jauh — bukan internet gratis dan tidak menghapus pemakaian kuota operator.",
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 8.dp),
        )
    }

    GlassCard(Modifier.fillMaxWidth()) {
        SectionTitle("Keamanan")
        Text(
            "Token disimpan lokal pada perangkat ini. Jangan bagikan token atau memasukkannya ke repositori publik. Jika token pernah terlihat di screenshot, ganti token pada server.",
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
