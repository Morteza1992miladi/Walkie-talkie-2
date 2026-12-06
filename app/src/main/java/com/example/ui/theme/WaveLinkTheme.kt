package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ThemeConfig
import com.example.data.model.ThemeMode
import java.util.Calendar

object WaveLinkColors {
    val OrangePrimary = Color(0xFFEA580C)
    val OrangeBright = Color(0xFFF97316)
    val OrangeSoftDark = Color(0xFF431407)
    val EmeraldOnline = Color(0xFF10B981)
    val EmeraldDark = Color(0xFF059669)
    val AmberSignal = Color(0xFFF59E0B)
    val RedSos = Color(0xFFDC2626)
    val RedSoft = Color(0xFFFEE2E2)
    val BlueAccent = Color(0xFF2563EB)
    val Slate950 = Color(0xFF020617)
    val Slate900 = Color(0xFF0F172A)
    val Slate800 = Color(0xFF1E293B)
    val Slate700 = Color(0xFF334155)
    val Slate500 = Color(0xFF64748B)
    val Slate400 = Color(0xFF94A3B8)
    val Slate300 = Color(0xFFCBD5E1)
    val Slate200 = Color(0xFFE2E8F0)
    val Slate100 = Color(0xFFF1F5F9)
    val Slate50 = Color(0xFFF8FAFC)
}

private val DarkColorScheme = darkColorScheme(
    primary = WaveLinkColors.OrangeBright,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF7C2D12),
    onPrimaryContainer = Color(0xFFFFEDD5),
    secondary = WaveLinkColors.EmeraldOnline,
    onSecondary = WaveLinkColors.Slate950,
    secondaryContainer = Color(0xFF064E3B),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = WaveLinkColors.AmberSignal,
    onTertiary = WaveLinkColors.Slate950,
    error = WaveLinkColors.RedSos,
    onError = Color.White,
    background = WaveLinkColors.Slate950,
    onBackground = WaveLinkColors.Slate100,
    surface = WaveLinkColors.Slate900,
    onSurface = WaveLinkColors.Slate100,
    surfaceVariant = WaveLinkColors.Slate800,
    onSurfaceVariant = WaveLinkColors.Slate400,
    outline = WaveLinkColors.Slate700
)

private val LightColorScheme = lightColorScheme(
    primary = WaveLinkColors.OrangePrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFEDD5),
    onPrimaryContainer = Color(0xFF7C2D12),
    secondary = WaveLinkColors.EmeraldDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    error = WaveLinkColors.RedSos,
    onError = Color.White,
    background = WaveLinkColors.Slate100,
    onBackground = WaveLinkColors.Slate900,
    surface = Color.White,
    onSurface = WaveLinkColors.Slate900,
    surfaceVariant = WaveLinkColors.Slate100,
    onSurfaceVariant = WaveLinkColors.Slate500,
    outline = WaveLinkColors.Slate200
)

val VazirmatnFontFamily = FontFamily(
    Font(R.font.vazirmatn, FontWeight.Normal),
    Font(R.font.vazirmatn, FontWeight.SemiBold),
    Font(R.font.vazirmatn, FontWeight.Bold)
)

val JakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

private fun buildTypography(isRtl: Boolean): Typography {
    val bodyFamily = if (isRtl) VazirmatnFontFamily else JakartaFontFamily
    return Typography(
        headlineMedium = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
        titleLarge = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp),
        titleMedium = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp),
        bodySmall = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Normal, fontSize = 11.sp, lineHeight = 16.sp),
        labelLarge = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 18.sp),
        labelMedium = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 15.sp),
        labelSmall = TextStyle(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, lineHeight = 14.sp)
    )
}

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

fun isLightWindowActive(lightStart: String, darkStart: String): Boolean {
    fun parseMin(hhmm: String, fallback: Int): Int {
        val parts = hhmm.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return fallback
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return fallback
        return (h * 60 + m).coerceIn(0, 1439)
    }
    val lightMin = parseMin(lightStart, 7 * 60)
    val darkMin = parseMin(darkStart, 19 * 60)
    val cal = Calendar.getInstance()
    val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    if (lightMin == darkMin) return false
    return if (lightMin < darkMin) {
        nowMin >= lightMin && nowMin < darkMin
    } else {
        nowMin >= lightMin || nowMin < darkMin
    }
}

@Composable
fun WaveLinkTheme(
    themeConfig: ThemeConfig,
    isRtl: Boolean,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeConfig.mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.SCHEDULE -> !isLightWindowActive(themeConfig.lightStart, themeConfig.darkStart)
    }

    MaterialTheme(
        colorScheme = if (useDark) DarkColorScheme else LightColorScheme,
        typography = buildTypography(isRtl),
        shapes = AppShapes,
        content = content
    )
}
