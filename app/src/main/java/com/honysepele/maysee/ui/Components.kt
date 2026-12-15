package com.honysepele.maysee.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val Mint = Color(0xFF3EE0C5)
internal val Amber = Color(0xFFFFC857)
internal val Coral = Color(0xFFFF6B6B)

internal fun levelColor(percent: Double): Color = when {
    percent >= 85 -> Coral
    percent >= 60 -> Amber
    else -> Mint
}

/** Kartu kaca: isi gradasi putih transparan + border highlight ala iOS. */
@Composable
internal fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(32.dp)
    Column(
        modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.08f))
                )
            )
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.65f),
                        Color.White.copy(alpha = 0.05f),
                        Color.White.copy(alpha = 0.25f),
                    )
                ),
                shape,
            )
            .padding(20.dp),
        content = content,
    )
}

@Composable
internal fun SectionTitle(title: String, subtitle: String? = null) {
    Column {
        Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        if (subtitle != null) {
            Text(
                subtitle,
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
internal fun Dot(on: Boolean) {
    Box(
        Modifier
            .size(10.dp)
            .background(if (on) Mint else Coral, CircleShape)
    )
}

@Composable
internal fun KeyValue(key: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Text(key, color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

private val glassButtonColors
    @Composable get() = ButtonDefaults.buttonColors(
        containerColor = Color.White.copy(alpha = 0.16f),
        contentColor = Color.White,
        disabledContainerColor = Color.White.copy(alpha = 0.06f),
        disabledContentColor = Color.White.copy(alpha = 0.4f),
    )

@Composable
internal fun RowScope.GlassButton(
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
        shape = RoundedCornerShape(24.dp),
        colors = glassButtonColors,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
        contentPadding = PaddingValues(4.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label)
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Tombol kapsul lebar penuh dengan teks saja. */
@Composable
internal fun GlassTextButton(
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(25.dp),
        colors = glassButtonColors,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
    ) {
        Text(label, fontWeight = FontWeight.SemiBold)
    }
}
