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

@Composable
internal fun SettingsTab(vm: MayseeViewModel) {
    val context = LocalContext.current
    val saved = ApiClient.currentConfig()
    var base by rememberSaveable { mutableStateOf(saved.base) }
    var token by rememberSaveable { mutableStateOf(saved.token) }
    var header by rememberSaveable { mutableStateOf(saved.header) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }

    GlassCard(Modifier.fillMaxWidth()) {
        SectionTitle("Koneksi server", "Server di HP ini terdeteksi otomatis. Untuk perangkat lain, ubah alamat server.")
        SettingsField(base, { base = it }, "API Base URL", KeyboardType.Uri)
        SettingsField(token, { token = it }, "API Token", KeyboardType.Password, secret = true)
        SettingsField(header, { header = it }, "Nama header autentikasi")
        Text(
            "Default untuk Termux di HP yang sama: http://127.0.0.1:9090. Untuk HP lain, isi IP LAN atau URL HTTPS tunnel. Token hanya diperlukan untuk mengubah domain atau menjalankan perintah.",
            color = Color.White.copy(alpha = 0.68f),
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 10.dp),
        )
        GlassTextButton(
            label = "Simpan koneksi",
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            enabled = base.isNotBlank(),
        ) {
            try {
                ApiClient.saveConfig(context, base, token, header)
                message = "Alamat tersimpan. Dashboard akan memeriksa server otomatis."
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
        SectionTitle("Keamanan")
        Text(
            "Pemantauan status hanya-baca tidak memerlukan token. Token diperlukan untuk fitur pengelolaan. Simpan token di perangkat, jangan tanam token server bersama ke APK publik, dan ganti jika bocor.",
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
