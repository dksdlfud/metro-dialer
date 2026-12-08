package com.metrodialer.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrodialer.app.data.CallLogItem
import com.metrodialer.app.data.CallLogType
import com.metrodialer.app.ui.components.MetroInfoBanner
import com.metrodialer.app.ui.components.MetroTileSurface
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.motion.Metro3DTiltBox
import com.metrodialer.app.ui.motion.MetroFeatherGate
import com.metrodialer.app.ui.motion.metroTurnstileFeather
import com.metrodialer.app.ui.motion.rememberMetroFeatherGate
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroSpec
import com.metrodialer.app.util.PhoneFormatUtil

enum class RecentsFilter(val label: String) {
    ALL("전체"),
    MISSED("부재중")
}

@Composable
fun RecentsScreen(
    callLogs: List<CallLogItem>,
    permissionGranted: Boolean,
    visitTrigger: Int,
    blockingSupported: Boolean = false,
    onRequestPermissions: () -> Unit,
    onCallNumber: (String, String?) -> Unit,
    onSendSms: (String) -> Unit,
    onEditInKeypad: (String) -> Unit,
    onAddContact: (String) -> Unit,
    onCopyNumber: (String) -> Unit = {},
    onDeleteLog: (CallLogItem) -> Unit = {},
    onBlockNumber: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    val listState = rememberLazyListState()
    val featherGate = rememberMetroFeatherGate(
        visitTrigger = visitTrigger,
        scrollLocked = listState.isScrollInProgress ||
            listState.firstVisibleItemIndex > 0 ||
            listState.firstVisibleItemScrollOffset > 0
    )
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        if (!permissionGranted) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 28.dp),
                verticalArrangement = Arrangement.Top
            ) {
                Text(
                    text = "통화 기록 권한이 필요합니다",
                    color = colors.textPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Light
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "최근 수신, 발신, 부재중 통화 기록을 표시하려면 권한을 허용하세요.",
                    color = colors.textSecondary,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(20.dp))
                com.metrodialer.app.ui.components.MetroButton(
                    label = "권한 허용",
                    onClick = onRequestPermissions
                )
            }
            return
        }

        // Metro flat filter strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            RecentsFilter.entries.forEach { option ->
                val active = option == filter
                Column(
                    modifier = Modifier
                        .clickable { filter = option }
                        .padding(vertical = 2.dp)
                ) {
                    Text(
                        text = option.label,
                        color = if (active) colors.accent else colors.textSecondary,
                        fontSize = 15.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(2.5.dp)
                            .background(if (active) colors.accent else Color.Transparent)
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
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Light
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                itemsIndexed(
                    items = filtered,
                    key = { _, it -> it.id },
                    contentType = { _, _ -> "call_log_row" }
                ) { idx, item ->
                    val isExpanded = expandedLogId == item.id
                    CallLogMetroRow(
                        item = item,
                        index = idx,
                        visitTrigger = visitTrigger,
                        featherGate = featherGate,
                        expanded = isExpanded,
                        blockingSupported = blockingSupported,
                        onToggleExpand = {
                            expandedLogId = if (isExpanded) null else item.id
                        },
                        onCall = { onCallNumber(item.phoneNumber, item.name) },
                        onSms = { onSendSms(item.phoneNumber) },
                        onEditInKeypad = { onEditInKeypad(item.phoneNumber) },
                        onAddContact = { onAddContact(item.phoneNumber) },
                        onCopyNumber = { onCopyNumber(item.phoneNumber) },
                        onDeleteLog = {
                            expandedLogId = null
                            onDeleteLog(item)
                        },
                        onBlockNumber = {
                            expandedLogId = null
                            onBlockNumber(item.phoneNumber)
                        }
                    )
                    HorizontalDivider(
                        color = colors.divider,
                        thickness = 0.7.dp,
                        modifier = Modifier.padding(horizontal = MetroSpec.PAGE_PAD)
                    )
                }
            }
        }
    }
}

