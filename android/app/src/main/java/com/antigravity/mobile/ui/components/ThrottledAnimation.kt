package com.antigravity.mobile.ui.components

import android.animation.ValueAnimator
import android.os.SystemClock
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay

/**
 * Low-power replacement for [androidx.compose.animation.core.rememberInfiniteTransition] on
 * high-refresh-rate (120Hz) displays.
 *
 * Instead of scheduling a Compose frame on every display VSYNC (120 FPS), this advances a
 * [State]<[Float]> at [targetFps] (default 24 FPS) using wall-clock uptime so animation speed
 * remains identical while cutting RenderThread / SurfaceFlinger / GPU wakeups by ~80%.
 *
 * Callers should read `.value` inside `graphicsLayer {}`, `Canvas {}`, or `drawWithContent {}`
 * to avoid triggering recomposition.
 */
@Composable
fun rememberThrottledInfiniteFloat(
    initialValue: Float,
    targetValue: Float,
    durationMillis: Int,
    repeatMode: RepeatMode = RepeatMode.Reverse,
    easing: Easing = FastOutSlowInEasing,
    targetFps: Int = 24,
    enabled: Boolean = true,
    maxCycles: Int = Int.MAX_VALUE
): State<Float> {
    val state = remember(initialValue, targetValue) { mutableFloatStateOf(initialValue) }

    LaunchedEffect(initialValue, targetValue, durationMillis, repeatMode, easing, targetFps, enabled, maxCycles) {
        if (!enabled || durationMillis <= 0 || !ValueAnimator.areAnimatorsEnabled()) {
            state.floatValue = initialValue
            return@LaunchedEffect
        }
        val frameIntervalMs = (1000L / targetFps.coerceIn(1, 60)).coerceAtLeast(16L)
        val startMs = SystemClock.uptimeMillis()
        val durationLong = durationMillis.toLong()
        while (true) {
            val elapsed = SystemClock.uptimeMillis() - startMs
            val cycle = (elapsed / durationLong).toInt()
            if (maxCycles != Int.MAX_VALUE && cycle >= maxCycles) {
                state.floatValue = initialValue
                break
            }
            val rawFraction = (elapsed % durationLong).toFloat() / durationMillis.toFloat()
            val fraction = if (repeatMode == RepeatMode.Reverse && (cycle % 2 == 1)) {
                1f - rawFraction
            } else {
                rawFraction
            }
            val eased = easing.transform(fraction.coerceIn(0f, 1f))
            state.floatValue = initialValue + (targetValue - initialValue) * eased
            delay(frameIntervalMs)
        }
    }

    return state
}
