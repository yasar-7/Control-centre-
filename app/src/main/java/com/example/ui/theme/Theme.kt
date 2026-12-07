package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

enum class SonicThemeMode(val id: String, val label: String) {
    DARK("dark", "Sonic Dark"),
    LIGHT("light", "One UI Light"),
    AMOLED("amoled", "AMOLED Black"),
    TRANSPARENT("transparent", "Crystal Glass"),
    DYNAMIC("dynamic", "Material You");

    companion object {
        fun fromId(id: String): SonicThemeMode = entries.firstOrNull { it.id == id } ?: DARK
    }
}

private fun sonicDarkScheme(accent: Color, secondary: Color): ColorScheme = darkColorScheme(
    primary = accent,
    onPrimary = Color(0xFF001E26),
    primaryContainer = accent.copy(alpha = 0.20f),
    onPrimaryContainer = accent,
    secondary = secondary,
    onSecondary = Color.White,
    secondaryContainer = secondary.copy(alpha = 0.22f),
    onSecondaryContainer = Color(0xFFD6E4FF),
    tertiary = SonicMint,
    background = SonicNavyDeep,
    onBackground = Color(0xFFF0F4FC),
    surface = SonicNavySurface,
    onSurface = Color(0xFFF0F4FC),
    surfaceVariant = SonicNavyCard,
    onSurfaceVariant = Color(0xFF9FB0CE),
    outline = SonicNavyOutline,
    error = SonicCoral
)

private fun sonicLightScheme(accent: Color, secondary: Color): ColorScheme = lightColorScheme(
    primary = secondary,
    onPrimary = Color.White,
    primaryContainer = secondary.copy(alpha = 0.14f),
    onPrimaryContainer = secondary,
    secondary = accent,
    onSecondary = Color(0xFF002028),
    secondaryContainer = accent.copy(alpha = 0.16f),
    onSecondaryContainer = Color(0xFF003640),
    tertiary = Color(0xFF00A854),
    background = SonicLightBg,
    onBackground = Color(0xFF0E172A),
    surface = SonicLightSurface,
    onSurface = Color(0xFF0E172A),
    surfaceVariant = SonicLightCard,
    onSurfaceVariant = Color(0xFF4F5E7B),
    outline = SonicLightOutline,
    error = Color(0xFFD32F2F)
)

private fun sonicAmoledScheme(accent: Color, secondary: Color): ColorScheme = darkColorScheme(
    primary = accent,
    onPrimary = Color.Black,
    primaryContainer = accent.copy(alpha = 0.18f),
    onPrimaryContainer = accent,
    secondary = secondary,
    onSecondary = Color.White,
    secondaryContainer = secondary.copy(alpha = 0.20f),
    onSecondaryContainer = Color(0xFFDCE7FF),
    tertiary = SonicMint,
    background = SonicAmoledBg,
    onBackground = Color.White,
    surface = SonicAmoledSurface,
    onSurface = Color.White,
    surfaceVariant = SonicAmoledCard,
    onSurfaceVariant = Color(0xFF9AA4B8),
    outline = Color(0xFF232B3A),
    error = SonicCoral
)

private fun sonicTransparentScheme(accent: Color, secondary: Color): ColorScheme = darkColorScheme(
    primary = accent,
    onPrimary = Color(0xFF001820),
    primaryContainer = accent.copy(alpha = 0.24f),
    onPrimaryContainer = Color.White,
    secondary = secondary,
    onSecondary = Color.White,
    secondaryContainer = secondary.copy(alpha = 0.24f),
    onSecondaryContainer = Color.White,
    tertiary = SonicMint,
    background = Color(0xFF080E1A),
    onBackground = Color(0xFFF5F8FF),
    surface = Color(0xCC111C33),
    onSurface = Color(0xFFF5F8FF),
    surfaceVariant = Color(0xB3192847),
    onSurfaceVariant = Color(0xFFB6C6E3),
    outline = Color(0x664A6FA5),
    error = SonicCoral
)

@Composable
fun SonicTheme(
    themeMode: SonicThemeMode = SonicThemeMode.DARK,
    accentColor: Color = SonicCyan,
    secondaryColor: Color = SonicSapphire,
    fontOption: SonicFontOption = SonicFontOption.PLUS_JAKARTA,
    lowResourceMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val effectiveMode = if (lowResourceMode && themeMode == SonicThemeMode.TRANSPARENT) {
        SonicThemeMode.AMOLED
    } else {
        themeMode
    }

    val colorScheme = when (effectiveMode) {
        SonicThemeMode.DARK -> sonicDarkScheme(accentColor, secondaryColor)
        SonicThemeMode.LIGHT -> sonicLightScheme(accentColor, secondaryColor)
        SonicThemeMode.AMOLED -> sonicAmoledScheme(accentColor, secondaryColor)
        SonicThemeMode.TRANSPARENT -> sonicTransparentScheme(accentColor, secondaryColor)
        SonicThemeMode.DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (systemDark) sonicDarkScheme(accentColor, secondaryColor)
                else sonicLightScheme(accentColor, secondaryColor)
            }
        }
    }

    val typography = buildSonicTypography(
        displayFamily = if (fontOption == SonicFontOption.SYSTEM) FontFamilyOrDefault(fontOption) else SpaceGroteskFontFamily,
        bodyFamily = fontOption.toFontFamily()
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        content = content
    )
}

private fun FontFamilyOrDefault(fontOption: SonicFontOption) = fontOption.toFontFamily()

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    SonicTheme(
        themeMode = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SonicThemeMode.DYNAMIC
        } else if (darkTheme) {
            SonicThemeMode.DARK
        } else {
            SonicThemeMode.LIGHT
        },
        content = content
    )
}
