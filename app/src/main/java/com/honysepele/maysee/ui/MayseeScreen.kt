package com.honysepele.maysee.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.honysepele.maysee.ApiClient
import com.honysepele.maysee.HostingState
import com.honysepele.maysee.MayseeViewModel
import com.honysepele.maysee.ServerStatus
import com.honysepele.maysee.UiState

private const val TAB_HOSTING = 2
private const val TAB_SETTINGS = 4

@Composable
fun MayseeScreen(vm: MayseeViewModel = viewModel()) {
    val s by vm.state.collectAsState()
    val hosting by vm.hosting.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(tab) {
        if (tab == TAB_HOSTING) vm.loadHosting()
    }

    if (s.booting) {
        BootScreen(s, onRetry = vm::retry, onUseTunnel = vm::useTunnel)
    } else {
        MainContent(vm, s, hosting, tab) { tab = it }
    }
}

@Composable
private fun MainContent(
    vm: MayseeViewModel,
    s: UiState,
    hosting: HostingState,
    tab: Int,
    onTab: (Int) -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF1B1464), Color(0xFF0F6E7A))))
    ) {
        // Blob berwarna di belakang kaca
        Box(
            Modifier
                .offset((-60).dp, 90.dp)
                .size(240.dp)
                .blur(80.dp)
                .background(Color(0xFFFF6FD8).copy(alpha = 0.55f), CircleShape)
        )
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .offset(70.dp, (-40).dp)
                .size(200.dp)
                .blur(80.dp)
                .background(Color(0xFF7A8CFF).copy(alpha = 0.45f), CircleShape)
        )
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset(60.dp, (-100).dp)
                .size(260.dp)
                .blur(90.dp)
                .background(Mint.copy(alpha = 0.5f), CircleShape)
        )

        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Header(s)
                val st = s.status
                when {
                    tab == TAB_HOSTING -> HostingTab(vm, hosting)
                    tab == TAB_SETTINGS -> SettingsTab(vm)
                    st == null -> GlassCard(Modifier.fillMaxWidth()) {
                        Text("Belum ada data dari server", color = Color.White)
                    }
                    tab == 0 -> DashboardTab(st, vm)
                    tab == 1 -> TunnelTab(st, s)
                    else -> ServerTab(st, s)
                }
            }
            TabBar(tab, onTab)
        }
    }
}

// ---------- Header ----------

@Composable
private fun Header(s: UiState) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Maysee",
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            StatusPill(s)
        }
        val note = s.error ?: s.message
        if (note != null) {
            Text(
                note,
                color = if (s.error != null) Coral else Color.White.copy(alpha = 0.8f),
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun StatusPill(s: UiState) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.25f), shape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Dot(s.connected)
        Text(
            if (s.connected) "${s.mode} · ${s.latencyMs} ms" else "OFFLINE",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

// ---------- Dashboard ----------

@Composable
private fun DashboardTab(st: ServerStatus, vm: MayseeViewModel) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text(st.hostname, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "${st.user}@${st.lanIp}",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 2.dp),
        )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(Modifier.weight(1f)) {
            Gauge(
                label = "CPU",
                percent = st.cpuPercent,
                center = "${"%.0f".format(st.cpuPercent)}%",
                caption = "Penggunaan",
            )
        }
        GlassCard(Modifier.weight(1f)) {
            Gauge(
                label = "RAM",
                percent = st.ram.percent,
                center = "${"%.0f".format(st.ram.percent)}%",
                caption = "${st.ram.usedMb} / ${st.ram.totalMb} MB",
            )
        }
    }

    GlassCard(Modifier.fillMaxWidth()) {
        KeyValue(
            "Disk",
            if (st.disk.available) "${st.disk.usedMb} / ${st.disk.totalMb} MB" else "Tidak dilaporkan",
        )
        KeyValue("Uptime", uptimeText(st.uptimeS))
        val uplink = when (st.uplinkType) {
            "wifi" -> "Wi-Fi"
            "cellular" -> "Data seluler"
            "ethernet" -> "Ethernet"
            else -> "Belum terdeteksi"
        }
        KeyValue("Jalur internet", "$uplink • ${st.uplinkInterface}")
        KeyValue("Gateway internet", if (st.internetGateway) "Aktif" else "Belum aktif")
    }

    GlassCard(Modifier.fillMaxWidth()) {
        Text("Layanan", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
        st.services.forEach { (name, up) ->
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Dot(up)
                Text(
                    serviceLabel(name),
                    color = Color.White,
                    modifier = Modifier.weight(1f).padding(start = 10.dp),
                )
                Text(
                    if (up) "Aktif" else "Mati",
                    color = if (up) Mint else Coral,
                    fontSize = 13.sp,
                )
            }
        }
    }

    GlassTextButton("Muat ulang") { vm.refresh() }
}

// ---------- Tunnel ----------

