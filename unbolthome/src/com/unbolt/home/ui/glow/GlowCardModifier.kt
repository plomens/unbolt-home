/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.ui.glow

import android.provider.Settings
import android.view.View
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.unbolt.home.animations.HomeAnimationPrefs
import com.unbolt.home.preferences2.asState
import com.unbolt.home.preferences2.preferenceManager2
import com.unbolt.home.theme.LauncherThemeController

private val NoSweep = mutableFloatStateOf(0f)
private val NoBreath = mutableFloatStateOf(1f)

/**
 * Everything a Compose card needs to draw the family glow: the preset accent,
 * whether the glow is on, the beam position for the one or two feature surfaces
 * that show it, and the breath multiplier shared by every card.
 */
@Immutable
data class GlowCardStyle(
    val accent: Color,
    val enabled: Boolean,
    val sweep: State<Float>,
    val breath: State<Float>,
)

/**
 * The active glow style. [GlowSweepHost] owns the shared clock; cards outside a
 * host fall back to "no glow" instead of starting their own.
 */
val LocalGlowCard = staticCompositionLocalOf {
    GlowCardStyle(
        accent = Color.Transparent,
        enabled = false,
        sweep = NoSweep,
        breath = NoBreath,
    )
}

/**
 * Reads the glow style from the launcher settings and the selected theme preset.
 * Recomposes when the preset or the glow toggle changes so the accent always
 * follows the six presets.
 */
@Composable
fun rememberGlowCardStyle(): GlowCardStyle {
    val context = LocalContext.current
    val prefs = preferenceManager2()
    // Read as state so a preset change recomposes everything that glows.
    val preset by prefs.themePreset.asState()
    val glowPreference by prefs.glowCards.asState()

    val reducedMotion = remember(context) {
        HomeAnimationPrefs.resolvedProfile(context) == "reduced" ||
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) <= 0f
    }
    val accent = remember(preset, context) {
        Color(LauncherThemeController.presetPalette(context).primary)
    }
    return GlowCardStyle(
        accent = accent,
        enabled = glowPreference && !reducedMotion,
        sweep = NoSweep,
        breath = NoBreath,
    )
}

/**
 * Hosts the one glow clock of a screen — the beam and the breathing halo — and
 * publishes it to every [glowCard] below. The animations only exist while the
 * window is visible, so a backgrounded settings screen stops animating instead
 * of burning frames.
 */
@Composable
fun GlowSweepHost(content: @Composable () -> Unit) {
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val style = rememberGlowCardStyle()
    var windowVisible by remember(view) {
        mutableStateOf(view.isAttachedToWindow && view.windowVisibility == View.VISIBLE)
    }

    // API 34+ gets the real window-visibility callback; older releases use the attach
    // state plus the owner's lifecycle, so the glow still animates on API 26+. The
    // platform listener is never referenced below 34 (see watchWindowVisibility).
    DisposableEffect(view, lifecycleOwner) {
        val watcher = view.watchWindowVisibility(lifecycleOwner) { visible ->
            windowVisible = visible
        }
        onDispose { watcher.stop() }
    }

    if (style.enabled && windowVisible) {
        val transition = rememberInfiniteTransition(label = "glow-clock")
        // Beam position, for the feature surfaces only.
        val sweep = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(GlowSweep.PERIOD_MS.toInt(), easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "glow-sweep-progress",
        )
        // Halo breath: 4.5 s out, 4.5 s back, eased at both ends. Same frame
        // clock as the beam, so every card shares one animator.
        val breath = transition.animateFloat(
            initialValue = GlowSweep.BREATH_MIN,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    (GlowSweep.BREATH_PERIOD_MS / 2).toInt(),
                    easing = FastOutSlowInEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "glow-breath",
        )
        CompositionLocalProvider(
            LocalGlowCard provides style.copy(sweep = sweep, breath = breath),
            content = content,
        )
    } else {
        CompositionLocalProvider(
            LocalGlowCard provides style.copy(enabled = false),
            content = content,
        )
    }
}

/** The glow of the current screen, for callers that want its accent. */
val glowCardStyle: GlowCardStyle
    @Composable get() = LocalGlowCard.current

/**
 * Draws the family card glow behind and over this surface: the preset accent
 * halo (breathing with the screen's shared clock), the 1 dp accent rim, and —
 * only when [beam] is true — the travelling line.
 *
 * The beam is a feature treatment: pass `beam = true` for at most one or two
 * surfaces per screen. Every other card just breathes.
 *
 * It only adds drawing — no padding, clip or layout is introduced, so existing
 * cards keep their size, text and hit areas exactly.
 */
fun Modifier.glowCard(
    shape: Shape,
    style: GlowCardStyle,
    beam: Boolean = false,
): Modifier {
    if (!style.enabled) {
        return this
    }
    return drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val path = Path().apply { addOutline(outline) }
        val accent = style.accent
        val rim = accent.copy(alpha = LauncherGlowCard.BORDER_ALPHA)
        // Precomputed once per size change: the draw lambdas must not allocate.
        val rimStroke = Stroke(width = 1.dp.toPx())
        val haloBrush = Brush.radialGradient(
            colors = listOf(
                accent.copy(alpha = LauncherGlowCard.HALO_ALPHA * 0.65f),
                Color.Transparent,
            ),
            center = Offset(size.width * 0.5f, size.height * 0.2f),
            radius = size.maxDimension,
        )

        onDrawBehind {
            // A radial accent wash, scaled up slightly so it reads as light
            // spilling out from behind the card. Read in the draw phase so the
            // breath invalidates draw only, never composition.
            val haloAlpha = style.breath.value
            if (haloAlpha > 0f) {
                scale(scaleX = 1.02f, scaleY = 1.03f) {
                    drawPath(path = path, brush = haloBrush, alpha = haloAlpha)
                }
            }
        }

        onDrawWithContent {
            drawContent()
            drawPath(path = path, color = rim, style = rimStroke)

            if (!beam) {
                return@onDrawWithContent
            }
            val progress = style.sweep.value
            if (progress <= 0f) {
                return@onDrawWithContent
            }
            clipPath(path) {
                val slope = size.height * 0.28f
                val margin = 18.dp.toPx()
                val x = -slope - margin + (size.width + slope + margin * 2f) * progress
                val start = Offset(x, 0f)
                val end = Offset(x + slope, size.height)
                drawLine(
                    color = accent.copy(alpha = LauncherGlowCard.BEAM_GLOW_ALPHA),
                    start = start,
                    end = end,
                    strokeWidth = LauncherGlowCard.BEAM_GLOW_WIDTH_DP.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = accent.copy(alpha = LauncherGlowCard.BEAM_CORE_ALPHA),
                    start = start,
                    end = end,
                    strokeWidth = LauncherGlowCard.BEAM_CORE_WIDTH_DP.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color.White.copy(alpha = LauncherGlowCard.BEAM_SPARK_ALPHA),
                    start = start,
                    end = end,
                    strokeWidth = LauncherGlowCard.BEAM_SPARK_WIDTH_DP.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

