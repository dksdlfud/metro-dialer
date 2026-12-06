package com.metrodialer.app.ui.harmony

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrodialer.app.data.CallLogItem
import com.metrodialer.app.data.CallLogType
import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.data.SpeedDialSlot
import com.metrodialer.app.data.T9MatchResult
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.screens.RecentsFilter
import com.metrodialer.app.ui.theme.HarmonySpec
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.util.PhoneFormatUtil
import com.metrodialer.app.util.T9SearchEngine
import kotlinx.coroutines.launch

private data class HarmonyKeySpec(
    val digit: String,
    val sub: String,
    val longPressValue: String? = null
)

private val HARMONY_DIAL_ROWS = listOf(
    listOf(
        HarmonyKeySpec("1", "ㄱㅋ"),
        HarmonyKeySpec("2", "ㄴ ABC"),
        HarmonyKeySpec("3", "ㄷㅌ DEF")
    ),
    listOf(
        HarmonyKeySpec("4", "ㄹ GHI"),
        HarmonyKeySpec("5", "ㅁ JKL"),
        HarmonyKeySpec("6", "ㅂㅍ MNO")
    ),
    listOf(
        HarmonyKeySpec("7", "ㅅ PQRS"),
        HarmonyKeySpec("8", "ㅇ TUV"),
        HarmonyKeySpec("9", "ㅈㅊ WXYZ")
    ),
    listOf(
        HarmonyKeySpec("*", ""),
        HarmonyKeySpec("0", "ㅎ +", longPressValue = "+"),
        HarmonyKeySpec("#", "")
    )
)

