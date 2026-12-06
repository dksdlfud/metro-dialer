package com.metrodialer.app.ui.motion

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroSpec
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sign

/**
 * Authentic Microsoft Windows Phone 8 / 8.1 Motion Physics Constants & Curves.
 * Ported from Windows Phone Toolkit (TiltEffect.cs, TurnstileFeatherEffect.cs, SwivelFullScreenIn.xaml),
 * WinJS (Animations.js), and microsoft-ui-xaml (Pivot_Partial.cpp).
 */
object MetroCurves {
    /** Silverlight ExponentialEase(exponent, easeOut): WP8 universal transition curve (k = 6). */
    class Exponential(private val k: Double = 6.0, private val easeOut: Boolean = true) : Easing {
        private val denom = exp(k) - 1.0
        private fun easeIn(t: Double) = (exp(k * t) - 1.0) / denom
        override fun transform(fraction: Float): Float {
            if (fraction <= 0f) return 0f
            if (fraction >= 1f) return 1f
            val f = fraction.toDouble()
            return (if (easeOut) 1.0 - easeIn(1.0 - f) else easeIn(f)).toFloat()
        }
    }

    val EASE_OUT_6: Easing = Exponential(6.0, easeOut = true)
    val EASE_IN_6: Easing = Exponential(6.0, easeOut = false)

    /** TiltEffect.LogarithmicEase: ln(t + 1) / ln(2) */
    val LOGARITHMIC: Easing = Easing { t ->
        if (t <= 0f) 0f else if (t >= 1f) 1f else (ln(t.toDouble() + 1.0) / ln(2.0)).toFloat()
    }

    /** WinJS turnstileForwardIn / turnstileBackwardIn (300ms). */
    val TURN_IN: Easing = CubicBezierEasing(0.01f, 0.975f, 0.4775f, 0.9775f)

    /** WinJS turnstileForwardOut / turnstileBackwardOut (128ms). */
    val TURN_OUT: Easing = CubicBezierEasing(0.4925f, 0.01f, 0.7675f, -0.01f)

    /** Pivot_Partial.cpp KeySpline(0.1, 0.9, 0.2, 1.0) for Pivot fly-in & header glide. */
    val FLY_SPLINE: Easing = CubicBezierEasing(0.1f, 0.9f, 0.2f, 1.0f)

    /** Live Tile 3D Flip curves (400ms per half). */
    val FLIP_IN: Easing = CubicBezierEasing(0.55f, 0f, 1f, 0.45f)
    val FLIP_OUT: Easing = CubicBezierEasing(0f, 0.55f, 0.45f, 1f)

    /** Official WP8 timing constants (ms). */
    const val TURN_IN_MS = 300
    const val TURN_OUT_MS = 128
    const val FEATHER_STEP_MS = 45
    const val FEATHER_CAP_MS = 450
    const val SWIVEL_MS = 350
    const val TILT_RETURN_DELAY_MS = 180L
    const val TILT_RETURN_MS = 100
    const val FLIP_HALF_MS = 400

    /** TiltEffect.cs physical limits. */
    const val MAX_TILT_RAD = 0.30
    const val MAX_DEPRESSION_PX = 25.0

    /** Turnstile rotation angles (Android rotationY sign-inverted from Silverlight PlaneProjection). */
    const val FORWARD_IN_DEG = 80f
    const val FORWARD_OUT_DEG = -50f
    const val BACKWARD_IN_DEG = -50f
    const val BACKWARD_OUT_DEG = 80f
    const val SWIVEL_IN_DEG = 30f
}

/**
 * True Windows Phone 8 3D Directional Perspective Tilt Surface (TiltEffect.cs exact port):
 * - Tilts toward the exact finger touch coordinates (rotationX + rotationY up to 0.3 rad)
 * - Depresses inward when pressed near the center (scale down to ~0.975)
 * - Holds briefly (180ms) after tap then returns with LogarithmicEase over 100ms
 * - Supports click, long-click, sharp border, and instant Accent flash feedback.
 */
