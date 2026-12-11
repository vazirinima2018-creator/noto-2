package com.nimavaziri.noto.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.nimavaziri.noto.R
import com.nimavaziri.noto.data.preferences.ThemePreference

// Locally bundled Vazirmatn font (SIL OFL 1.1) — zero runtime font downloads
val VazirmatnFamily = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

data class ExtendedColors(
    val warning: Color
)

val LocalExtendedColors = staticCompositionLocalOf {
    ExtendedColors(warning = Color(0xFF8A4B08))
}

private val WarmPaperLightColors = lightColorScheme(
    background = Color(0xFFF7F8F5),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEFF3EF),
    onBackground = Color(0xFF1B211D),
    onSurface = Color(0xFF1B211D),
    onSurfaceVariant = Color(0xFF56615B),
    primary = Color(0xFF286B5D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCEFE8),
    onPrimaryContainer = Color(0xFF163E34),
    secondary = Color(0xFF8F4E32),
    onSecondary = Color(0xFFFFFFFF),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    outline = Color(0xFFCBD5CE)
)

private val ForestNightDarkColors = darkColorScheme(
    background = Color(0xFF101714),
    surface = Color(0xFF18211D),
    surfaceVariant = Color(0xFF202B25),
    onBackground = Color(0xFFE7EEE9),
    onSurface = Color(0xFFE7EEE9),
    onSurfaceVariant = Color(0xFFB7C3BB),
    primary = Color(0xFF91D6BA),
    onPrimary = Color(0xFF0D2B21),
    primaryContainer = Color(0xFF214A3C),
    onPrimaryContainer = Color(0xFFC8F1DF),
    secondary = Color(0xFFE8B391),
    onSecondary = Color(0xFF3B2116),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    outline = Color(0xFF3A4840)
)

private val NotoTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 32.sp
    ),
    titleMedium = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 26.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 26.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp
    ),
    labelLarge = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 18.sp
    )
)

@Composable
fun NotoTheme(
    themePreference: ThemePreference,
    isPersian: Boolean,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }
    val colors = if (darkTheme) ForestNightDarkColors else WarmPaperLightColors
    val extended = ExtendedColors(
        warning = if (darkTheme) Color(0xFFF2C078) else Color(0xFF8A4B08)
    )
    val layoutDirection = if (isPersian) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalExtendedColors provides extended
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = NotoTypography,
            content = content
        )
    }
}
