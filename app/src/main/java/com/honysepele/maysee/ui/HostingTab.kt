package com.honysepele.maysee.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.honysepele.maysee.DomainItem
import com.honysepele.maysee.Feature
import com.honysepele.maysee.HostingState
import com.honysepele.maysee.MayseeViewModel
import com.honysepele.maysee.SiteItem

@Composable
internal fun HostingTab(vm: MayseeViewModel, h: HostingState) {
    val context = LocalContext.current
    var domain by rememberSaveable { mutableStateOf("") }
    var siteName by rememberSaveable { mutableStateOf("website") }
    var target by rememberSaveable { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.uploadWebsite(context, uri, siteName)
    }

    GlassCard(Modifier.fillMaxWidth()) {
        SectionTitle("Domain custom", "Upload website lebih dulu, lalu arahkan DNS domain ke alamat publik server dan hubungkan ke folder website.")
        FeatureBody(h.domains) { list ->
            if (list.isEmpty()) {
                Text(
                    "Belum ada domain",
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.padding(top = 14.dp),
                )
            } else {
                list.forEach { DomainRow(it) { pendingDelete = it.domain } }
            }
        }
    }

    if (h.domains !is Feature.NotActive) {
        GlassCard(Modifier.fillMaxWidth()) {
            SectionTitle("Tambah domain")
            GlassField(domain, { domain = it }, "Domain (contoh: app.example.com)", KeyboardType.Uri)
            GlassField(target, { target = it }, "Folder website (contoh: site:website)", KeyboardType.Text)
            GlassTextButton(
                label = if (h.busy) "Memproses..." else "Tambah domain",
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                enabled = !h.busy && domain.isNotBlank() && target.isNotBlank(),
            ) {
                vm.addDomain(domain.trim(), target.trim())
                domain = ""
                target = ""
            }
        }
    }

    GlassCard(Modifier.fillMaxWidth()) {
        SectionTitle("Upload website ZIP", "Pilih ZIP dari penyimpanan HP. ZIP harus berisi index.html; batas unggah 32 MB.")
        GlassField(siteName, { siteName = it }, "Nama folder website", KeyboardType.Text)
        GlassTextButton(
            label = if (h.busy) "Mengunggah website..." else "Pilih ZIP & upload",
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            enabled = !h.busy && siteName.matches(Regex("^[A-Za-z0-9_-]{1,48}$")),
        ) { zipPicker.launch("application/zip") }
    }

    GlassCard(Modifier.fillMaxWidth()) {
        SectionTitle("Hosting situs", "Situs statis yang sudah dipasang di server")
        FeatureBody(h.sites) { list ->
            if (list.isEmpty()) {
                Text(
                    "Belum ada situs",
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.padding(top = 14.dp),
                )
            } else {
                list.forEach { SiteRow(it) }
            }
        }
    }

    h.message?.let {
        GlassCard(Modifier.fillMaxWidth()) {
            Text(it, color = Color.White, fontSize = 14.sp)
        }
    }

    GlassTextButton("Muat ulang") { vm.loadHosting() }

    pendingDelete?.let { d ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Hapus domain?") },
            text = { Text(d) },
            confirmButton = {
                TextButton(onClick = {
                    vm.removeDomain(d)
                    pendingDelete = null
                }) { Text("Hapus", color = Coral) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Batal") }
            },
        )
    }
}

@Composable
private fun <T> FeatureBody(f: Feature<T>, content: @Composable (T) -> Unit) {
    when (f) {
        Feature.Loading -> Text(
            "Memuat...",
            color = Color.White.copy(alpha = 0.8f),
            modifier = Modifier.padding(top = 14.dp),
        )
        Feature.NotActive -> NotActiveNotice()
        is Feature.Error -> Text(
            f.message,
            color = Coral,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 14.dp),
        )
        is Feature.Ready -> content(f.data)
    }
}

@Composable
private fun NotActiveNotice() {
    Column(Modifier.padding(top = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(false)
            Text(
                "Fitur belum aktif di server",
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
        Text(
            "Tambahkan endpoint-nya di server (lihat API.md di repo), lalu tekan Muat ulang.",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun DomainRow(d: DomainItem, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(d.domain, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text("→ ${d.target}", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
            Row(
                Modifier.padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Dot(d.status == "active")
                Text(
                    d.status + if (d.ssl) " · SSL" else "",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                )
            }
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Delete, contentDescription = "Hapus ${d.domain}", tint = Coral)
        }
    }
}

@Composable
private fun SiteRow(s: SiteItem) {
    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(s.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            if (s.domain.isNotBlank()) {
                Text(s.domain, color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
            }
            if (s.root.isNotBlank()) {
                Text(s.root, color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
            }
        }
        Dot(s.running)
        Text(
            if (s.running) "Jalan" else "Mati",
            color = if (s.running) Mint else Coral,
            fontSize = 13.sp,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun GlassField(value: String, onChange: (String) -> Unit, label: String, type: KeyboardType) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 13.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = type),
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