@Composable
fun Metro3DTiltBox(
    modifier: Modifier = Modifier,
    backgroundColor: Color = LocalMetroColors.current.surface,
    pressedColor: Color = LocalMetroColors.current.accent,
    borderColor: Color? = null,
    borderWidth: Dp = MetroSpec.BORDER_THICKNESS,
    enabled: Boolean = true,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current.density
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val longPressTimeout = LocalViewConfiguration.current.longPressTimeoutMillis
    val scope = rememberCoroutineScope()

    var size by remember { mutableStateOf(IntSize.Zero) }
    var isPressed by remember { mutableStateOf(false) }

    var tiltRx by remember { mutableFloatStateOf(0f) }
    var tiltRy by remember { mutableFloatStateOf(0f) }
    var tiltScale by remember { mutableFloatStateOf(1f) }
    var returnJob by remember { mutableStateOf<Job?>(null) }

    fun applyTouchTilt(pos: Offset) {
        returnJob?.cancel()
        val w = size.width.toFloat()
        val h = size.height.toFloat()
        if (w <= 0f || h <= 0f) return
        val nx = (pos.x / w).coerceIn(0f, 1f).toDouble()
        val ny = (pos.y / h).coerceIn(0f, 1f).toDouble()
        val xm = abs(nx - 0.5)
        val ym = abs(ny - 0.5)
        val mag = xm + ym
        val xShare = if (mag > 0.0) xm / mag else 0.0
        val angleDeg = mag * MetroCurves.MAX_TILT_RAD * 180.0 / PI
        val scale = 1.0 - (1.0 - mag) * MetroCurves.MAX_DEPRESSION_PX / 1000.0

        tiltRy = (angleDeg * xShare * sign(nx - 0.5)).toFloat()
        tiltRx = (angleDeg * (1.0 - xShare) * sign(0.5 - ny)).toFloat()
        tiltScale = scale.toFloat()
    }

    fun releaseTilt(afterTap: Boolean) {
        returnJob?.cancel()
        val startRx = tiltRx
        val startRy = tiltRy
        val startScale = tiltScale
        if (startRx == 0f && startRy == 0f && startScale == 1f) return
        returnJob = scope.launch {
            if (afterTap) delay(MetroCurves.TILT_RETURN_DELAY_MS)
            val anim = Animatable(0f)
            anim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = MetroCurves.TILT_RETURN_MS,
                    easing = MetroCurves.LOGARITHMIC
                )
            ) {
                val f = value
                tiltRx = startRx * (1f - f)
                tiltRy = startRy * (1f - f)
                tiltScale = startScale + (1f - startScale) * f
            }
            tiltRx = 0f
            tiltRy = 0f
            tiltScale = 1f
        }
    }

    val animatedBg by animateColorAsState(
        targetValue = if (isPressed && enabled) pressedColor else backgroundColor,
        animationSpec = tween(durationMillis = if (isPressed) 35 else 130),
        label = "metro3DTiltBg"
    )

    val borderMod = if (borderColor != null) {
        Modifier.border(borderWidth, borderColor, RectangleShape)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .onSizeChanged { size = it }
            .graphicsLayer {
                rotationX = tiltRx
                rotationY = tiltRy
                scaleX = tiltScale
                scaleY = tiltScale
                cameraDistance = 12f * density
            }
            .background(animatedBg, RectangleShape)
            .then(borderMod)
            .pointerInput(enabled, onClick, onLongClick) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    applyTouchTilt(down.position)

                    var longTriggered = false
                    var canceled = false
                    val longJob = if (onLongClick != null) {
                        scope.launch {
                            delay(longPressTimeout)
                            if (isPressed && !canceled) {
                                longTriggered = true
                                isPressed = false
                                releaseTilt(afterTap = true)
                                onLongClick()
                            }
                        }
                    } else null

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null) {
                            canceled = true
                            break
                        }
                        if (change.isConsumed) {
                            canceled = true
                            break
                        }
                        val pos = change.position
                        val outOfBounds = pos.x < -touchSlop || pos.y < -touchSlop ||
                            pos.x > size.width + touchSlop || pos.y > size.height + touchSlop
                        val movedFar = (pos - down.position).getDistance() > touchSlop * 1.4f
                        if (outOfBounds || movedFar) {
                            canceled = true
                            break
                        }
                        if (change.changedToUpIgnoreConsumed()) {
                            break
                        }
                        applyTouchTilt(pos)
                    }

                    longJob?.cancel()
                    isPressed = false
                    if (!longTriggered) {
                        if (!canceled) {
                            releaseTilt(afterTap = true)
                            onClick()
                        } else {
                            releaseTilt(afterTap = false)
                        }
                    }
                }
            },
        contentAlignment = contentAlignment
    ) {
        content()
    }
}

/**
 * 3D Turnstile + Staggered Feather entrance (TurnstileFeatherEffect.cs + WinJS Animations.js):
 * Hinged at TransformOrigin(-0.2f, 0.5f) — 20% outside the left edge — rotating +80° -> 0° in 300ms
 * with staggered 45ms feather delay per item.
 */
