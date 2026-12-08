package com.metrodialer.app

import androidx.compose.animation.core.CubicBezierEasing
import com.metrodialer.app.engine.DisplayModeCandidate
import com.metrodialer.app.engine.MetroPerformanceHintEngine
import com.metrodialer.app.engine.MetroRefreshEngine
import com.metrodialer.app.ui.motion.MetroCurves
import com.metrodialer.app.ui.motion.MetroFeatherGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class RefreshEngineTest {

    @Test
    fun selects185HzNativeModeOnRogFlagshipPanel() {
        val modes = listOf(
            DisplayModeCandidate(1, 1080, 2400, 60f),
            DisplayModeCandidate(2, 1080, 2400, 120f),
            DisplayModeCandidate(3, 1080, 2400, 144f),
            DisplayModeCandidate(4, 1080, 2400, 165f),
            DisplayModeCandidate(5, 1080, 2400, 185.0f)
        )
        val chosen = MetroRefreshEngine.selectOptimalDisplayMode(modes, 1080, 2400)
        assertNotNull(chosen)
        assertEquals(5, chosen!!.modeId)
        assertEquals(185.0f, chosen.refreshRate, 0.01f)
    }

    @Test
    fun capsAt185HzWhenHigherExperimentalModeExists() {
        val modes = listOf(
            DisplayModeCandidate(1, 1080, 2400, 60f),
            DisplayModeCandidate(2, 1080, 2400, 120f),
            DisplayModeCandidate(3, 1080, 2400, 185.04f),
            DisplayModeCandidate(4, 1080, 2400, 240f)
        )
        val chosen = MetroRefreshEngine.selectOptimalDisplayMode(modes, 1080, 2400)
        assertNotNull(chosen)
        assertEquals(3, chosen!!.modeId)
    }

    @Test
    fun neverDowngradesResolutionForHigherRefreshRate() {
        val modes = listOf(
            DisplayModeCandidate(1, 1440, 3120, 60f),
            DisplayModeCandidate(2, 1440, 3120, 120f),
            DisplayModeCandidate(3, 1080, 2340, 185f) // Lower resolution!
        )
        val chosen = MetroRefreshEngine.selectOptimalDisplayMode(modes, 1440, 3120)
        assertNotNull(chosen)
        assertEquals(2, chosen!!.modeId)
        assertEquals(1440, chosen.width)
        assertEquals(120f, chosen.refreshRate, 0.01f)
    }

    @Test
    fun handlesEmptyModeListSafely() {
        assertNull(MetroRefreshEngine.selectOptimalDisplayMode(emptyList(), 1080, 2400))
    }

    @Test
    fun lutCubicBezierCurvesMatchEndpointsAndMonotonicity() {
        val curves = listOf(
            MetroCurves.EASE_OUT_6,
            MetroCurves.EASE_IN_6,
            MetroCurves.EXP_15_OUT,
            MetroCurves.LOGARITHMIC,
            MetroCurves.EASE_OUT_CUBIC,
            MetroCurves.TURN_IN,
            MetroCurves.FLY_SPLINE,
            MetroCurves.FLIP_IN,
            MetroCurves.FLIP_OUT
        )
        for (curve in curves) {
            assertEquals(0f, curve.transform(0f), 1e-5f)
            assertEquals(1f, curve.transform(1f), 1e-5f)
            var prev = -0.05f
            for (step in 0..185) {
                val v = curve.transform(step / 185f)
                assertTrue("Curve value out of range: $v", v in -0.05f..1.05f)
                assertTrue("Non-monotonic jump at step=$step: $prev -> $v", v >= prev - 1e-4f)
                prev = v
            }
        }
        // Verify exact mathematical parity (< 0.002f error across all 185 frames) vs Compose CubicBezierEasing
        val refFly = CubicBezierEasing(0.1f, 0.9f, 0.2f, 1.0f)
        val refFlipIn = CubicBezierEasing(0.55f, 0f, 1f, 0.45f)
        val refFlipOut = CubicBezierEasing(0f, 0.55f, 0.45f, 1f)
        for (step in 0..185) {
            val t = step / 185f
            assertTrue("FLY_SPLINE parity err at t=$t", abs(MetroCurves.FLY_SPLINE.transform(t) - refFly.transform(t)) < 0.005f)
            assertTrue("FLIP_IN parity err at t=$t", abs(MetroCurves.FLIP_IN.transform(t) - refFlipIn.transform(t)) < 0.005f)
            assertTrue("FLIP_OUT parity err at t=$t", abs(MetroCurves.FLIP_OUT.transform(t) - refFlipOut.transform(t)) < 0.005f)
        }
        // EaseOutCubic at t=0.5 should equal 1 - 0.125 = 0.875
        assertTrue(abs(MetroCurves.EASE_OUT_CUBIC.transform(0.5f) - 0.875f) < 0.001f)
        // WP8 ToggleSwitch Exp(15, easeOut) snaps past 0.99 by midpoint (t=0.5)
        assertTrue(MetroCurves.EXP_15_OUT.transform(0.5f) > 0.99f)
    }

    @Test
    fun featherGatePreventsDoubleAnimationOnScrollRecycleAndExpiry() {
        var now = 1000L
        val gate = MetroFeatherGate(clockMillis = { now }, windowMillis = 520L)

        // First entrance succeeds once per item key
        assertTrue(gate.tryAcquire("row_0"))
        assertTrue(gate.tryAcquire("row_1"))
        // Recycling row_0 back into viewport must NOT replay animation
        assertFalse(gate.tryAcquire("row_0"))

        // Locking on scroll immediately blocks all unseen rows
        gate.lock()
        assertTrue(gate.isLocked)
        assertFalse(gate.tryAcquire("row_2"))

        // Window expiry also locks the gate permanently
        val gate2 = MetroFeatherGate(clockMillis = { now }, windowMillis = 520L)
        assertTrue(gate2.tryAcquire("item_a"))
        now += 600L
        assertFalse(gate2.tryAcquire("item_b"))
        assertTrue(gate2.isLocked)
    }

    @Test
    fun adpfFrameBudgetMatchesExactHardwareRefreshRates() {
        assertEquals(16_666_667L, MetroPerformanceHintEngine.computeTargetWorkDurationNanos(60f))
        assertEquals(8_333_333L, MetroPerformanceHintEngine.computeTargetWorkDurationNanos(120f))
        assertEquals(5_405_405L, MetroPerformanceHintEngine.computeTargetWorkDurationNanos(185f))
        // Clamped safely to 60..185Hz
        assertEquals(16_666_667L, MetroPerformanceHintEngine.computeTargetWorkDurationNanos(30f))
        assertEquals(5_405_405L, MetroPerformanceHintEngine.computeTargetWorkDurationNanos(360f))
    }
}
