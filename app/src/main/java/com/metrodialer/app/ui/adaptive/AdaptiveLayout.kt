package com.metrodialer.app.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration

/**
 * Window shape classes for phones, cover screens, and foldables.
 *
 * - COMPACT      : normal phone / foldable cover screen (width < 600dp) -> single pane pivot
 * - SQUARE_FOLD  : regular foldable inner display (about 1:1 ~ 1.25:1)   -> two panes
 * - WIDE_FOLD    : wide foldable inner display (about 4:3 ~ 3:2)         -> two panes
 * - LANDSCAPE    : phone / tablet landscape (wider than 1.6:1)           -> two panes
 */
enum class FoldClass {
    COMPACT,
    SQUARE_FOLD,
    WIDE_FOLD,
    LANDSCAPE
}

@Immutable
data class AdaptiveSpec(
    val foldClass: FoldClass,
    /** Share of the total width given to the fixed keypad pane when two panes are shown. */
    val keypadPaneWeight: Float
) {
    val twoPane: Boolean get() = foldClass != FoldClass.COMPACT
}

/** Minimum window width (dp) to switch to the two-pane layout. */
const val TWO_PANE_MIN_WIDTH_DP = 600

/**
 * Pure function so it can be unit tested without Compose.
 * Width/height come from [android.content.res.Configuration] which excludes the soft keyboard,
 * so typing in a search box never makes the panes jump.
 */
fun adaptiveSpecFor(widthDp: Int, heightDp: Int): AdaptiveSpec {
    if (widthDp < TWO_PANE_MIN_WIDTH_DP || heightDp <= 0) {
        return AdaptiveSpec(FoldClass.COMPACT, keypadPaneWeight = 1f)
    }
    val aspect = widthDp.toFloat() / heightDp.toFloat()
    return when {
        aspect < 1.25f -> AdaptiveSpec(FoldClass.SQUARE_FOLD, keypadPaneWeight = 0.46f)
        aspect < 1.60f -> AdaptiveSpec(FoldClass.WIDE_FOLD, keypadPaneWeight = 0.40f)
        else -> AdaptiveSpec(FoldClass.LANDSCAPE, keypadPaneWeight = 0.36f)
    }
}

@Composable
fun rememberAdaptiveSpec(): AdaptiveSpec {
    val config = LocalConfiguration.current
    return remember(config.screenWidthDp, config.screenHeightDp) {
        adaptiveSpecFor(config.screenWidthDp, config.screenHeightDp)
    }
}
