package com.quickproxy.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val SlateBg = Color(0xFF0B1120)
val SlateCard = Color(0xFF131C31)
val SlateCardElevated = Color(0xFF1B2742)
val AccentCyan = Color(0xFF38BDF8)
val AccentEmerald = Color(0xFF22C55E)
val AccentAmber = Color(0xFFF59E0B)
val AccentRed = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)

private val QuickProxyDarkScheme = darkColorScheme(
    primary = AccentCyan,
    onPrimary = Color(0xFF031524),
    secondary = AccentEmerald,
    onSecondary = Color(0xFF042210),
    background = SlateBg,
    onBackground = TextPrimary,
    surface = SlateCard,
    onSurface = TextPrimary,
    surfaceVariant = SlateCardElevated,
    onSurfaceVariant = TextSecondary,
    error = AccentRed,
    onError = Color.White
)

@Composable
fun QuickProxyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = QuickProxyDarkScheme,
        content = content
    )
}