@Composable
private fun TunnelTab(st: ServerStatus, s: UiState) {
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val cfUp = st.services.firstOrNull { it.first == "cloudflared" }?.second ?: false

    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Cloudflare Tunnel",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Dot(cfUp)
        }
        Text(
            if (cfUp) "cloudflared berjalan" else "cloudflared tidak berjalan",
            color = if (cfUp) Mint else Coral,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            if (st.tunnelUrl.isBlank()) "Belum ada URL tunnel" else st.tunnelUrl,
            color = Color.White,
            fontSize = 15.sp,
            modifier = Modifier.padding(top = 14.dp),
        )
        if (st.tunnelUrl.isNotBlank()) {
            Row(
                Modifier.fillMaxWidth().padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassButton("Salin", Icons.Filled.Share, true) {
                    clipboard.setText(AnnotatedString(st.tunnelUrl))
                }
                GlassButton("Buka", Icons.Filled.PlayArrow, true) {
                    uriHandler.openUri(st.tunnelUrl)
                }
            }
        }
    }

    GlassCard(Modifier.fillMaxWidth()) {
        Text("Akses luar jaringan", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
        val (label, color) = when (s.tunnelReady) {
            true -> "Siap, API terjangkau lewat tunnel" to Mint
            false -> "Belum, tunnel tidak meneruskan API" to Coral
            null -> "Belum diuji" to Color.White
        }
        Text(label, color = color, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
        if (s.tunnelReady == false) {
            Text(
                "cloudflared tunnel --url http://127.0.0.1:9090",
                color = Color.White.copy(alpha = 0.75f),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

// ---------- Server ----------

@Composable
private fun ServerTab(st: ServerStatus, s: UiState) {
    val clipboard = LocalClipboardManager.current
    val cfg = ApiClient.currentConfig()

    GlassCard(Modifier.fillMaxWidth()) {
        Text("Server", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
        KeyValue("Hostname", st.hostname)
        KeyValue("User", st.user)
        KeyValue("LAN IP", st.lanIp)
        KeyValue("Web lokal", st.webLocal.ifBlank { "-" })
    }

    GlassCard(Modifier.fillMaxWidth()) {
        Text("Koneksi", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
        KeyValue("Jalur aktif", if (s.connected) "${s.mode} · ${s.latencyMs} ms" else "Offline")
        KeyValue("Alamat", cfg.base)
        KeyValue("Header", cfg.header)
        Text(
            "Token",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(
            cfg.token.ifBlank { "(kosong)" },
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
        if (cfg.token.isNotBlank()) {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                GlassButton("Salin token", Icons.Filled.Share, true) {
                    clipboard.setText(AnnotatedString(cfg.token))
                }
            }
        }
    }

    if (st.ssh.isNotBlank()) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("SSH", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
            Text(
                st.ssh,
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
            Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                GlassButton("Salin perintah", Icons.Filled.Share, true) {
                    clipboard.setText(AnnotatedString(st.ssh))
                }
            }
        }
    }

    GlassCard(Modifier.fillMaxWidth()) {
        Text("Log koneksi", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
        Column(Modifier.padding(top = 8.dp)) { LogLines(s.log) }
    }
}

// ---------- Komponen layar ----------

@Composable
private fun TabBar(selected: Int, onSelect: (Int) -> Unit) {
    val items = listOf(
        "Dashboard" to Icons.Filled.Home,
        "Tunnel" to Icons.Filled.Share,
        "Hosting" to Icons.Filled.Settings,
        "Server" to Icons.Filled.Info,
        "Setting" to Icons.Filled.Settings,
    )
    val shape = RoundedCornerShape(32.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.10f))
                )
            )
            .border(
                1.dp,
                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.6f), Color.White.copy(alpha = 0.08f))),
                shape,
            )
            .padding(6.dp),
    ) {
        items.forEachIndexed { i, (label, icon) ->
            val sel = i == selected
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(26.dp))
                    .background(if (sel) Color.White.copy(alpha = 0.24f) else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(icon, contentDescription = label, tint = Color.White)
                Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun Gauge(label: String, percent: Double, center: String, caption: String) {
    val p = (percent / 100.0).coerceIn(0.0, 1.0).toFloat()
    val color = levelColor(percent)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val strokeWidth = 12.dp.toPx()
                val inset = strokeWidth / 2
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(inset, inset)
                val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                drawArc(Color.White.copy(alpha = 0.15f), 135f, 270f, false, topLeft, arcSize, style = stroke)
                if (p > 0f) {
                    drawArc(color, 135f, 270f * p, false, topLeft, arcSize, style = stroke)
                }
            }
            Text(center, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            label,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(caption, color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
    }
}

// ---------- Helper ----------

private fun serviceLabel(name: String): String = when (name) {
    "cloudflared" -> "Cloudflared (tunnel)"
    "lighttpd" -> "Lighttpd (web server)"
    "panel" -> "Panel API"
    "sshd" -> "SSH"
    else -> name
}

/** Server mengirim uptime_s berupa timestamp epoch (bukan durasi), jadi nilai tak masuk akal ditolak. */
private fun uptimeText(sec: Long): String {
    if (sec <= 0 || sec > 315_360_000L) return "Tidak tersedia"
    val d = sec / 86_400
    val h = sec % 86_400 / 3_600
    val m = sec % 3_600 / 60
    return if (d > 0) "${d}h ${h}j ${m}m" else "${h}j ${m}m"
}
