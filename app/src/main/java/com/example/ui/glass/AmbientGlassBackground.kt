package com.example.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.LocalGlassConfig
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AmbientGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val config = LocalGlassConfig.current
    val orbPrimary by animateColorAsState(
        targetValue = config.dynamicOrbPrimary,
        animationSpec = tween(durationMillis = 900),
        label = "orbPrimary"
    )
    val orbSecondary by animateColorAsState(
        targetValue = config.dynamicOrbSecondary,
        animationSpec = tween(durationMillis = 900),
        label = "orbSecondary"
    )
    val orbTertiary by animateColorAsState(
        targetValue = config.accentTertiary,
        animationSpec = tween(durationMillis = 900),
        label = "orbTertiary"
    )

    val transition = rememberInfiniteTransition(label = "ambientOrbs")
    val phase1 by if (config.reduceMotion) {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0.25f) }
    } else {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 24_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase1"
        )
    }
    val phase2 by if (config.reduceMotion) {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(2.1f) }
    } else {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 34_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase2"
        )
    }
    val phase3 by if (config.reduceMotion) {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(4.2f) }
    } else {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 40_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase3"
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianSurface, ObsidianVoid, Color(0xFF04050A))
                )
            )
    ) {
        if (!config.reduceTransparency) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val intensity = config.glassIntensity.coerceIn(0.25f, 1.2f)

                // Orb 1: top-left drifting bloom
                val c1 = Offset(
                    x = w * (0.22f + 0.14f * cos(phase1)),
                    y = h * (0.16f + 0.08f * sin(phase1))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            orbPrimary.copy(alpha = 0.28f * intensity),
                            orbPrimary.copy(alpha = 0.08f * intensity),
                            Color.Transparent
                        ),
                        center = c1,
                        radius = w * 0.72f
                    ),
                    radius = w * 0.72f,
                    center = c1
                )

                // Orb 2: mid-right secondary bloom
                val c2 = Offset(
                    x = w * (0.82f + 0.12f * sin(phase2)),
                    y = h * (0.44f + 0.10f * cos(phase2))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            orbSecondary.copy(alpha = 0.24f * intensity),
                            orbSecondary.copy(alpha = 0.06f * intensity),
                            Color.Transparent
                        ),
                        center = c2,
                        radius = w * 0.65f
                    ),
                    radius = w * 0.65f,
                    center = c2
                )

                // Orb 3: lower-center subtle aura
                val c3 = Offset(
                    x = w * (0.45f + 0.16f * cos(phase3)),
                    y = h * (0.84f + 0.07f * sin(phase3))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            orbTertiary.copy(alpha = 0.20f * intensity),
                            orbTertiary.copy(alpha = 0.05f * intensity),
                            Color.Transparent
                        ),
                        center = c3,
                        radius = w * 0.68f
                    ),
                    radius = w * 0.68f,
                    center = c3
                )
            }
        }
        content()
    }
}
