package org.tirasweel.kaimonologger.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import org.tirasweel.kaimonologger.data.FontSizePreset

private val LightColors = lightColorScheme(
    primary = Color(0xFF256D5C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEEE3),
    onPrimaryContainer = Color(0xFF0A382D),
    secondary = Color(0xFF4A635D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBE6E1),
    onSecondaryContainer = Color(0xFF1A2F2A),
    surface = Color(0xFFFAFDFB),
    surfaceContainerLow = Color(0xFFF3F7F5),
    outlineVariant = Color(0xFFD5DFDA),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF83D5C0),
    onPrimary = Color(0xFF00382C),
    primaryContainer = Color(0xFF115142),
    onPrimaryContainer = Color(0xFFA7F2DD),
    secondary = Color(0xFFB1CCC4),
    onSecondary = Color(0xFF1D352F),
    secondaryContainer = Color(0xFF334B45),
    onSecondaryContainer = Color(0xFFCDE8E0),
    surface = Color(0xFF101513),
    surfaceContainerLow = Color(0xFF181E1C),
    outlineVariant = Color(0xFF36423E),
)

private fun TextUnit.scaledBy(scale: Float): TextUnit =
    if (isSpecified) this * scale else this

private fun TextStyle.scaledBy(scale: Float): TextStyle =
    copy(
        fontSize = fontSize.scaledBy(scale),
        lineHeight = lineHeight.scaledBy(scale),
    )

fun scaledTypography(scale: Float): Typography {
    if (scale == 1.0f) return Typography()
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.scaledBy(scale),
        displayMedium = base.displayMedium.scaledBy(scale),
        displaySmall = base.displaySmall.scaledBy(scale),
        headlineLarge = base.headlineLarge.scaledBy(scale),
        headlineMedium = base.headlineMedium.scaledBy(scale),
        headlineSmall = base.headlineSmall.scaledBy(scale),
        titleLarge = base.titleLarge.scaledBy(scale),
        titleMedium = base.titleMedium.scaledBy(scale),
        titleSmall = base.titleSmall.scaledBy(scale),
        bodyLarge = base.bodyLarge.scaledBy(scale),
        bodyMedium = base.bodyMedium.scaledBy(scale),
        bodySmall = base.bodySmall.scaledBy(scale),
        labelLarge = base.labelLarge.scaledBy(scale),
        labelMedium = base.labelMedium.scaledBy(scale),
        labelSmall = base.labelSmall.scaledBy(scale),
    )
}

@Composable
fun KaimonoTheme(
    fontSizePreset: FontSizePreset = FontSizePreset.Compact,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    val typography = remember(fontSizePreset) { scaledTypography(fontSizePreset.scale) }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        content = content,
    )
}