@Composable
private fun CallLogMetroRow(
    item: CallLogItem,
    index: Int,
    visitTrigger: Int,
    featherGate: MetroFeatherGate,
    expanded: Boolean,
    blockingSupported: Boolean,
    onToggleExpand: () -> Unit,
    onCall: () -> Unit,
    onSms: () -> Unit,
    onEditInKeypad: () -> Unit,
    onAddContact: () -> Unit,
    onCopyNumber: () -> Unit,
    onDeleteLog: () -> Unit,
    onBlockNumber: () -> Unit
) {
    val colors = LocalMetroColors.current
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
    val typeTint = if (isMissed) colors.missedRed else colors.accent
    val metaLine = remember(item.id, item.timestampMillis, item.durationSeconds, typeLabel) {
        val durationPart = if (item.durationSeconds > 0) {
            ", ${PhoneFormatUtil.formatCallDuration(item.durationSeconds)}"
        } else {
            ""
        }
        "$typeLabel, ${PhoneFormatUtil.formatRelativeTime(item.timestampMillis)}$durationPart"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .metroTurnstileFeather(
                index = index.coerceAtMost(8),
                triggerKey = visitTrigger,
                enabled = index < 9,
                itemKey = item.id,
                gate = featherGate
            )
            .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Metro3DTiltBox(
                modifier = Modifier.weight(1f),
                backgroundColor = Color.Transparent,
                pressedColor = colors.surface.copy(alpha = 0.55f),
                immediateFeedback = false,
                contentAlignment = Alignment.CenterStart,
                onClick = onToggleExpand,
                onLongClick = onCopyNumber
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(if (isMissed) colors.missedRed.copy(alpha = 0.18f) else colors.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        MetroIcon(
                            type = typeIcon,
                            tint = typeTint,
                            size = 20.dp
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        val primaryTitle = item.name ?: item.phoneNumber
                        val countSuffix = if (item.count > 1) " (${item.count})" else ""
                        Text(
                            text = "$primaryTitle$countSuffix",
                            color = if (isMissed) colors.missedRed else colors.textPrimary,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Light,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = metaLine,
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
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            MetroTileSurface(
                modifier = Modifier.size(42.dp),
                backgroundColor = colors.surface,
                pressedColor = colors.accent,
                onClick = onCall
            ) {
                MetroIcon(
                    type = MetroIconType.PHONE,
                    tint = colors.foreground,
                    size = 19.dp
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RecentsQuickTile(
                        icon = MetroIconType.PHONE,
                        label = "통화",
                        accentBg = true,
                        onClick = onCall,
                        modifier = Modifier.weight(1f)
                    )
                    RecentsQuickTile(
                        icon = MetroIconType.MESSAGE,
                        label = "문자",
                        onClick = onSms,
                        modifier = Modifier.weight(1f)
                    )
                    RecentsQuickTile(
                        icon = MetroIconType.DIALPAD,
                        label = "편집",
                        onClick = onEditInKeypad,
                        modifier = Modifier.weight(1f)
                    )
                    RecentsQuickTile(
                        icon = MetroIconType.COPY,
                        label = "복사",
                        onClick = onCopyNumber,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (item.name == null) {
                        RecentsQuickTile(
                            icon = MetroIconType.PERSON_ADD,
                            label = "저장",
                            onClick = onAddContact,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (blockingSupported) {
                        RecentsQuickTile(
                            icon = MetroIconType.BLOCK,
                            label = "차단",
                            dangerTint = true,
                            onClick = onBlockNumber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    RecentsQuickTile(
                        icon = MetroIconType.TRASH,
                        label = if (item.count > 1) "기록 삭제 (${item.count})" else "삭제",
                        dangerTint = true,
                        onClick = onDeleteLog,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentsQuickTile(
    icon: MetroIconType,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentBg: Boolean = false,
    dangerTint: Boolean = false
) {
    val colors = LocalMetroColors.current
    val bg = when {
        accentBg -> colors.accent
        dangerTint -> colors.endCallRed.copy(alpha = 0.22f)
        else -> colors.surface
    }
    val pressed = when {
        accentBg -> colors.accentDark
        dangerTint -> colors.endCallRed
        else -> colors.accent
    }
    val contentTint = if (accentBg) colors.onAccent else colors.foreground
    val textTint = if (accentBg) colors.onAccent else colors.textPrimary
    MetroTileSurface(
        modifier = modifier.height(40.dp),
        backgroundColor = bg,
        pressedColor = pressed,
        onClick = onClick
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            MetroIcon(
                type = icon,
                tint = contentTint,
                size = 15.dp
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                color = textTint,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}
