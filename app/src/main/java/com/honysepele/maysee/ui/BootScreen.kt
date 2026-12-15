package com.honysepele.maysee.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.honysepele.maysee.LogLevel
import com.honysepele.maysee.LogLine
import com.honysepele.maysee.UiState
import kotlinx.coroutines.delay

private val BANNER = listOf(
    """ __  __     _    __   __ ____   _____  _____ """,
    """|  \/  |   / \   \ \ / // ___| | ____|| ____|""",
    """| |\/| |  / _ \   \ V / \___ \ |  _|  |  _|  """,
    """| |  | | / ___ \   | |   ___) || |___ | |___ """,
    """|_|  |_|/_/   \_\  |_|  |____/ |_____||_____|""",
).joinToString("\n")

private const val SPIN = "|/-\\"

private fun bar(p: Float, width: Int = 24): String {
    val filled = (p.coerceIn(0f, 1f) * width).toInt()
    return "█".repeat(filled) + "░".repeat(width - filled)
}

/** Layar loading bergaya terminal: banner ASCII, progress bar, dan seluruh log penyambungan. */
@Composable
internal fun BootScreen(s: UiState, onRetry: () -> Unit, onUseTunnel: (String) -> Unit) {
    var frame by remember { mutableIntStateOf(0) }
    val scroll = rememberScrollState()

    LaunchedEffect(s.bootDone) {
        while (!s.bootDone) {
            delay(110)
            frame = (frame + 1) % SPIN.length
        }
    }
    LaunchedEffect(s.log.size) {
        scroll.animateScrollTo(scroll.maxValue)
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF070A14), Color(0xFF101B33))))
    ) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                BANNER,
                color = Mint,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                lineHeight = 11.sp,
                softWrap = false,
            )
            Text(
                "server control  ::  secure tunnel",
                color = Color.White.copy(alpha = 0.55f),
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
            )

            val spinner = when {
                !s.bootDone -> SPIN[frame].toString()
                s.connected -> "*"
                else -> "x"
            }
            Text(
                "[${bar(s.progress)}] ${(s.progress * 100).toInt()}%  $spinner",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )

            val shape = RoundedCornerShape(16.dp)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(Color.Black.copy(alpha = 0.35f))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
                    .verticalScroll(scroll)
                    .padding(12.dp),
            ) {
                LogLines(s.log)
            }

            if (s.bootDone && !s.connected) {
                FailureControls(onRetry, onUseTunnel)
            }
        }
    }
}

@Composable
private fun FailureControls(onRetry: () -> Unit, onUseTunnel: (String) -> Unit) {
    var tunnel by rememberSaveable { mutableStateOf("") }
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Server belum terjangkau", color = Color.White, fontWeight = FontWeight.SemiBold)
        Text(
            "Di luar jaringan server? Tempel URL tunnel (https://...trycloudflare.com).",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
        OutlinedTextField(
            value = tunnel,
            onValueChange = { tunnel = it },
            label = { Text("URL tunnel", fontSize = 13.sp) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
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
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassTextButton("Coba lagi", Modifier.weight(1f)) { onRetry() }
            GlassTextButton("Pakai tunnel", Modifier.weight(1f), enabled = tunnel.isNotBlank()) {
                onUseTunnel(tunnel.trim())
            }
        }
    }
}

/** Daftar log berwarna, dipakai di layar loading dan di tab Server. */
@Composable
internal fun LogLines(lines: List<LogLine>) {
    lines.forEach { l ->
        val (tag, color) = when (l.level) {
            LogLevel.OK -> "[ OK ]" to Mint
            LogLevel.FAIL -> "[FAIL]" to Coral
            LogLevel.RUN -> "[ .. ]" to Amber
            LogLevel.INFO -> "[ -- ]" to Color.White.copy(alpha = 0.6f)
        }
        Text(
            "${l.time} $tag ${l.text}",
            color = color,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            modifier = Modifier.padding(vertical = 1.dp),
        )
    }
}
