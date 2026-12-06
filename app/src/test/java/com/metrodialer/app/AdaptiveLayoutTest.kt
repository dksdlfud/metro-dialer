package com.metrodialer.app

import com.metrodialer.app.ui.adaptive.FoldClass
import com.metrodialer.app.ui.adaptive.adaptiveSpecFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLayoutTest {

    @Test
    fun normalPhoneAndCoverScreenStaySinglePane() {
        // Typical 6.x inch phone and a narrow foldable cover display
        assertEquals(FoldClass.COMPACT, adaptiveSpecFor(393, 851).foldClass)
        assertEquals(FoldClass.COMPACT, adaptiveSpecFor(360, 780).foldClass)
        assertEquals(FoldClass.COMPACT, adaptiveSpecFor(599, 900).foldClass)
        assertFalse(adaptiveSpecFor(393, 851).twoPane)
    }

    @Test
    fun regularFoldableInnerDisplayIsNearSquareTwoPane() {
        // Galaxy Z Fold style inner display, about 1.1:1
        val spec = adaptiveSpecFor(884, 800)
        assertEquals(FoldClass.SQUARE_FOLD, spec.foldClass)
        assertTrue(spec.twoPane)
        assertEquals(0.46f, spec.keypadPaneWeight, 0.0001f)
    }

    @Test
    fun wideFoldableInnerDisplayIsFourByThreeTwoPane() {
        // Wide foldable inner display, about 4:3
        val spec = adaptiveSpecFor(914, 686)
        assertEquals(FoldClass.WIDE_FOLD, spec.foldClass)
        assertTrue(spec.twoPane)
        assertEquals(0.40f, spec.keypadPaneWeight, 0.0001f)
    }

    @Test
    fun landscapePhoneIsTwoPaneWithNarrowKeypad() {
        val spec = adaptiveSpecFor(851, 393)
        assertEquals(FoldClass.LANDSCAPE, spec.foldClass)
        assertTrue(spec.twoPane)
        assertEquals(0.36f, spec.keypadPaneWeight, 0.0001f)
    }

    @Test
    fun invalidHeightFallsBackToCompact() {
        assertEquals(FoldClass.COMPACT, adaptiveSpecFor(900, 0).foldClass)
    }
}
