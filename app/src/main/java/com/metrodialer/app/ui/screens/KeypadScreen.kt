package com.metrodialer.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.data.T9MatchResult
import com.metrodialer.app.ui.components.MetroAvatarTile
import com.metrodialer.app.ui.components.MetroTileSurface
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.motion.MetroFeatherGate
import com.metrodialer.app.ui.motion.metroTurnstileFeather
import com.metrodialer.app.ui.motion.rememberMetroFeatherGate
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.util.PhoneFormatUtil

private data class DialKeySpec(
    val digit: String,
    val koreanSub: String,
    val latinSub: String,
    val longPressValue: String? = null
)

private val DIAL_PAD_ROWS = listOf(
    listOf(
        DialKeySpec("1", "ㄱㅋ", "∞"),
        DialKeySpec("2", "ㄴ", "ABC"),
        DialKeySpec("3", "ㄷㅌ", "DEF")
    ),
    listOf(
        DialKeySpec("4", "ㄹ", "GHI"),
        DialKeySpec("5", "ㅁ", "JKL"),
        DialKeySpec("6", "ㅂㅍ", "MNO")
    ),
    listOf(
        DialKeySpec("7", "ㅅ", "PQRS"),
        DialKeySpec("8", "ㅇ", "TUV"),
        DialKeySpec("9", "ㅈㅊ", "WXYZ")
    ),
    listOf(
        DialKeySpec("*", "", ""),
        DialKeySpec("0", "ㅎ", "+", longPressValue = "+"),
        DialKeySpec("#", "", "")
    )
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KeypadScreen(
    dialedNumber: String,
    t9Matches: List<T9MatchResult>,
    lastDialedNumber: String?,
    onDigitPressed: (String) -> Unit,
    onBackspace: () -> Unit,
    onClearAll: () -> Unit,
    onCallClick: () -> Unit,
    onQuickCallContact: (ContactItem) -> Unit,
    onSelectMatch: (ContactItem) -> Unit,
    onAddContact: (String) -> Unit,
    onSpeedDialOneLongPress: () -> Unit,
    hapticEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    val haptic = LocalHapticFeedback.current
    val formatted = PhoneFormatUtil.formatKoreanPhoneNumber(dialedNumber)
    val scrollState = rememberScrollState()

    LaunchedEffect(formatted) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    // Adaptive vertical metrics: full size on phones/foldables, compressed on ultra-short
    // landscape panes so all 4 keypad rows and the call bar remain visible without clipping.
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val ultraCompactH = maxHeight < 340.dp
    val compactH = maxHeight < 460.dp
    val displayH = when {
        ultraCompactH -> 34.dp
        compactH -> 46.dp
        else -> 62.dp
    }
    val callBarH = when {
        ultraCompactH -> 36.dp
        compactH -> 44.dp
        else -> 54.dp
    }
    val rowGap = if (ultraCompactH) 3.dp else 4.dp
    val minT9Reserve = if (ultraCompactH) 0.dp else 40.dp
    val reservedH = displayH + callBarH + (rowGap * 3) + 21.dp + minT9Reserve
    val keyH = ((maxHeight - reservedH) / 4f).coerceIn(26.dp, 64.dp)
    val keyDigitSize = if (keyH < 42.dp) 21.sp else 31.sp
    val showSubLabels = keyH >= 40.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 12.dp)
    ) {
        // Top flexible T9 match suggestion area (collapsed when empty on ultra-short landscape)
        if (!ultraCompactH || dialedNumber.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    dialedNumber.isNotEmpty() && t9Matches.isNotEmpty() -> {
                        val t9ListState = rememberLazyListState()
                        val t9Gate = rememberMetroFeatherGate(
                            visitTrigger = dialedNumber.length.coerceAtMost(1),
                            scrollLocked = t9ListState.isScrollInProgress ||
                                t9ListState.firstVisibleItemIndex > 0 ||
                                t9ListState.firstVisibleItemScrollOffset > 0
                        )
                        LazyColumn(
                            state = t9ListState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            itemsIndexed(
                                items = t9Matches.take(5),
                                key = { _, it -> it.contact.id },
                                contentType = { _, _ -> "t9_match" }
                            ) { idx, match ->
                                T9MatchRow(
                                    match = match,
                                    index = idx,
                                    featherGate = t9Gate,
                                    onSelect = { onSelectMatch(match.contact) },
                                    onCall = { onQuickCallContact(match.contact) }
                                )
                            }
                        }
                    }
                    dialedNumber.isNotEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 4.dp),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            Text(
                                text = "일치하는 연락처 없음",
                                color = colors.textMuted,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                    else -> {
                        Spacer(modifier = Modifier.fillMaxSize())
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }

        // Number Display Strip (WP8 pure flat display with oversized ExtraLight digits)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(displayH)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val numberFontSize = when {
                formatted.length <= 13 -> 36.sp
                formatted.length <= 17 -> 29.sp
                else -> 23.sp
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(scrollState),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = if (formatted.isEmpty()) (lastDialedNumber?.let { "재다이얼: $it" } ?: "") else formatted,
                    color = if (formatted.isEmpty()) colors.textMuted else colors.textPrimary,
                    fontSize = if (formatted.isEmpty()) 18.sp else numberFontSize,
                    fontWeight = FontWeight.ExtraLight,
                    maxLines = 1,
                    letterSpacing = 0.5.sp
                )
            }

            if (dialedNumber.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .combinedClickable(
                            onClick = {
                                if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onBackspace()
                            },
                            onLongClick = {
                                if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onClearAll()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    MetroIcon(
                        type = MetroIconType.BACKSPACE,
                        tint = colors.foreground,
                        size = 25.dp
                    )
                }
            }
        }

        HorizontalDivider(color = colors.divider, thickness = 1.dp)
        Spacer(modifier = Modifier.height(6.dp))

        // Authentic WP8.1 Edge-to-Edge 3D Directional Tilt Keypad Grid
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(rowGap)
        ) {
            DIAL_PAD_ROWS.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(keyH),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    row.forEach { key ->
                        MetroTileSurface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            backgroundColor = colors.surface,
                            pressedColor = colors.accent,
                            onClick = {
                                if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDigitPressed(key.digit)
                            },
                            onLongClick = when {
                                key.longPressValue != null -> {
                                    {
                                        if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onDigitPressed(key.longPressValue)
                                    }
                                }
                                key.digit == "1" -> {
                                    {
                                        if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onSpeedDialOneLongPress()
                                    }
                                }
                                else -> null
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = if (showSubLabels) Arrangement.SpaceBetween else Arrangement.Center
                            ) {
                                Text(
                                    text = key.digit,
                                    color = colors.textPrimary,
                                    fontSize = keyDigitSize,
                                    fontWeight = FontWeight.Light
                                )
                                if (showSubLabels) {
                                    Column(horizontalAlignment = Alignment.End) {
                                        if (key.koreanSub.isNotEmpty()) {
                                            Text(
                                                text = key.koreanSub,
                                                color = colors.textSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                lineHeight = 13.sp
                                            )
                                        }
                                        if (key.latinSub.isNotEmpty()) {
                                            if (key.digit == "1") {
                                                MetroIcon(
                                                    type = MetroIconType.VOICEMAIL,
                                                    tint = colors.textMuted,
                                                    size = 14.dp,
                                                    strokeWidth = 1.8f
                                                )
                                            } else {
                                                Text(
                                                    text = key.latinSub,
                                                    color = colors.textMuted,
                                                    fontSize = 10.sp,
                                                    letterSpacing = 0.6.sp,
                                                    lineHeight = 12.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Classic WP8.1 Split Bottom Call / Save 3D Tilt Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(callBarH),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MetroTileSurface(
                modifier = Modifier
                    .weight(2f)
                    .fillMaxHeight(),
                backgroundColor = colors.accent,
                pressedColor = colors.accentDark,
                onClick = {
                    if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCallClick()
                }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    MetroIcon(
                        type = MetroIconType.PHONE,
                        tint = colors.onAccent,
                        size = 21.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (dialedNumber.isEmpty()) "재다이얼" else "통화",
                        color = colors.onAccent,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Normal
                    )
                }
            }

            MetroTileSurface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                backgroundColor = colors.surface,
                pressedColor = colors.accent,
                enabled = dialedNumber.isNotEmpty(),
                onClick = {
                    if (dialedNumber.isNotEmpty()) {
                        onAddContact(dialedNumber)
                    }
                }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    MetroIcon(
                        type = MetroIconType.PERSON_ADD,
                        tint = if (dialedNumber.isNotEmpty()) colors.foreground else colors.textMuted,
                        size = 19.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "저장",
                        color = if (dialedNumber.isNotEmpty()) colors.textPrimary else colors.textMuted,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Normal
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
    }
}

@Composable
private fun T9MatchRow(
    match: T9MatchResult,
    index: Int,
    featherGate: MetroFeatherGate,
    onSelect: () -> Unit,
    onCall: () -> Unit
) {
    val colors = LocalMetroColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .metroTurnstileFeather(
                index = index,
                triggerKey = match.contact.id,
                itemKey = match.contact.id,
                gate = featherGate
            )
            .clickable(onClick = onSelect)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MetroAvatarTile(
            label = match.contact.name,
            backgroundColor = colors.accent,
            textColor = colors.onAccent,
            sizeDp = 38,
            photoUri = match.contact.photoUri
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = match.contact.name,
                color = if (!match.matchedByNumber) colors.accent else colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = match.contact.phoneNumber,
                color = if (match.matchedByNumber) colors.accent else colors.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        MetroTileSurface(
            modifier = Modifier.size(38.dp),
            backgroundColor = colors.surface,
            pressedColor = colors.accent,
            onClick = onCall
        ) {
            MetroIcon(
                type = MetroIconType.PHONE,
                tint = colors.foreground,
                size = 17.dp
            )
        }
    }
}
