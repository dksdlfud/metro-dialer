package com.metrodialer.app.ui.motion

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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
 * Authentic Microsoft Windows Phone 8 / 8.1 Motion Physics Constants & Precomputed LUT Curves.
 * Powered by 256-entry FloatArray LUTs so 120Hz animations execute zero exp()/ln() math per frame.
 */
object MetroCurves {
    private const val LUT_SIZE = 256

    private class LutEasing(private val lut: FloatArray) : Easing {
        override fun transform(fraction: Float): Float {
            if (fraction <= 0f) return 0f
            if (fraction >= 1f) return 1f
            val scaled = fraction * LUT_SIZE
            val idx = scaled.toInt()
            if (idx >= LUT_SIZE) return 1f
            val rem = scaled - idx
            val a = lut[idx]
            return a + (lut[idx + 1] - a) * rem
        }
    }

    private fun buildExpLut(k: Double, easeOut: Boolean): FloatArray {
        val denom = exp(k) - 1.0
        return FloatArray(LUT_SIZE + 1) { i ->
            val f = i.toDouble() / LUT_SIZE.toDouble()
            val v = if (easeOut) {
                1.0 - (exp(k * (1.0 - f)) - 1.0) / denom
            } else {
                (exp(k * f) - 1.0) / denom
            }
            v.toFloat()
        }
    }

    private fun buildLogLut(): FloatArray {
        val invLn2 = 1.0 / ln(2.0)
        return FloatArray(LUT_SIZE + 1) { i ->
            val f = i.toDouble() / LUT_SIZE.toDouble()
            (ln(f + 1.0) * invLn2).toFloat()
        }
    }

    /** Silverlight ExponentialEase(exponent=6, easeOut) backed by O(1) LUT. */
    val EASE_OUT_6: Easing = LutEasing(buildExpLut(6.0, easeOut = true))
    val EASE_IN_6: Easing = LutEasing(buildExpLut(6.0, easeOut = false))

    /** TiltEffect.LogarithmicEase: ln(t + 1) / ln(2) backed by O(1) LUT. */
    val LOGARITHMIC: Easing = LutEasing(buildLogLut())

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
    const val MAX_TILT_DEG = (MAX_TILT_RAD * 180.0 / PI).toFloat()
    const val MAX_DEPRESSION_SCALE = 0.025f

    /** Turnstile rotation angles (Android rotationY sign-inverted from Silverlight PlaneProjection). */
    const val FORWARD_IN_DEG = 80f
    const val FORWARD_OUT_DEG = -50f
    const val BACKWARD_IN_DEG = -50f
    const val BACKWARD_OUT_DEG = 80f
    const val SWIVEL_IN_DEG = 30f
}

/**
 * Non-snapshot mutable runtime state for Metro3DTiltBox so size changes, press tracking,
 * and coroutine jobs never trigger Compose recomposition.
 */
private class TiltRuntimeHolder {
    var size: IntSize = IntSize.Zero
    var isPressed: Boolean = false
    var returnJob: Job? = null
    var colorJob: Job? = null
}