fun Modifier.metroTurnstileFeather(
    index: Int,
    triggerKey: Any = Unit,
    forward: Boolean = true,
    enabled: Boolean = true
): Modifier = composed {
    if (!enabled) return@composed this
    val density = LocalDensity.current.density
    val startAngle = if (forward) MetroCurves.FORWARD_IN_DEG else MetroCurves.BACKWARD_IN_DEG
    val angle = remember(triggerKey) { Animatable(startAngle) }
    val visible = remember(triggerKey) { mutableStateOf(false) }

    LaunchedEffect(triggerKey) {
        visible.value = false
        angle.snapTo(startAngle)
        val delayMs = (index * MetroCurves.FEATHER_STEP_MS).coerceAtMost(MetroCurves.FEATHER_CAP_MS)
        if (delayMs > 0) delay(delayMs.toLong())
        visible.value = true
        angle.animateTo(
            targetValue = 0f,
            animationSpec = tween(
                durationMillis = MetroCurves.TURN_IN_MS,
                easing = MetroCurves.TURN_IN
            )
        )
    }

    this.graphicsLayer {
        transformOrigin = TransformOrigin(-0.2f, 0.5f)
        rotationY = angle.value
        alpha = if (visible.value) 1f else 0f
        cameraDistance = 14f * density
    }
}

/**
 * 3D Swivel entrance (SwivelFullScreenIn.xaml):
 * Rotates smoothly around the horizontal center axis (+30° -> 0° in 350ms with ExponentialEase(6)).
 */
fun Modifier.metroSwivelIn(
    triggerKey: Any = Unit,
    delayMillis: Int = 0,
    startAngle: Float = MetroCurves.SWIVEL_IN_DEG
): Modifier = composed {
    val density = LocalDensity.current.density
    val angle = remember(triggerKey) { Animatable(startAngle) }
    val alphaAnim = remember(triggerKey) { Animatable(0f) }

    LaunchedEffect(triggerKey) {
        angle.snapTo(startAngle)
        alphaAnim.snapTo(0f)
        if (delayMillis > 0) delay(delayMillis.toLong())
        launch {
            alphaAnim.animateTo(1f, tween(durationMillis = 120, easing = LinearEasing))
        }
        angle.animateTo(
            targetValue = 0f,
            animationSpec = tween(
                durationMillis = MetroCurves.SWIVEL_MS,
                easing = MetroCurves.EASE_OUT_6
            )
        )
    }

    this.graphicsLayer {
        rotationX = angle.value
        alpha = alphaAnim.value
        cameraDistance = 13f * density
    }
}

/**
 * Iconic Windows Phone 8 Indeterminate 5-Dot ProgressBar:
 * Five crisp 4dp square Accent dots accelerate from the left edge, slow down across the center,
 * and accelerate off the right edge in a seamless loop.
 */
@Composable
fun MetroProgressDots(
    modifier: Modifier = Modifier,
    dotColor: Color = LocalMetroColors.current.accent,
    dotSize: Dp = 4.5.dp
) {
    val infinite = rememberInfiniteTransition(label = "wp8ProgressDots")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wp8ProgressPhase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(dotSize + 4.dp)
    ) {
        val w = size.width
        val dotPx = dotSize.toPx()
        val y = (size.height - dotPx) / 2f
        val dotCount = 5
        val stagger = 0.065f

        for (i in 0 until dotCount) {
            val raw = (phase - i * stagger)
            val t = ((raw % 1f) + 1f) % 1f
            // Active window [0.0, 0.78]; pause briefly before next wave
            if (t > 0.78f) continue
            val u = t / 0.78f
            // Classic WP8 S-curve: fast entry -> slow cruise across center -> fast exit
            val xNorm = when {
                u < 0.30f -> {
                    val p = u / 0.30f
                    val eased = 1f - (1f - p) * (1f - p) * (1f - p)
                    -0.06f + eased * 0.42f
                }
                u < 0.70f -> {
                    val p = (u - 0.30f) / 0.40f
                    0.36f + p * 0.28f
                }
                else -> {
                    val p = (u - 0.70f) / 0.30f
                    val eased = p * p * p
                    0.64f + eased * 0.44f
                }
            }
            val alpha = when {
                u < 0.08f -> u / 0.08f
                u > 0.90f -> (1f - u) / 0.10f
                else -> 1f
            }.coerceIn(0f, 1f)

            drawRect(
                color = dotColor.copy(alpha = alpha),
                topLeft = Offset(xNorm * w - dotPx / 2f, y),
                size = Size(dotPx, dotPx)
            )
        }
    }
}
