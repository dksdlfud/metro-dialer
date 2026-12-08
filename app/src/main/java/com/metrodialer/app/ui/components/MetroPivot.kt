package com.metrodialer.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrodialer.app.ui.motion.LocalMetroDragPreview
import com.metrodialer.app.ui.motion.MetroCurves
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Controller for the authentic Windows Phone 8.1 Infinite Ring Pivot
 * (ported from microsoft-ui-xaml Pivot_Partial.cpp & PivotStateMachine.cpp).
 */
@Stable
class MetroPivotState(
    val pageCount: Int,
    initialPage: Int = 0,
    private val scope: CoroutineScope
) {
    var currentPage by mutableIntStateOf(ring(initialPage))
        internal set

    /** Visual first header index during transitions. */
    var headerFirst by mutableIntStateOf(ring(initialPage))
        internal set

    /** Highlighted header index (switches at 50% drag threshold). */
    var headerSelected by mutableIntStateOf(ring(initialPage))
        internal set

    /** Horizontal header offset in px (driven by drag or Fly-spline animation). */
    var headerOffsetPx by mutableFloatStateOf(0f)
        internal set

    /** Current content horizontal drag offset in px (0 when idle). */
    var dragDxPx by mutableFloatStateOf(0f)
        internal set

    /** Adjacent page currently visible during panning (-1 if none). */
    var neighborPage by mutableIntStateOf(-1)
        internal set

    /** Fly-out / Fly-in transform state for header taps. */
    var contentTranslationXPx by mutableFloatStateOf(0f)
        internal set
    var contentAlpha by mutableFloatStateOf(1f)
        internal set

    /** Increments whenever a page becomes active so child items can optionally play micro-entrance. */
    var pageVisitCounter by mutableIntStateOf(0)
        internal set

    internal var isAnimating by mutableStateOf(false)
    internal var pageWidthPx by mutableFloatStateOf(1f)
    internal var titleWidthsPx: FloatArray = FloatArray(pageCount) { 200f }
    internal var epxPx: Float = 2.5f

    private var animJob: Job? = null
    // Pre-allocated Animatables reused across all swipes/taps for zero GC churn at 185Hz
    private val panAnim = Animatable(0f)
    private val headerAnim = Animatable(0f)
    private val contentAnim = Animatable(0f)

    fun ring(i: Int): Int = ((i % pageCount) + pageCount) % pageCount

    /** Instantly selects a page without animation (used when the window is folded / unfolded). */
    fun jumpTo(index: Int) {
        val target = ring(index)
        animJob?.cancel()
        isAnimating = false
        dragDxPx = 0f
        neighborPage = -1
        headerOffsetPx = 0f
        contentTranslationXPx = 0f
        contentAlpha = 1f
        currentPage = target
        headerFirst = target
        headerSelected = target
    }

    fun widthOf(i: Int): Float = titleWidthsPx[ring(i)]

    internal fun onPanDelta(delta: Float) {
        if (isAnimating) return
        val next = (dragDxPx + delta).coerceIn(-pageWidthPx, pageWidthPx)
        applyPan(next)
    }

    internal fun applyPan(d: Float) {
        dragDxPx = d
        val w = pageWidthPx.coerceAtLeast(1f)
        neighborPage = when {
            d < 0f -> ring(currentPage + 1)
            d > 0f -> ring(currentPage - 1)
            else -> -1
        }
        val titleW = if (d < 0f) widthOf(currentPage) else widthOf(currentPage - 1)
        headerOffsetPx = (d / w) * titleW
        headerSelected = if (abs(d) > w * 0.5f) {
            ring(currentPage + if (d < 0f) 1 else -1)
        } else {
            currentPage
        }
    }

    /**
     * Releases pan with Windows Phone MandatorySingle inertia (projected = dx + vx * 0.3s,
     * cubic ease-out duration clamped between 200ms and 400ms).
     */
    internal fun onPanEnd(velocityPxPerSec: Float) {
        if (isAnimating) return
        val w = pageWidthPx.coerceAtLeast(1f)
        val projected = dragDxPx + velocityPxPerSec * 0.30f
        val dir = when {
            projected <= -w * 0.5f -> 1
            projected >= w * 0.5f -> -1
            else -> 0
        }
        val from = dragDxPx
        val to = -dir * w
        val dist = abs(to - from)
        val durationMs = if (abs(velocityPxPerSec) > 10f) {
            (3000f * dist / abs(velocityPxPerSec)).roundToInt().coerceIn(200, 400)
        } else {
            340
        }

        animJob?.cancel()
        isAnimating = true
        animJob = scope.launch {
            panAnim.snapTo(from)
            panAnim.animateTo(
                targetValue = to,
                animationSpec = tween(
                    durationMillis = durationMs,
                    easing = MetroCurves.EASE_OUT_CUBIC
                )
            ) {
                applyPan(value)
            }
            if (dir != 0) {
                val target = ring(currentPage + dir)
                currentPage = target
                headerFirst = target
                headerSelected = target
                // Do NOT increment pageVisitCounter on drag snap: the page was already panned live
                // onto screen, so replaying Turnstile Feather would cause double-animation stutter!
            }
            dragDxPx = 0f
            neighborPage = -1
            headerOffsetPx = 0f
            isAnimating = false
        }
    }

    /**
     * Authentic WP8.1 PivotAnimator Fly-out -> Fly-in when tapping a header item
     * or jumping programmatically:
     * - Outgoing page: 83ms, -7 epx, fade out 67ms
     * - Incoming page: 767ms, +20 epx -> 0, fade in 333ms with KeySpline(0.1, 0.9, 0.2, 1.0)
     * - Header strip: glides over 850ms with KeySpline(0.1, 0.9, 0.2, 1.0)
     */
    fun flyToOffset(stepsForward: Int) {
        val k = ((stepsForward % pageCount) + pageCount) % pageCount
        if (k == 0 || isAnimating) return
        val target = ring(currentPage + k)

        var distance = 0f
        for (i in 0 until k) {
            distance += widthOf(headerFirst + i)
        }

        animJob?.cancel()
        isAnimating = true
        dragDxPx = 0f
        neighborPage = -1

        val outPx = 7f * epxPx
        val inPx = 20f * epxPx

        animJob = scope.launch {
            // Header glide (850ms 1024-LUT KeySpline)
            val headerJob = launch {
                headerAnim.snapTo(0f)
                headerAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 850, easing = MetroCurves.FLY_SPLINE)
                ) {
                    headerOffsetPx = -distance * value
                }
                headerFirst = target
                headerOffsetPx = 0f
            }

            // Fly-out (83ms)
            contentAnim.snapTo(0f)
            contentAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 83, easing = LinearEasing)
            ) {
                contentTranslationXPx = -outPx * value
                contentAlpha = (1f - value * (83f / 67f)).coerceIn(0f, 1f)
            }

            // Swap selected page
            currentPage = target
            headerSelected = target
            pageVisitCounter++
            contentTranslationXPx = inPx
            contentAlpha = 0f

            // Fly-in (767ms 1024-LUT KeySpline, fade 333ms)
            contentAnim.snapTo(0f)
            contentAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 767, easing = LinearEasing)
            ) {
                val eased = MetroCurves.FLY_SPLINE.transform(value)
                contentTranslationXPx = inPx * (1f - eased)
                val fadeT = (value * (767f / 333f)).coerceIn(0f, 1f)
                contentAlpha = MetroCurves.FLY_SPLINE.transform(fadeT)
            }

            contentTranslationXPx = 0f
            contentAlpha = 1f
            headerJob.join()
            isAnimating = false
        }
    }

    fun flyToPage(targetIndex: Int) {
        val target = ring(targetIndex)
        val steps = ring(target - currentPage)
        if (steps != 0) flyToOffset(steps)
    }
}