/**
 * HarmonyOS Style Keypad Screen:
 * - Floating rounded T9 contact cards above
 * - Centered clean number display + save contact pill chip
 * - Rounded 28dp elevated keypad panel with soft capsule/circle spring keys
 * - Iconic HarmonyOS Emerald Green Capsule Call FAB + circular Backspace
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HarmonyKeypadScreen(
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
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    val haptic = LocalHapticFeedback.current
    val formatted = PhoneFormatUtil.formatKoreanPhoneNumber(dialedNumber)
    val scrollState = rememberScrollState()

    LaunchedEffect(formatted) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // Top flexible T9 match area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = HarmonySpec.PAGE_PAD)
        ) {
            when {
                dialedNumber.isNotEmpty() && t9Matches.isNotEmpty() -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        items(t9Matches.take(4), key = { it.contact.id }) { match ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(colors.surface)
                                    .clickable { onSelectMatch(match.contact) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HarmonyAvatarCircle(
                                    label = match.contact.name,
                                    seed = match.contact.id,
                                    sizeDp = 38
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = match.contact.name,
                                        color = if (!match.matchedByNumber) colors.accent else colors.textPrimary,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = match.contact.phoneNumber,
                                        color = if (match.matchedByNumber) colors.accent else colors.textSecondary,
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                HarmonySpringSurface(
                                    onClick = { onQuickCallContact(match.contact) },
                                    modifier = Modifier.size(36.dp),
                                    shape = CircleShape,
                                    backgroundColor = HarmonySpec.CALL_GREEN.copy(alpha = 0.14f),
                                    pressedColor = HarmonySpec.CALL_GREEN.copy(alpha = 0.28f)
                                ) {
                                    MetroIcon(
                                        type = MetroIconType.PHONE,
                                        tint = HarmonySpec.CALL_GREEN,
                                        size = 16.dp
                                    )
                                }
                            }
                        }
                    }
                }
                dialedNumber.isNotEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 12.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        HarmonySpringSurface(
                            onClick = { onAddContact(dialedNumber) },
                            shape = CircleShape,
                            backgroundColor = colors.surface,
                            pressedColor = colors.surfaceElevated
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MetroIcon(
                                    type = MetroIconType.PERSON_ADD,
                                    tint = colors.accent,
                                    size = 15.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "새 연락처에 추가",
                                    color = colors.accent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
                else -> {
                    Spacer(modifier = Modifier.fillMaxSize())
                }
            }
        }

        // Centered HarmonyOS Number Display
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val numberFontSize = when {
                formatted.length <= 13 -> 34.sp
                formatted.length <= 17 -> 27.sp
                else -> 21.sp
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .horizontalScroll(scrollState),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (formatted.isEmpty()) (lastDialedNumber?.let { "재다이얼 $it" } ?: "") else formatted,
                    color = if (formatted.isEmpty()) colors.textMuted else colors.textPrimary,
                    fontSize = if (formatted.isEmpty()) 15.sp else numberFontSize,
                    fontWeight = if (formatted.isEmpty()) FontWeight.Normal else FontWeight.Medium,
                    maxLines = 1,
                    letterSpacing = 0.6.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Rounded Elevated HarmonyOS Dialpad Sheet
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(colors.surface)
                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HARMONY_DIAL_ROWS.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    row.forEach { key ->
                        HarmonySpringSurface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            shape = RoundedCornerShape(30.dp),
                            backgroundColor = if (colors.isDark) colors.surfaceElevated.copy(alpha = 0.72f) else HarmonySpec.LIGHT_BG,
                            pressedColor = colors.accent.copy(alpha = 0.16f),
                            pressedScale = 0.92f,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDigitPressed(key.digit)
                            },
                            onLongClick = when {
                                key.longPressValue != null -> {
                                    {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onDigitPressed(key.longPressValue)
                                    }
                                }
                                key.digit == "1" -> {
                                    {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onSpeedDialOneLongPress()
                                    }
                                }
                                else -> null
                            }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = key.digit,
                                    color = colors.textPrimary,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Medium,
                                    lineHeight = 28.sp
                                )
                                if (key.sub.isNotEmpty()) {
                                    Text(
                                        text = key.sub,
                                        color = colors.textSecondary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Normal,
                                        lineHeight = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Iconic HarmonyOS Bottom Call Row (Save | Green Capsule Call FAB | Backspace)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    if (dialedNumber.isNotEmpty()) {
                        HarmonySpringSurface(
                            onClick = { onAddContact(dialedNumber) },
                            modifier = Modifier.size(48.dp),
                            shape = CircleShape,
                            backgroundColor = if (colors.isDark) colors.surfaceElevated else HarmonySpec.LIGHT_BG,
                            pressedColor = colors.divider
                        ) {
                            MetroIcon(
                                type = MetroIconType.PERSON_ADD,
                                tint = colors.textPrimary,
                                size = 20.dp
                            )
                        }
                    }
                }

                // Iconic HarmonyOS Emerald Green Capsule Call Button
                HarmonySpringSurface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCallClick()
                    },
                    modifier = Modifier
                        .width(136.dp)
                        .height(54.dp)
                        .shadow(
                            elevation = 6.dp,
                            shape = CircleShape,
                            ambientColor = HarmonySpec.CALL_GREEN.copy(alpha = 0.35f),
                            spotColor = HarmonySpec.CALL_GREEN.copy(alpha = 0.4f)
                        ),
                    shape = CircleShape,
                    backgroundColor = HarmonySpec.CALL_GREEN,
                    pressedColor = HarmonySpec.CALL_GREEN_PRESSED,
                    pressedScale = 0.93f
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        MetroIcon(
                            type = MetroIconType.PHONE,
                            tint = Color.White,
                            size = 22.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (dialedNumber.isEmpty()) "재다이얼" else "통화",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    if (dialedNumber.isNotEmpty()) {
                        HarmonySpringSurface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onBackspace()
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onClearAll()
                            },
                            modifier = Modifier.size(48.dp),
                            shape = CircleShape,
                            backgroundColor = if (colors.isDark) colors.surfaceElevated else HarmonySpec.LIGHT_BG,
                            pressedColor = colors.divider
                        ) {
                            MetroIcon(
                                type = MetroIconType.BACKSPACE,
                                tint = colors.textPrimary,
                                size = 20.dp
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * HarmonyOS Style Recents Screen:
 * - Segmented capsule filter pill (전체 | 부재중)
 * - Grouped 22dp HarmonyOS card rows with circular avatars & expandable capsule actions
 */
