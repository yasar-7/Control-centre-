package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val SpaceGroteskFontFamily = FontFamily(Font(R.font.space_grotesk, FontWeight.Normal))
val PlusJakartaFontFamily = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))
val JetBrainsMonoFontFamily = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))
val OutfitFontFamily = FontFamily(Font(R.font.outfit, FontWeight.Normal))

enum class SonicFontOption(val id: String, val label: String) {
    PLUS_JAKARTA("plus_jakarta", "Plus Jakarta Sans"),
    SPACE_GROTESK("space_grotesk", "Space Grotesk"),
    OUTFIT("outfit", "Outfit"),
    JETBRAINS_MONO("jetbrains_mono", "JetBrains Mono"),
    SYSTEM("system", "System Default");

    fun toFontFamily(): FontFamily = when (this) {
        PLUS_JAKARTA -> PlusJakartaFontFamily
        SPACE_GROTESK -> SpaceGroteskFontFamily
        OUTFIT -> OutfitFontFamily
        JETBRAINS_MONO -> JetBrainsMonoFontFamily
        SYSTEM -> FontFamily.Default
    }

    companion object {
        fun fromId(id: String): SonicFontOption = entries.firstOrNull { it.id == id } ?: PLUS_JAKARTA
    }
}

fun buildSonicTypography(
    displayFamily: FontFamily = SpaceGroteskFontFamily,
    bodyFamily: FontFamily = PlusJakartaFontFamily
): Typography = Typography(
    displaySmall = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.25).sp
    ),
    titleLarge = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = bodyFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = bodyFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = bodyFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = bodyFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    )
)

val Typography = buildSonicTypography()
