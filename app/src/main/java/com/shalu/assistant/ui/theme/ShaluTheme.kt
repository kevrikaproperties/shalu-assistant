package com.shalu.assistant.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ShaluColors = lightColorScheme(
    primary = Color(0xFFB85D87), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF7DCE8), onPrimaryContainer = Color(0xFF54243B),
    secondary = Color(0xFF8172B5), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE9E2F8), onSecondaryContainer = Color(0xFF352B5A),
    tertiary = Color(0xFFB78B63), onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFFF9F3), onBackground = Color(0xFF352C32),
    surface = Color(0xFFFFFCFA), onSurface = Color(0xFF352C32),
    surfaceVariant = Color(0xFFF4EAF0), onSurfaceVariant = Color(0xFF665963),
    outline = Color(0xFFD8C5D0), error = Color(0xFFB3261E)
)

@Composable
fun ShaluTheme(content: @Composable () -> Unit) {
    val base = Typography()
    val typography = base.copy(
        headlineMedium = base.headlineMedium.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 29.sp, letterSpacing = (-0.5).sp),
        titleLarge = base.titleLarge.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 21.sp),
        titleMedium = base.titleMedium.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
        bodyLarge = base.bodyLarge.copy(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 25.sp),
        bodyMedium = base.bodyMedium.copy(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 22.sp),
        bodySmall = base.bodySmall.copy(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 18.sp)
    )
    MaterialTheme(
        colorScheme = ShaluColors,
        typography = typography,
        shapes = Shapes(
            small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(26.dp),
            extraLarge = RoundedCornerShape(30.dp)
        ),
        content = content
    )
}
