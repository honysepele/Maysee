package com.honysepele.maysee.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.honysepele.maysee.MayseeViewModel
import com.honysepele.maysee.ServerStatus
import com.honysepele.maysee.UiState

private val Mint = Color(0xFF3EE0C5)
private val Amber = Color(0xFFFFC857)
private val Coral = Color(0xFFFF6B6B)

@Composable
fun MayseeScreen(vm: MayseeViewModel = viewModel()) {
    val s by vm.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }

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
                if (st == null) {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(
                            if (s.loading) "Menghubungkan ke server..." else "Belum ada data dari server",
                            color = Color.White,
                        )
                    }
                } else {
                    when (tab) {
                        0 -> DashboardTab(st, s, vm)
                        1 -> TunnelTab(st)
                        else -> ServerTab(st)
                    }
                }
            }
            TabBar(tab) { tab = it }
        }
    }
}

@Composable
private fun Header(s: UiState) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Maysee",
                color = Color.White,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (s.loading) {
                CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Dot(s.error == null && s.status != null)
            }
        }
        s.error?.let {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(it, color = Coral, fontSize = 13.sp)
            }
        }
        s.message?.let {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(it, color = Color.White, fontSize = 13.sp)
            }
        }
    }
}

// ---------- Dashboard ----------

@Composable
private fun DashboardTab(st: ServerStatus, s: UiState, vm: MayseeViewModel) {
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
        Text("Memori", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
        KeyValue("Terpakai", "${st.ram.usedMb} MB")
        KeyValue("Tersedia", "${st.ram.availMb} MB")
        KeyValue("Bebas", "${st.ram.freeMb} MB")
    }

    GlassCard(Modifier.fillMaxWidth()) {
        Text("Disk", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
        if (st.disk.available) {
            val p = (st.disk.percent / 100.0).coerceIn(0.0, 1.0).toFloat()
            LinearProgressIndicator(
                progress = { p },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = levelColor(st.disk.percent),
                trackColor = Color.White.copy(alpha = 0.15f),
            )
            KeyValue("Terpakai", "${st.disk.usedMb} / ${st.disk.totalMb} MB")
        } else {
            Text(
                "Server belum melaporkan data disk",
                color = Color.White,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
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

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassButton("Start", Icons.Filled.PlayArrow, !s.loading) { vm.command("start") }
        GlassButton("Stop", Icons.Filled.Close, !s.loading) { vm.command("stop") }
        GlassButton("Restart", Icons.Filled.Refresh, !s.loading) { vm.command("restart") }
    }
}

// ---------- Tunnel ----------

@Composable
private fun TunnelTab(st: ServerStatus) {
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
        if (st.tunnelUrl.isNotBlank() && !cfUp) {
            Text(
                "URL di atas adalah yang terakhir dilaporkan server, mungkin sudah tidak aktif.",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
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
        Text("Web lokal", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
        Text(
            st.webLocal.ifBlank { "-" },
            color = Color.White,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

// ---------- Server ----------

@Composable
private fun ServerTab(st: ServerStatus) {
    val clipboard = LocalClipboardManager.current

    GlassCard(Modifier.fillMaxWidth()) {
        Text("Info server", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
        KeyValue("Hostname", st.hostname)
        KeyValue("User", st.user)
        KeyValue("LAN IP", st.lanIp)
        KeyValue("Web lokal", st.webLocal.ifBlank { "-" })
        KeyValue("Uptime", uptimeText(st.uptimeS))
    }

    GlassCard(Modifier.fillMaxWidth()) {
        Text("Akses SSH", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
        Text(
            st.ssh.ifBlank { "-" },
            color = Color.White,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (st.ssh.isNotBlank()) {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                GlassButton("Salin perintah", Icons.Filled.Share, true) {
                    clipboard.setText(AnnotatedString(st.ssh))
                }
            }
        }
    }
}

// ---------- Komponen ----------

@Composable
private fun TabBar(selected: Int, onSelect: (Int) -> Unit) {
    val items = listOf(
        "Dashboard" to Icons.Filled.Home,
        "Tunnel" to Icons.Filled.Share,
        "Server" to Icons.Filled.Info,
    )
    val shape = RoundedCornerShape(28.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(
                1.dp,
                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.08f))),
                shape,
            )
            .padding(6.dp),
    ) {
        items.forEachIndexed { i, (label, icon) ->
            val sel = i == selected
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (sel) Color.White.copy(alpha = 0.22f) else Color.Transparent)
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

@Composable
private fun KeyValue(key: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Text(key, color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Dot(on: Boolean) {
    Box(
        Modifier
            .size(10.dp)
            .background(if (on) Mint else Coral, CircleShape)
    )
}

@Composable
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(
                1.dp,
                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.08f))),
                shape,
            )
            .padding(20.dp),
        content = content,
    )
}

@Composable
private fun RowScope.GlassButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .weight(1f)
            .height(76.dp),
        shape = RoundedCornerShape(22.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White.copy(alpha = 0.16f),
            contentColor = Color.White,
            disabledContainerColor = Color.White.copy(alpha = 0.06f),
            disabledContentColor = Color.White.copy(alpha = 0.4f),
        ),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
        contentPadding = PaddingValues(4.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label)
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ---------- Helper ----------

private fun levelColor(percent: Double): Color = when {
    percent >= 85 -> Coral
    percent >= 60 -> Amber
    else -> Mint
}

private fun serviceLabel(name: String): String = when (name) {
    "cloudflared" -> "Cloudflared (tunnel)"
    "lighttpd" -> "Lighttpd (web server)"
    "panel" -> "Panel API"
    "sshd" -> "SSH"
    else -> name
}

/** Server saat ini mengirim uptime_s berupa timestamp epoch (bukan durasi), jadi nilai tak masuk akal ditolak. */
private fun uptimeText(sec: Long): String {
    if (sec <= 0 || sec > 315_360_000L) return "Tidak tersedia"
    val d = sec / 86_400
    val h = sec % 86_400 / 3_600
    val m = sec % 3_600 / 60
    return if (d > 0) "${d}h ${h}j ${m}m" else "${h}j ${m}m"
}
