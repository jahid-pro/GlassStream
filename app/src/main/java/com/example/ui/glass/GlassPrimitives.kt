package com.example.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.ElevatedSlateHigh
import com.example.ui.theme.GlassRimSoft
import com.example.ui.theme.LocalGlassConfig

enum class GlassVariant {
    Regular,
    Clear,
    Thin,
    Thick,
    Tinted,
    Interactive,
    FrostedChrome
}

enum class GlassRadius(val dp: Dp) {
    Small(20.dp),
    Medium(28.dp),
    Large(36.dp),
    Pill(999.dp)
}

fun glassShape(radius: GlassRadius): Shape =
    if (radius == GlassRadius.Pill) CircleShape else RoundedCornerShape(radius.dp)

@Composable
fun Glass(
    modifier: Modifier = Modifier,
    variant: GlassVariant = GlassVariant.Regular,
    radius: GlassRadius = GlassRadius.Medium,
    tintColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    scrollShift: Float = 0f,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val config = LocalGlassConfig.current
    val shape = glassShape(radius)
    val tilt = rememberDeviceTilt()
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null && !config.reduceMotion) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "glassPressScale"
    )

    val intensity = config.glassIntensity.coerceIn(0.35f, 1.2f)
    val baseAlpha = when (variant) {
        GlassVariant.Clear -> 0.05f
        GlassVariant.Thin -> 0.08f
        GlassVariant.Regular -> 0.11f
        GlassVariant.Thick -> 0.17f
        GlassVariant.Tinted -> 0.14f
        GlassVariant.Interactive -> 0.13f
        GlassVariant.FrostedChrome -> 0.14f
    } * intensity + (if (isPressed) 0.07f else 0f)

    val resolvedTint = tintColor ?: config.accentPrimary
    val fillTop by animateColorAsState(
        targetValue = when {
            config.reduceTransparency -> ElevatedSlateHigh
            variant == GlassVariant.FrostedChrome -> Color(0xDF131A2C)
            variant == GlassVariant.Tinted -> resolvedTint.copy(alpha = (baseAlpha + 0.08f).coerceAtMost(0.45f))
            else -> Color.White.copy(alpha = (baseAlpha + 0.04f).coerceAtMost(0.32f))
        },
        label = "glassFillTop"
    )
    val fillBottom by animateColorAsState(
        targetValue = when {
            config.reduceTransparency -> ElevatedSlate
            variant == GlassVariant.FrostedChrome -> Color(0xF2070A14)
            variant == GlassVariant.Tinted -> resolvedTint.copy(alpha = (baseAlpha * 0.55f).coerceAtMost(0.28f))
            else -> Color(0xFF0E1322).copy(alpha = (0.55f * intensity).coerceAtMost(0.78f))
        },
        label = "glassFillBottom"
    )

    val rimBrush = if (config.reduceTransparency) {
        Brush.linearGradient(listOf(GlassRimSoft, GlassRimSoft))
    } else {
        val shiftX = (tilt.x * 160f) + (scrollShift * 0.15f)
        val shiftY = (tilt.y * 160f)
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isPressed) 0.65f else 0.42f),
                resolvedTint.copy(alpha = 0.18f),
                Color.White.copy(alpha = 0.04f)
            ),
            start = Offset(shiftX, shiftY),
            end = Offset(600f + shiftX, 600f + shiftY)
        )
    }

    val clickableMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = Color.White.copy(alpha = 0.25f)),
            role = Role.Button
        ) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .shadow(
                elevation = if (variant == GlassVariant.Clear) 2.dp else 14.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = resolvedTint.copy(alpha = 0.18f)
            )
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(colors = listOf(fillTop, fillBottom)),
                shape = shape
            )
            .border(width = 1.dp, brush = rimBrush, shape = shape)
            .drawWithContent {
                drawContent()
                if (!config.reduceTransparency) {
                    // Inner top-edge specular sheen
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.28f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(size.width * 0.12f, 1.5f),
                        end = Offset(size.width * 0.88f, 1.5f),
                        strokeWidth = 1.5f
                    )
                }
            }
            .then(clickableMod)
            .padding(contentPadding),
        content = content
    )
}