/**
 * Zero-Recomposition Windows Phone 8 3D Directional Perspective Tilt Surface:
 * - Reads tilt & press color progress STRICTLY in GPU graphicsLayer / drawBehind phases
 * - Zero recompositions on touch down, finger drag, tilt animation, or press flash
 * - Uses rememberUpdatedState so pointerInput never tears down on parent recompositions.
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

    val latestOnClick by rememberUpdatedState(onClick)
    val latestOnLongClick by rememberUpdatedState(onLongClick)
    val latestBgColor by rememberUpdatedState(backgroundColor)
    val latestPressedColor by rememberUpdatedState(pressedColor)

    val holder = remember { TiltRuntimeHolder() }
    val tiltRx = remember { mutableFloatStateOf(0f) }
    val tiltRy = remember { mutableFloatStateOf(0f) }
    val tiltScale = remember { mutableFloatStateOf(1f) }
    val pressProgress = remember { Animatable(0f) }

    fun animatePressColor(pressed: Boolean) {
        holder.colorJob?.cancel()
        holder.colorJob = scope.launch {
            pressProgress.animateTo(
                targetValue = if (pressed) 1f else 0f,
                animationSpec = tween(durationMillis = if (pressed) 32 else 120)
            )
        }
    }

    fun applyTouchTilt(pos: Offset) {
        holder.returnJob?.cancel()
        val w = holder.size.width.toFloat()
        val h = holder.size.height.toFloat()
        if (w <= 0f || h <= 0f) return
        val nx = (pos.x / w).coerceIn(0f, 1f)
        val ny = (pos.y / h).coerceIn(0f, 1f)
        val xm = abs(nx - 0.5f)
        val ym = abs(ny - 0.5f)
        val mag = xm + ym
        val xShare = if (mag > 0f) xm / mag else 0f
        val angleDeg = mag * MetroCurves.MAX_TILT_DEG
        val scale = 1f - (1f - mag) * MetroCurves.MAX_DEPRESSION_SCALE

        tiltRy.floatValue = angleDeg * xShare * sign(nx - 0.5f)
        tiltRx.floatValue = angleDeg * (1f - xShare) * sign(0.5f - ny)
        tiltScale.floatValue = scale
    }

    fun releaseTilt(afterTap: Boolean) {
        holder.returnJob?.cancel()
        val startRx = tiltRx.floatValue
        val startRy = tiltRy.floatValue
        val startScale = tiltScale.floatValue
        if (startRx == 0f && startRy == 0f && startScale == 1f) return
        holder.returnJob = scope.launch {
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
                tiltRx.floatValue = startRx * (1f - f)
                tiltRy.floatValue = startRy * (1f - f)
                tiltScale.floatValue = startScale + (1f - startScale) * f
            }
            tiltRx.floatValue = 0f
            tiltRy.floatValue = 0f
            tiltScale.floatValue = 1f
        }
    }

    val borderMod = if (borderColor != null) {
        Modifier.border(borderWidth, borderColor, RectangleShape)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .onSizeChanged { holder.size = it }
            .graphicsLayer {
                rotationX = tiltRx.floatValue
                rotationY = tiltRy.floatValue
                val s = tiltScale.floatValue
                scaleX = s
                scaleY = s
                cameraDistance = 12f * density
            }
            .drawBehind {
                val p = if (enabled) pressProgress.value else 0f
                val bg = latestBgColor
                val col = if (p <= 0.001f) {
                    bg
                } else if (p >= 0.999f) {
                    latestPressedColor
                } else {
                    lerp(bg, latestPressedColor, p)
                }
                if (col.alpha > 0f) {
                    drawRect(color = col)
                }
            }
            .then(borderMod)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    holder.isPressed = true
                    animatePressColor(true)
                    applyTouchTilt(down.position)

                    var longTriggered = false
                    var canceled = false
                    val longCallback = latestOnLongClick
                    val longJob = if (longCallback != null) {
                        scope.launch {
                            delay(longPressTimeout)
                            if (holder.isPressed && !canceled) {
                                longTriggered = true
                                holder.isPressed = false
                                animatePressColor(false)
                                releaseTilt(afterTap = true)
                                latestOnLongClick?.invoke()
                            }
                        }
                    } else null

                    val maxMoveSq = (touchSlop * 1.4f) * (touchSlop * 1.4f)
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || change.isConsumed) {
                            canceled = true
                            break
                        }
                        val pos = change.position
                        val outOfBounds = pos.x < -touchSlop || pos.y < -touchSlop ||
                            pos.x > holder.size.width + touchSlop || pos.y > holder.size.height + touchSlop
                        val dx = pos.x - down.position.x
                        val dy = pos.y - down.position.y
                        if (outOfBounds || (dx * dx + dy * dy) > maxMoveSq) {
                            canceled = true
                            break
                        }
                        if (change.changedToUpIgnoreConsumed()) {
                            break
                        }
                        applyTouchTilt(pos)
                    }

                    longJob?.cancel()
                    holder.isPressed = false
                    animatePressColor(false)
                    if (!longTriggered) {
                        if (!canceled) {
                            releaseTilt(afterTap = true)
                            latestOnClick()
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
 * Skips immediately with zero allocation when [enabled] is false.
 */
fun Modifier.metroTurnstileFeather(
    index: Int,
    triggerKey: Any = Unit,
    forward: Boolean = true,
    enabled: Boolean = true
): Modifier {
    if (!enabled) return this
    return composed {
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
}

/**
 * 3D Swivel entrance (SwivelFullScreenIn.xaml):
 * Rotates smoothly around the horizontal center axis (+30° -> 0° in 350ms with LUT ExponentialEase(6)).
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
 * Reads animation phase strictly inside Canvas draw scope for zero recomposition overhead.
 */
@Composable
fun MetroProgressDots(
    modifier: Modifier = Modifier,
    dotColor: Color = LocalMetroColors.current.accent,
    dotSize: Dp = 4.5.dp
) {
    val infinite = rememberInfiniteTransition(label = "wp8ProgressDots")
    val phaseState = infinite.animateFloat(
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
        val phase = phaseState.value
        val w = size.width
        val dotPx = dotSize.toPx()
        val y = (size.height - dotPx) / 2f
        val dotCount = 5
        val stagger = 0.065f

        for (i in 0 until dotCount) {
            val raw = (phase - i * stagger)
            val t = ((raw % 1f) + 1f) % 1f
            if (t > 0.78f) continue
            val u = t / 0.78f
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
