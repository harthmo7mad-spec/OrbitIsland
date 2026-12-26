package com.orbit.island.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object OrbitColors {
    val BgAmoled = Color(0xFF000000)
    val BgDeep = Color(0xFF07090F)
    val SurfaceCard = Color(0xFF10131C)
    val SurfaceElevated = Color(0xFF171C29)
    val SurfaceGlass = Color(0x33FFFFFF)
    val StrokeSubtle = Color(0x1FFFFFFF)

    val Primary = Color(0xFF7C83FF)
    val PrimaryBright = Color(0xFF9BA1FF)
    val Cyan = Color(0xFF22D3EE)
    val Emerald = Color(0xFF22C55E)
    val Amber = Color(0xFFF59E0B)
    val Rose = Color(0xFFEF4444)

    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

private val OrbitDarkScheme = darkColorScheme(
    primary = OrbitColors.Primary,
    onPrimary = Color.White,
    secondary = OrbitColors.Cyan,
    onSecondary = Color.Black,
    background = OrbitColors.BgAmoled,
    onBackground = OrbitColors.TextPrimary,
    surface = OrbitColors.SurfaceCard,
    onSurface = OrbitColors.TextPrimary,
    surfaceVariant = OrbitColors.SurfaceElevated,
    onSurfaceVariant = OrbitColors.TextSecondary,
    error = OrbitColors.Rose
)

private val OrbitTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium
    ),
    bodyMedium = TextStyle(
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun OrbitTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OrbitDarkScheme,
        typography = OrbitTypography,
        content = content
    )
}