@Composable
fun rememberMetroPivotState(
    pageCount: Int,
    initialPage: Int = 0
): MetroPivotState {
    val scope = rememberCoroutineScope()
    return remember(pageCount) { MetroPivotState(pageCount, initialPage, scope) }
}

/**
 * Full Windows Phone 8.1 Infinite Ring Pivot container:
 * - Uppercase tracked application header + optional badge
 * - Custom Canvas infinite Ring PivotHeader (exact 54.sp ExtraLight, 16.5.dp gap, 0.40/0.20 opacity)
 * - Horizontal drag with live neighbor preview + MandatorySingle inertia snap
 * - Header tap Fly-out -> Fly-in choreography.
 */
@Composable
fun MetroRingPivot(
    appTitle: String,
    tabs: List<String>,
    state: MetroPivotState,
    modifier: Modifier = Modifier,
    trailingBadge: (@Composable () -> Unit)? = null,
    pageContent: @Composable (pageIndex: Int) -> Unit
) {
    val colors = LocalMetroColors.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val textMeasurer = rememberTextMeasurer()

    val pagePadPx = with(density) { MetroSpec.PAGE_PAD.toPx() }
    val itemGapPx = with(density) { MetroSpec.PIVOT_ITEM_GAP.toPx() }
    state.epxPx = with(density) { (1f * MetroSpec.EPX_SCALE).dp.toPx() }

    val titleStyle = remember {
        TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Light,
            fontSize = 51.sp,
            letterSpacing = (-1.0).sp
        )
    }

    val measuredTitles = remember(tabs, density) {
        tabs.map { label -> textMeasurer.measure(text = label, style = titleStyle) }
    }
    state.titleWidthsPx = remember(measuredTitles, itemGapPx) {
        FloatArray(measuredTitles.size) { i -> measuredTitles[i].size.width.toFloat() + itemGapPx }
    }
    val headerHeightDp = remember(measuredTitles, density) {
        val maxH = measuredTitles.maxOfOrNull { it.size.height } ?: 132
        with(density) { maxH.toDp() } + 6.dp
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // Top WP8 Application Chrome Title + Ring Pivot Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.background)
                .statusBarsPadding()
                .padding(top = 10.dp, bottom = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MetroSpec.PAGE_PAD),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = appTitle.uppercase(),
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp
                )
                if (trailingBadge != null) {
                    trailingBadge()
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Custom Canvas Infinite Ring Pivot Header
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(headerHeightDp)
                    .clipToBounds()
                    .pointerInput(tabs, state) {
                        detectTapGestures { tapOffset ->
                            if (state.isAnimating) return@detectTapGestures
                            val localX = tapOffset.x - pagePadPx
                            var cursor = state.headerOffsetPx + state.widthOf(state.headerFirst)
                            if (localX <= cursor) return@detectTapGestures
                            for (k in 1 until tabs.size) {
                                cursor += state.widthOf(state.headerFirst + k)
                                if (localX < cursor) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    state.flyToOffset(k)
                                    break
                                }
                            }
                        }
                    }
            ) {
                val n = tabs.size
                val offset = state.headerOffsetPx
                val first = state.headerFirst
                val selected = state.headerSelected
                val move = when {
                    offset < 0f -> (-offset / state.widthOf(first)).coerceIn(0f, 1f)
                    offset > 0f -> (offset / state.widthOf(first - 1)).coerceIn(0f, 1f)
                    else -> 0f
                }

                var x = pagePadPx + offset
                for (k in 0..n) {
                    if (x > size.width + 60f) break
                    val idx = state.ring(first + k)
                    val fadeAlpha = when {
                        k == n -> if (offset < 0f) move else 0f
                        k == n - 1 && offset > 0f && n > 1 -> 1f - move
                        else -> 1f
                    }
                    if (fadeAlpha > 0.005f) {
                        val isLit = (idx == selected) && (k != n)
                        val baseColor = if (isLit) colors.textPrimary else colors.pivotUnselected
                        drawText(
                            textLayoutResult = measuredTitles[idx],
                            color = baseColor.copy(alpha = baseColor.alpha * fadeAlpha),
                            topLeft = Offset(x, 0f)
                        )
                    }
                    x += state.widthOf(idx)
                }

                // Incoming left title when dragging right
                if (offset > 0f && n > 1) {
                    val prevIdx = state.ring(first - 1)
                    val prevX = pagePadPx + offset - state.widthOf(prevIdx)
                    val baseColor = if (prevIdx == selected) colors.textPrimary else colors.pivotUnselected
                    drawText(
                        textLayoutResult = measuredTitles[prevIdx],
                        color = baseColor.copy(alpha = baseColor.alpha * move),
                        topLeft = Offset(prevX, 0f)
                    )
                }
            }
        }

        // Pivot Page Viewport with Zero-Recomposition GPU Layer Panning & Fly-out/Fly-in
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds()
                .onSizeChanged { size ->
                    if (size.width > 0) state.pageWidthPx = size.width.toFloat()
                }
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta -> state.onPanDelta(delta) },
                    onDragStopped = { velocity -> state.onPanEnd(velocity) }
                )
        ) {
            val active = state.currentPage
            val neighbor = state.neighborPage
            val hasNeighbor = neighbor >= 0 && neighbor != active

            // Render active + live neighbor inside stable key(pageIdx) slots so when a horizontal
            // swipe lands and neighbor promotes to active, Compose RETAINS the exact Composable tree
            // and LazyListState without teardown, recreation, flicker, or double animation!
            val visiblePages = if (hasNeighbor) {
                if (active < neighbor) intArrayOf(active, neighbor) else intArrayOf(neighbor, active)
            } else {
                intArrayOf(active)
            }

            for (pageIdx in visiblePages) {
                key(pageIdx) {
                    val isActivePage = pageIdx == active
                    CompositionLocalProvider(LocalMetroDragPreview provides !isActivePage) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    if (isActivePage) {
                                        translationX = state.dragDxPx + state.contentTranslationXPx
                                        alpha = state.contentAlpha
                                    } else {
                                        val dx = state.dragDxPx
                                        val w = state.pageWidthPx
                                        translationX = if (dx < 0f) dx + w else dx - w
                                        alpha = 1f
                                    }
                                }
                        ) {
                            pageContent(pageIdx)
                        }
                    }
                }
            }
        }
    }
}