@Composable
fun HarmonyRecentsScreen(
    callLogs: List<CallLogItem>,
    permissionGranted: Boolean,
    onRequestPermissions: () -> Unit,
    onCallNumber: (String, String?) -> Unit,
    onSendSms: (String) -> Unit,
    onEditInKeypad: (String) -> Unit,
    onAddContact: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    var filter by remember { mutableStateOf(RecentsFilter.ALL) }
    var expandedLogId by remember { mutableStateOf<String?>(null) }

    val filtered = remember(callLogs, filter) {
        when (filter) {
            RecentsFilter.ALL -> callLogs
            RecentsFilter.MISSED -> callLogs.filter {
                it.type == CallLogType.MISSED || it.type == CallLogType.REJECTED
            }
        }
    }

    if (!permissionGranted) {
        HarmonyPermissionCard(
            title = "통화 기록 권한이 필요합니다",
            description = "최근 수신, 발신, 부재중 통화 기록을 표시하려면 권한을 허용하세요.",
            onRequestPermissions = onRequestPermissions,
            modifier = modifier
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = HarmonySpec.PAGE_PAD)
    ) {
        // HarmonyOS Segmented Capsule Filter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .clip(CircleShape)
                .background(if (colors.isDark) colors.surface else colors.surfaceElevated)
                .padding(4.dp)
        ) {
            RecentsFilter.entries.forEach { option ->
                val active = option == filter
                val pillBg by animateColorAsState(
                    targetValue = if (active) {
                        if (colors.isDark) colors.surfaceElevated else Color.White
                    } else {
                        Color.Transparent
                    },
                    animationSpec = tween(160),
                    label = "recentsFilterBg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .clickable { filter = option },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option.label,
                        color = if (active) colors.textPrimary else colors.textSecondary,
                        fontSize = 13.5.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (filter == RecentsFilter.MISSED) "부재중 전화가 없습니다." else "최근 통화 기록이 없습니다.",
                    color = colors.textMuted,
                    fontSize = 15.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { item ->
                    val expanded = expandedLogId == item.id
                    val isMissed = item.type == CallLogType.MISSED || item.type == CallLogType.REJECTED
                    val typeIcon = when (item.type) {
                        CallLogType.INCOMING -> MetroIconType.CALL_RECEIVED
                        CallLogType.OUTGOING -> MetroIconType.CALL_MADE
                        CallLogType.MISSED, CallLogType.REJECTED -> MetroIconType.CALL_MISSED
                    }
                    val typeLabel = when (item.type) {
                        CallLogType.INCOMING -> "수신"
                        CallLogType.OUTGOING -> "발신"
                        CallLogType.MISSED -> "부재중"
                        CallLogType.REJECTED -> "거절"
                    }
                    val badgeBg = if (isMissed) {
                        HarmonySpec.END_CALL_RED.copy(alpha = 0.14f)
                    } else {
                        colors.accent.copy(alpha = 0.14f)
                    }
                    val badgeTint = if (isMissed) HarmonySpec.END_CALL_RED else colors.accent

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(HarmonySpec.CARD_RADIUS))
                            .background(colors.surface)
                            .clickable { expandedLogId = if (expanded) null else item.id }
                            .padding(horizontal = 14.dp, vertical = 13.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(badgeBg),
                                contentAlignment = Alignment.Center
                            ) {
                                MetroIcon(
                                    type = typeIcon,
                                    tint = badgeTint,
                                    size = 19.dp
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                val title = item.name ?: item.phoneNumber
                                val countSuffix = if (item.count > 1) " (${item.count})" else ""
                                Text(
                                    text = "$title$countSuffix",
                                    color = if (isMissed) HarmonySpec.END_CALL_RED else colors.textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                val durationPart = if (item.durationSeconds > 0) {
                                    ", ${PhoneFormatUtil.formatCallDuration(item.durationSeconds)}"
                                } else {
                                    ""
                                }
                                Text(
                                    text = "$typeLabel, ${PhoneFormatUtil.formatRelativeTime(item.timestampMillis)}$durationPart",
                                    color = colors.textSecondary,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (item.name != null) {
                                    Text(
                                        text = item.phoneNumber,
                                        color = colors.textMuted,
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            HarmonySpringSurface(
                                onClick = { onCallNumber(item.phoneNumber, item.name) },
                                modifier = Modifier.size(38.dp),
                                shape = CircleShape,
                                backgroundColor = HarmonySpec.CALL_GREEN.copy(alpha = 0.14f),
                                pressedColor = HarmonySpec.CALL_GREEN.copy(alpha = 0.28f)
                            ) {
                                MetroIcon(
                                    type = MetroIconType.PHONE,
                                    tint = HarmonySpec.CALL_GREEN,
                                    size = 17.dp
                                )
                            }
                        }

                        AnimatedVisibility(visible = expanded) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HarmonyActionChip(
                                    icon = MetroIconType.PHONE,
                                    label = "통화",
                                    highlighted = true,
                                    onClick = { onCallNumber(item.phoneNumber, item.name) },
                                    modifier = Modifier.weight(1f)
                                )
                                HarmonyActionChip(
                                    icon = MetroIconType.MESSAGE,
                                    label = "문자",
                                    onClick = { onSendSms(item.phoneNumber) },
                                    modifier = Modifier.weight(1f)
                                )
                                HarmonyActionChip(
                                    icon = MetroIconType.DIALPAD,
                                    label = "편집",
                                    onClick = { onEditInKeypad(item.phoneNumber) },
                                    modifier = Modifier.weight(1f)
                                )
                                if (item.name == null) {
                                    HarmonyActionChip(
                                        icon = MetroIconType.PERSON_ADD,
                                        label = "저장",
                                        onClick = { onAddContact(item.phoneNumber) },
                                        modifier = Modifier.weight(1f)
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

/**
 * HarmonyOS Style Contacts Screen:
 * - Always-visible capsule search bar
 * - Grouped 22dp HarmonyOS white/dark cards per letter section
 * - Right-edge floating quick-index capsule rail
 */
@Composable
fun HarmonyContactsScreen(
    contacts: List<ContactItem>,
    permissionGranted: Boolean,
    onRequestPermissions: () -> Unit,
    onCallContact: (ContactItem) -> Unit,
    onSendSms: (String) -> Unit,
    onEditInKeypad: (String) -> Unit,
    onPinToSpeedDial: (ContactItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var expandedContactId by remember { mutableStateOf<String?>(null) }

    if (!permissionGranted) {
        HarmonyPermissionCard(
            title = "연락처 권한이 필요합니다",
            description = "저장된 연락처와 초성 T9 검색, 단축번호를 사용하려면 권한을 허용하세요.",
            onRequestPermissions = onRequestPermissions,
            modifier = modifier
        )
        return
    }

    val filtered = remember(contacts, searchQuery) {
        T9SearchEngine.filterContacts(contacts, searchQuery)
    }

    val sections = remember(filtered) {
        val grouped = filtered.groupBy { T9SearchEngine.jumpListKey(it.name) }
        T9SearchEngine.JUMP_LIST_KEYS.mapNotNull { key ->
            val group = grouped[key]
            if (group.isNullOrEmpty()) null else key to group
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = HarmonySpec.PAGE_PAD)
        ) {
            HarmonySearchPill(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "이름, 초성(ㄱㅁㅅ), 번호 검색",
                onClear = { searchQuery = "" },
                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
            )

            if (sections.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "검색된 연락처가 없습니다.",
                        color = colors.textMuted,
                        fontSize = 15.sp
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(end = if (sections.size > 3) 22.dp else 0.dp),
                    contentPadding = PaddingValues(bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(sections, key = { _, pair -> pair.first }) { _, (letter, group) ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = letter,
                                color = colors.textSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(start = 10.dp, bottom = 6.dp)
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(HarmonySpec.CARD_RADIUS))
                                    .background(colors.surface)
                            ) {
                                group.forEachIndexed { idx, contact ->
                                    val expanded = expandedContactId == contact.id
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                expandedContactId = if (expanded) null else contact.id
                                            }
                                            .padding(horizontal = 14.dp, vertical = 11.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            HarmonyAvatarCircle(
                                                label = contact.name,
                                                seed = contact.id,
                                                sizeDp = 42
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = contact.name,
                                                        color = colors.textPrimary,
                                                        fontSize = 16.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (contact.isFavorite) {
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        MetroIcon(
                                                            type = MetroIconType.STAR,
                                                            tint = colors.accent,
                                                            size = 13.dp
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = contact.phoneNumber,
                                                    color = colors.textSecondary,
                                                    fontSize = 12.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            HarmonySpringSurface(
                                                onClick = { onCallContact(contact) },
                                                modifier = Modifier.size(36.dp),
                                                shape = CircleShape,
                                                backgroundColor = HarmonySpec.CALL_GREEN.copy(alpha = 0.14f),
                                                pressedColor = HarmonySpec.CALL_GREEN.copy(alpha = 0.28f)
                                            ) {
                                                MetroIcon(
                                                    type = MetroIconType.PHONE,
                                                    tint = HarmonySpec.CALL_GREEN,
                                                    size = 16.dp
                                                )
                                            }
                                        }

                                        AnimatedVisibility(visible = expanded) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 10.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                HarmonyActionChip(
                                                    icon = MetroIconType.PHONE,
                                                    label = "통화",
                                                    highlighted = true,
                                                    onClick = { onCallContact(contact) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                HarmonyActionChip(
                                                    icon = MetroIconType.MESSAGE,
                                                    label = "문자",
                                                    onClick = { onSendSms(contact.phoneNumber) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                HarmonyActionChip(
                                                    icon = MetroIconType.STAR,
                                                    label = "단축등록",
                                                    onClick = { onPinToSpeedDial(contact) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                HarmonyActionChip(
                                                    icon = MetroIconType.DIALPAD,
                                                    label = "키패드",
                                                    onClick = { onEditInKeypad(contact.phoneNumber) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }

                                    if (idx < group.lastIndex) {
                                        HorizontalDivider(
                                            color = colors.divider,
                                            thickness = 0.7.dp,
                                            modifier = Modifier.padding(start = 68.dp, end = 14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating right-edge HarmonyOS alphabet/choseong index rail
        if (sections.size > 3) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 5.dp, top = 46.dp)
                    .clip(CircleShape)
                    .background(colors.surface.copy(alpha = 0.86f))
                    .padding(horizontal = 3.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                sections.forEachIndexed { idx, (letter, _) ->
                    Text(
                        text = letter,
                        color = colors.accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable {
                                scope.launch { listState.animateScrollToItem(idx) }
                            }
                            .padding(horizontal = 4.dp, vertical = 1.5.dp)
                    )
                }
            }
        }
    }
}

/**
 * HarmonyOS Style Speed Dial Service Widget Cards:
 * - Slot #1: Wide Hero Service Widget Card
 * - Slots #2..#7: 2-Column 24dp Rounded Service Cards with missed call pill badges
 * - Tap to call, long-press to assign/clear
 */
@Composable
fun HarmonySpeedDialScreen(
    slots: List<SpeedDialSlot>,
    contacts: List<ContactItem>,
    callLogs: List<CallLogItem>,
    onCallContact: (ContactItem) -> Unit,
    onAssignSlot: (Int, ContactItem?) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    var pickingSlot by remember { mutableStateOf<Int?>(null) }

    BackHandler(enabled = pickingSlot != null) {
        pickingSlot = null
    }

    val slotMeta = remember(slots, callLogs) {
        slots.associate { slot ->
            val contact = slot.contact
            if (contact == null) {
                slot.slotNumber to (0 to "")
            } else {
                val matchingLogs = callLogs.filter { log ->
                    val logDigits = PhoneFormatUtil.digitsOnly(log.phoneNumber)
                    logDigits == contact.normalizedNumber ||
                        (log.name != null && log.name == contact.name)
                }
                val missed = matchingLogs
                    .filter { it.type == CallLogType.MISSED }
                    .sumOf { it.count.coerceAtLeast(1) }
                val latest = matchingLogs.firstOrNull()
                val subtitle = if (latest != null) {
                    PhoneFormatUtil.formatRelativeTime(latest.timestampMillis)
                } else {
                    contact.phoneNumber
                }
                slot.slotNumber to (missed to subtitle)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(horizontal = HarmonySpec.PAGE_PAD, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(
                items = slots,
                key = { _, it -> it.slotNumber },
                span = { idx, _ -> GridItemSpan(if (idx == 0) 2 else 1) }
            ) { idx, slot ->
                val isWide = idx == 0
                val contact = slot.contact
                val (missedCount, metaSubtitle) = slotMeta[slot.slotNumber] ?: (0 to "")

                if (contact != null) {
                    HarmonySpringSurface(
                        onClick = { onCallContact(contact) },
                        onLongClick = { pickingSlot = slot.slotNumber },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isWide) Modifier.height(116.dp) else Modifier.aspectRatio(1.06f)
                            ),
                        shape = RoundedCornerShape(24.dp),
                        backgroundColor = colors.surface,
                        pressedColor = colors.surfaceElevated,
                        contentAlignment = Alignment.TopStart
                    ) {
                        if (isWide) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HarmonyAvatarCircle(
                                    label = contact.name,
                                    seed = contact.id,
                                    sizeDp = 56
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(colors.accent.copy(alpha = 0.14f))
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "단축 ${slot.slotNumber}",
                                                color = colors.accent,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        if (missedCount > 0) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(HarmonySpec.END_CALL_RED)
                                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "부재중 $missedCount",
                                                    color = Color.White,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(5.dp))
                                    Text(
                                        text = contact.name,
                                        color = colors.textPrimary,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = contact.phoneNumber,
                                        color = colors.textSecondary,
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(HarmonySpec.CALL_GREEN),
                                    contentAlignment = Alignment.Center
                                ) {
                                    MetroIcon(
                                        type = MetroIconType.PHONE,
                                        tint = Color.White,
                                        size = 20.dp
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    HarmonyAvatarCircle(
                                        label = contact.name,
                                        seed = contact.id,
                                        sizeDp = 44
                                    )
                                    if (missedCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(HarmonySpec.END_CALL_RED)
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = missedCount.coerceAtMost(99).toString(),
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(colors.surfaceElevated)
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = slot.slotNumber.toString(),
                                                color = colors.textSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }

                                Column {
                                    Text(
                                        text = contact.name,
                                        color = colors.textPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = metaSubtitle,
                                        color = colors.textSecondary,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                } else {
                    HarmonySpringSurface(
                        onClick = { pickingSlot = slot.slotNumber },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isWide) Modifier.height(92.dp) else Modifier.aspectRatio(1.06f)
                            ),
                        shape = RoundedCornerShape(24.dp),
                        backgroundColor = colors.surface.copy(alpha = 0.65f),
                        pressedColor = colors.surfaceElevated,
                        borderColor = colors.divider
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(colors.surfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                MetroIcon(
                                    type = MetroIconType.ADD,
                                    tint = colors.textSecondary,
                                    size = 18.dp
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "단축 ${slot.slotNumber} 지정",
                                color = colors.textSecondary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // HarmonyOS Speed Dial Contact Picker Overlay
        AnimatedVisibility(
            visible = pickingSlot != null,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(140))
        ) {
            val activeSlot = pickingSlot ?: return@AnimatedVisibility
            val currentAssigned = slots.firstOrNull { it.slotNumber == activeSlot }?.contact

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background)
                    .padding(horizontal = HarmonySpec.PAGE_PAD, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "단축번호 $activeSlot 번 지정",
                        color = colors.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    HarmonySpringSurface(
                        onClick = { pickingSlot = null },
                        modifier = Modifier.size(34.dp),
                        shape = CircleShape,
                        backgroundColor = colors.surface,
                        pressedColor = colors.surfaceElevated
                    ) {
                        MetroIcon(
                            type = MetroIconType.CLOSE,
                            tint = colors.textPrimary,
                            size = 16.dp
                        )
                    }
                }

                if (currentAssigned != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HarmonySpringSurface(
                        onClick = {
                            onAssignSlot(activeSlot, null)
                            pickingSlot = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = CircleShape,
                        backgroundColor = HarmonySpec.END_CALL_RED.copy(alpha = 0.14f),
                        pressedColor = HarmonySpec.END_CALL_RED.copy(alpha = 0.25f)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MetroIcon(
                                type = MetroIconType.TRASH,
                                tint = HarmonySpec.END_CALL_RED,
                                size = 16.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "현재 지정 해제 (${currentAssigned.name})",
                                color = HarmonySpec.END_CALL_RED,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(HarmonySpec.CARD_RADIUS))
                        .background(colors.surface)
                ) {
                    itemsIndexed(contacts, key = { _, it -> it.id }) { idx, contact ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAssignSlot(activeSlot, contact)
                                    pickingSlot = null
                                }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HarmonyAvatarCircle(
                                label = contact.name,
                                seed = contact.id,
                                sizeDp = 40
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = contact.name,
                                    color = colors.textPrimary,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = contact.phoneNumber,
                                    color = colors.textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        if (idx < contacts.lastIndex) {
                            HorizontalDivider(
                                color = colors.divider,
                                thickness = 0.7.dp,
                                modifier = Modifier.padding(start = 66.dp, end = 14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HarmonyActionChip(
    icon: MetroIconType,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    val colors = LocalMetroColors.current
    HarmonySpringSurface(
        onClick = onClick,
        modifier = modifier.height(36.dp),
        shape = CircleShape,
        backgroundColor = if (highlighted) colors.accent else colors.surfaceElevated,
        pressedColor = if (highlighted) colors.accentDark else colors.divider
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            MetroIcon(
                type = icon,
                tint = if (highlighted) colors.onAccent else colors.textPrimary,
                size = 14.dp
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                color = if (highlighted) colors.onAccent else colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HarmonyPermissionCard(
    title: String,
    description: String,
    onRequestPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(HarmonySpec.PAGE_PAD),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(HarmonySpec.CARD_RADIUS))
                .background(colors.surface)
                .padding(20.dp)
        ) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = description,
                color = colors.textSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            Spacer(modifier = Modifier.height(18.dp))
            HarmonyPillButton(
                label = "권한 허용",
                onClick = onRequestPermissions
            )
        }
    }
}
