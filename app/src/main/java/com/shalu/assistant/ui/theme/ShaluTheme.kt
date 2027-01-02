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
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.text.googlefonts.GoogleFont.Provider
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shalu.assistant.ui.B1Appearance
import com.shalu.assistant.R

private val ShaluGoogleFontProvider = Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)
private val ShaluPoppins = GoogleFont("Poppins")
private val ShaluFontFamily = FontFamily(
    Font(googleFont = ShaluPoppins, fontProvider = ShaluGoogleFontProvider, weight = FontWeight.Normal),
    Font(googleFont = ShaluPoppins, fontProvider = ShaluGoogleFontProvider, weight = FontWeight.Medium),
    Font(googleFont = ShaluPoppins, fontProvider = ShaluGoogleFontProvider, weight = FontWeight.SemiBold),
    Font(googleFont = ShaluPoppins, fontProvider = ShaluGoogleFontProvider, weight = FontWeight.Bold)
)

@Composable
fun ShaluTheme(content: @Composable () -> Unit) {
    val scheme = when (B1Appearance.themeName) {
        "Twilight Lavender" -> lightColorScheme(primary=Color(0xFF7967B8),onPrimary=Color.White,primaryContainer=Color(0xFFE7DFFF),onPrimaryContainer=Color(0xFF302052),secondary=Color(0xFF8C79C7),onSecondary=Color.White,secondaryContainer=Color(0xFFECE5FA),onSecondaryContainer=Color(0xFF352B5A),tertiary=Color(0xFFB58CA8),background=Color(0xFFF7F4FF),surface=Color(0xFFFFFEFF),surfaceVariant=Color(0xFFEFEAF7),onSurface=Color(0xFF30283A))
        "Golden Sunset" -> lightColorScheme(primary=Color(0xFFB66B32),onPrimary=Color.White,primaryContainer=Color(0xFFFFE1C5),onPrimaryContainer=Color(0xFF48240A),secondary=Color(0xFF9B7652),onSecondary=Color.White,secondaryContainer=Color(0xFFF3E2D0),onSecondaryContainer=Color(0xFF3D2B1B),background=Color(0xFFFFF8F0),surface=Color(0xFFFFFEFC),surfaceVariant=Color(0xFFF5EBDD),onSurface=Color(0xFF33291F))
        "Soft Moonlight" -> lightColorScheme(primary=Color(0xFF557C9D),onPrimary=Color.White,primaryContainer=Color(0xFFDDECF8),onPrimaryContainer=Color(0xFF17354D),secondary=Color(0xFF758BA8),onSecondary=Color.White,secondaryContainer=Color(0xFFE5ECF5),onSecondaryContainer=Color(0xFF29394B),background=Color(0xFFF4F8FC),surface=Color(0xFFFFFFFF),surfaceVariant=Color(0xFFEAF0F6),onSurface=Color(0xFF25313D))
        else -> lightColorScheme(primary=Color(0xFFE86F91),onPrimary=Color.White,primaryContainer=Color(0xFFFFDCE7),onPrimaryContainer=Color(0xFF54243B),secondary=Color(0xFF8B79C5),onSecondary=Color.White,secondaryContainer=Color(0xFFECE5FA),onSecondaryContainer=Color(0xFF352B5A),tertiary=Color(0xFFE5A17F),onTertiary=Color(0xFF40251C),background=Color(0xFFFFF5F8),onBackground=Color(0xFF302832),surface=Color(0xFFFFFEFF),onSurface=Color(0xFF302832),surfaceVariant=Color(0xFFF5EAF0),onSurfaceVariant=Color(0xFF62545D),outline=Color(0xFFE7CAD7),error=Color(0xFFB3261E))
    }
    val base = Typography()
    val typography = Typography(
        displayLarge=base.displayLarge.copy(fontFamily=ShaluFontFamily,fontWeight=FontWeight.Bold),
        displayMedium=base.displayMedium.copy(fontFamily=ShaluFontFamily,fontWeight=FontWeight.Bold),
        displaySmall=base.displaySmall.copy(fontFamily=ShaluFontFamily,fontWeight=FontWeight.Bold),
        headlineLarge=base.headlineLarge.copy(fontFamily=ShaluFontFamily,fontWeight=FontWeight.Bold),
        headlineMedium=base.headlineMedium.copy(fontFamily=ShaluFontFamily,fontWeight=FontWeight.ExtraBold,fontSize=29.sp,letterSpacing=(-0.65).sp,lineHeight=34.sp),
        headlineSmall=base.headlineSmall.copy(fontFamily=ShaluFontFamily,fontWeight=FontWeight.Bold),
        titleLarge=base.titleLarge.copy(fontFamily=ShaluFontFamily,fontWeight=FontWeight.Bold,fontSize=21.sp,letterSpacing=(-0.25).sp),
        titleMedium=base.titleMedium.copy(fontFamily=ShaluFontFamily,fontWeight=FontWeight.SemiBold,fontSize=17.sp),
        titleSmall=base.titleSmall.copy(fontFamily=ShaluFontFamily,fontWeight=FontWeight.SemiBold),
        bodyLarge=base.bodyLarge.copy(fontFamily=ShaluFontFamily,fontSize=16.sp,lineHeight=25.sp),
        bodyMedium=base.bodyMedium.copy(fontFamily=ShaluFontFamily,fontWeight=FontWeight.Medium,fontSize=14.sp,lineHeight=22.sp,letterSpacing=0.1.sp),
        bodySmall=base.bodySmall.copy(fontFamily=ShaluFontFamily,fontSize=12.sp,lineHeight=18.sp),
        labelLarge=base.labelLarge.copy(fontFamily=ShaluFontFamily,fontWeight=FontWeight.SemiBold),
        labelMedium=base.labelMedium.copy(fontFamily=ShaluFontFamily,fontWeight=FontWeight.Medium),
        labelSmall=base.labelSmall.copy(fontFamily=ShaluFontFamily,fontWeight=FontWeight.Medium)
    )
    MaterialTheme(colorScheme=scheme,typography=typography,shapes=Shapes(small=RoundedCornerShape(16.dp),medium=RoundedCornerShape(20.dp),large=RoundedCornerShape(24.dp),extraLarge=RoundedCornerShape(30.dp)),content=content)
}
