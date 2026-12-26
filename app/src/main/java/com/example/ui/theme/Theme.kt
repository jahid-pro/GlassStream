package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

@Immutable
data class GlassConfig(
    val accentPrimary: Color = AccentPresets[0].primary,
    val accentSecondary: Color = AccentPresets[0].secondary,
    val accentTertiary: Color = AccentPresets[0].tertiary,
    val dynamicOrbPrimary: Color = AccentPresets[0].primary,
    val dynamicOrbSecondary: Color = AccentPresets[0].secondary,
    val glassIntensity: Float = 0.85f,
    val reduceTransparency: Boolean = false,
    val reduceMotion: Boolean = false
)

val LocalGlassConfig = staticCompositionLocalOf { GlassConfig() }

val GlassShapes = Shapes(
    small = RoundedCornerShape(20.dp),
    medium = RoundedCornerShape(28.dp),
    large = RoundedCornerShape(36.dp)
)

@Composable
fun GlassStreamTheme(
    glassConfig: GlassConfig = GlassConfig(),
    languageCode: String = "en",
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary = glassConfig.accentPrimary,
        onPrimary = ObsidianVoid,
        secondary = glassConfig.accentSecondary,
        onSecondary = ObsidianVoid,
        tertiary = glassConfig.accentTertiary,
        background = ObsidianVoid,
        onBackground = TextPrimary,
        surface = ObsidianSurface,
        onSurface = TextPrimary,
        surfaceVariant = ElevatedSlate,
        onSurfaceVariant = TextSecondary,
        outline = GlassRimSoft,
        error = StatusError,
        onError = ObsidianVoid
    )

    CompositionLocalProvider(
        LocalGlassConfig provides glassConfig,
        LocalAppStrings provides stringsForLanguage(languageCode)
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GlassTypography,
            shapes = GlassShapes,
            content = content
        )
    }
}
