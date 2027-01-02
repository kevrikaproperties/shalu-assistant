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
    primary = Color(0xFFE86F91), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCE7), onPrimaryContainer = Color(0xFF54243B),
    secondary = Color(0xFF8B79C5), onSecondary = Color.White,
    secondaryContainer = Color(0xFFECE5FA), onSecondaryContainer = Color(0xFF352B5A),
    tertiary = Color(0xFFE5A17F), onTertiary = Color(0xFF40251C),
    background = Color(0xFFFFF5F8), onBackground = Color(0xFF302832),
    surface = Color(0xFFFFFEFF), onSurface = Color(0xFF302832),
    surfaceVariant = Color(0xFFF5EAF0), onSurfaceVariant = Color(0xFF62545D),
    outline = Color(0xFFE7CAD7), error = Color(0xFFB3261E)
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
    MaterialTheme(colorScheme = ShaluColors, typography = typography,
        shapes = Shapes(small = RoundedCornerShape(16.dp), medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(30.dp)), content = content)
}
