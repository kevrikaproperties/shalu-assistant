package com.shalu.assistant.ui.theme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.text.googlefonts.GoogleFont.Provider
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shalu.assistant.R
private val provider=Provider("com.google.android.gms.fonts","com.google.android.gms",R.array.com_google_android_gms_fonts_certs)
private val poppins=GoogleFont("Poppins");private val nunito=GoogleFont("Nunito")
private val PoppinsFamily=FontFamily(Font(poppins,provider,FontWeight.SemiBold),Font(poppins,provider,FontWeight.Bold))
private val NunitoFamily=FontFamily(Font(nunito,provider,FontWeight.Medium),Font(nunito,provider,FontWeight.SemiBold))
@Composable fun ShaluTheme(content:@Composable ()->Unit){
val scheme=darkColorScheme(primary=Color(0xFFFF4D94),onPrimary=Color.White,secondary=Color(0xFF8B5CF6),onSecondary=Color.White,tertiary=Color(0xFF10B981),background=Color(0xFF181126),surface=Color(0xFF241A36),surfaceVariant=Color(0xFF302342),onBackground=Color(0xFFFFF5FA),onSurface=Color(0xFFFFF5FA),onSurfaceVariant=Color(0xFFD3C5E4))
val x=Typography()
val t=Typography(displayLarge=x.displayLarge.copy(fontFamily=PoppinsFamily,fontWeight=FontWeight.Bold),displayMedium=x.displayMedium.copy(fontFamily=PoppinsFamily,fontWeight=FontWeight.Bold),displaySmall=x.displaySmall.copy(fontFamily=PoppinsFamily,fontWeight=FontWeight.Bold),headlineLarge=x.headlineLarge.copy(fontFamily=PoppinsFamily,fontWeight=FontWeight.Bold),headlineMedium=x.headlineMedium.copy(fontFamily=PoppinsFamily,fontWeight=FontWeight.Bold,fontSize=28.sp),headlineSmall=x.headlineSmall.copy(fontFamily=PoppinsFamily,fontWeight=FontWeight.SemiBold),titleLarge=x.titleLarge.copy(fontFamily=PoppinsFamily,fontWeight=FontWeight.SemiBold),titleMedium=x.titleMedium.copy(fontFamily=NunitoFamily,fontWeight=FontWeight.SemiBold),titleSmall=x.titleSmall.copy(fontFamily=NunitoFamily,fontWeight=FontWeight.SemiBold),bodyLarge=x.bodyLarge.copy(fontFamily=NunitoFamily,fontWeight=FontWeight.Medium),bodyMedium=x.bodyMedium.copy(fontFamily=NunitoFamily,fontWeight=FontWeight.Medium),bodySmall=x.bodySmall.copy(fontFamily=NunitoFamily,fontWeight=FontWeight.Medium),labelLarge=x.labelLarge.copy(fontFamily=NunitoFamily,fontWeight=FontWeight.SemiBold),labelMedium=x.labelMedium.copy(fontFamily=NunitoFamily,fontWeight=FontWeight.Medium),labelSmall=x.labelSmall.copy(fontFamily=NunitoFamily,fontWeight=FontWeight.Medium))
MaterialTheme(colorScheme=scheme,typography=t,shapes=Shapes(small=RoundedCornerShape(14.dp),medium=RoundedCornerShape(20.dp),large=RoundedCornerShape(26.dp)),content=content)
}