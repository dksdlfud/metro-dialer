package com.metrodialer.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrodialer.app.data.BlockedNumberItem
import com.metrodialer.app.data.CallAutoRecordMode
import com.metrodialer.app.data.CallRecordAudioSource
import com.metrodialer.app.data.DialerSettings
import com.metrodialer.app.engine.DisplayRefreshInfo
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.motion.metroSwivelIn
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroSpec
import com.metrodialer.app.util.PhoneFormatUtil
import java.util.Locale

/**
 * Full-Screen Windows Phone 8.1 Call & Block Settings Overlay:
 * - Authentic WP8 sharp rectangular ToggleSwitch controls
 * - Call convenience settings (DTMF tone, haptic, connect/disconnect vibration, swipe-up answer, log grouping)
 * - OS-level BlockedNumberContract management (add / list / unblock)
 * - In-app GitHub auto-updater shortcut
 */
@Composable
fun MetroSettingsOverlay(
    settings: DialerSettings,
    refreshInfo: DisplayRefreshInfo,
    accessibilityRecordingEnabled: Boolean,
    blockingSupported: Boolean,
    blockedNumbers: List<BlockedNumberItem>,
    appVersion: String,
    onUpdateSettings: ((DialerSettings) -> DialerSettings) -> Unit,
    onOpenRecordings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onBlockNumber: (String) -> Unit,
    onUnblockNumber: (BlockedNumberItem) -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onOpenUpdateCheck: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMetroColors.current
    var blockInput by remember { mutableStateOf("") }

    BackHandler(onBack = onDismiss)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .metroSwivelIn(triggerKey = "metro_settings")
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 12.dp)
    ) {
        // Header strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "설정",
                color = colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                MetroIcon(
                    type = MetroIconType.CLOSE,
                    tint = colors.foreground,
                    size = 20.dp
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = "통화 및 차단",
            color = colors.textPrimary,
            fontSize = 38.sp,
            fontWeight = FontWeight.ExtraLight
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "sec_engine") {
                Text(
                    text = "고속 렌더링 엔진",
                    color = colors.accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp
                )
            }

            item(key = "toggle_high_refresh") {
                val budgetStr = String.format(Locale.US, "%.2f", refreshInfo.frameBudgetMs)
                val hwNote = if (refreshInfo.maxSupportedHzRounded >= 90) {
                    "현재 화면 최대 ${refreshInfo.maxSupportedHzRounded}Hz 지원 (프레임 예산 ${budgetStr}ms)"
                } else {
                    "최대 185Hz 디스플레이 자동 잠금 해제 (현재 화면 ${refreshInfo.activeHzRounded}Hz)"
                }
                MetroToggleRow(
                    title = "185Hz 고주사율 고속 엔진",
                    subtitle = hwNote,
                    checked = settings.highRefreshRateEnabled,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(highRefreshRateEnabled = checked) }
                    }
                )
            }

            item(key = "div_engine") {
                HorizontalDivider(color = colors.divider, thickness = 1.dp)
            }

            // Section: Silent Call Recording (Pure WP8 flat tiles & toggles, zero decorative clutter)
            item(key = "sec_record") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "통화 녹음",
                        color = colors.accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp
                    )
                    Text(
                        text = "보관함 열기",
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clickable {
                                onDismiss()
                                onOpenRecordings()
                            }
                            .padding(vertical = 2.dp)
                    )
                }
            }

            item(key = "record_auto_mode") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "자동 통화 녹음",
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Light
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CallAutoRecordMode.entries.forEach { mode ->
                            val selected = settings.autoRecordMode == mode
                            MetroTileSurface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                backgroundColor = if (selected) colors.accent else colors.surface,
                                pressedColor = colors.accentDark,
                                borderColor = if (selected) colors.foreground else colors.divider,
                                borderWidth = if (selected) 2.dp else 1.dp,
                                onClick = {
                                    onUpdateSettings { it.copy(autoRecordMode = mode) }
                                }
                            ) {
                                Text(
                                    text = mode.label,
                                    color = if (selected) colors.onAccent else colors.textPrimary,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            item(key = "record_audio_source") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "오디오 소스",
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Light
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val firstRow = listOf(
                        CallRecordAudioSource.AUTO,
                        CallRecordAudioSource.VOICE_RECOGNITION,
                        CallRecordAudioSource.VOICE_COMMUNICATION
                    )
                    val secondRow = listOf(
                        CallRecordAudioSource.VOICE_CALL,
                        CallRecordAudioSource.MIC
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        firstRow.forEach { src ->
                            val selected = settings.recordAudioSource == src
                            MetroTileSurface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                backgroundColor = if (selected) colors.accent else colors.surface,
                                pressedColor = colors.accentDark,
                                borderColor = if (selected) colors.foreground else colors.divider,
                                borderWidth = if (selected) 2.dp else 1.dp,
                                onClick = {
                                    onUpdateSettings { it.copy(recordAudioSource = src) }
                                }
                            ) {
                                Text(
                                    text = src.label,
                                    color = if (selected) colors.onAccent else colors.textPrimary,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        secondRow.forEach { src ->
                            val selected = settings.recordAudioSource == src
                            MetroTileSurface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                backgroundColor = if (selected) colors.accent else colors.surface,
                                pressedColor = colors.accentDark,
                                borderColor = if (selected) colors.foreground else colors.divider,
                                borderWidth = if (selected) 2.dp else 1.dp,
                                onClick = {
                                    onUpdateSettings { it.copy(recordAudioSource = src) }
                                }
                            ) {
                                Text(
                                    text = src.label,
                                    color = if (selected) colors.onAccent else colors.textPrimary,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            item(key = "toggle_record_agc") {
                MetroToggleRow(
                    title = "상대방 음량 자동 증폭",
                    subtitle = "수화기 상대방 목소리를 실시간으로 보정합니다",
                    checked = settings.recordAgcBoostEnabled,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(recordAgcBoostEnabled = checked) }
                    }
                )
            }

            item(key = "record_accessibility_helper") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "접근성 동시 녹음 도우미",
                            color = colors.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Light
                        )
                        Text(
                            text = if (accessibilityRecordingEnabled) "활성화됨" else "꺼짐",
                            color = if (accessibilityRecordingEnabled) colors.accent else colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    MetroButton(
                        label = "설정 열기",
                        onClick = onOpenAccessibilitySettings
                    )
                }
            }

            item(key = "div_record") {
                HorizontalDivider(color = colors.divider, thickness = 1.dp)
            }

            // Section 1: Call & Keypad convenience toggles
            item(key = "sec_call") {
                Text(
                    text = "통화 편의",
                    color = colors.accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp
                )
            }

            item(key = "toggle_dtmf") {
                MetroToggleRow(
                    title = "키패드 터치음 (DTMF)",
                    subtitle = "다이얼 숫자 입력 시 전화 톤을 재생합니다",
                    checked = settings.dtmfSoundEnabled,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(dtmfSoundEnabled = checked) }
                    }
                )
            }

            item(key = "toggle_haptic") {
                MetroToggleRow(
                    title = "키패드 진동",
                    subtitle = "키패드 버튼을 누를 때 짧은 햅틱 피드백을 줍니다",
                    checked = settings.hapticEnabled,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(hapticEnabled = checked) }
                    }
                )
            }

            item(key = "toggle_vibrate_connect") {
                MetroToggleRow(
                    title = "통화 연결 및 종료 진동",
                    subtitle = "상대방이 전화를 받거나 끊을 때 짧게 진동합니다",
                    checked = settings.vibrateOnConnect,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(vibrateOnConnect = checked) }
                    }
                )
            }

            item(key = "toggle_swipe_up") {
                MetroToggleRow(
                    title = "위로 밀어서 수신 받기",
                    subtitle = "수신 화면을 위로 밀어 주머니 오터치를 방지합니다",
                    checked = settings.swipeUpToAnswer,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(swipeUpToAnswer = checked) }
                    }
                )
            }

            item(key = "toggle_group_logs") {
                MetroToggleRow(
                    title = "최근 통화 연속 묶기",
                    subtitle = "같은 번호의 연속 통화 기록을 한 줄로 묶어 표시합니다",
                    checked = settings.groupConsecutiveLogs,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(groupConsecutiveLogs = checked) }
                    }
                )
            }

            item(key = "div_1") {
                HorizontalDivider(color = colors.divider, thickness = 1.dp)
            }

            // Section 2: OS System Blocked Numbers
            item(key = "sec_block") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "시스템 번호 차단",
                        color = colors.accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp
                    )
                    if (blockingSupported) {
                        Text(
                            text = "${blockedNumbers.size}건 차단 중",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            if (!blockingSupported) {
                item(key = "block_unsupported") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "기본 전화 앱으로 설정하면 안드로이드 OS 차원에서 스팸 번호를 자동 차단하고 목록을 관리할 수 있습니다.",
                            color = colors.textSecondary,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        MetroButton(
                            label = "기본 전화 앱 설정",
                            filled = true,
                            onClick = onRequestDefaultDialer
                        )
                    }
                }
            } else {
                item(key = "block_input") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetroTextBox(
                            value = blockInput,
                            onValueChange = { blockInput = it },
                            placeholder = "차단할 전화번호 입력",
                            leadingIcon = MetroIconType.BLOCK,
                            onClear = { blockInput = "" },
                            modifier = Modifier.weight(1f)
                        )
                        MetroButton(
                            label = "차단",
                            filled = true,
                            enabled = blockInput.trim().isNotEmpty(),
                            onClick = {
                                val target = blockInput.trim()
                                if (target.isNotEmpty()) {
                                    onBlockNumber(target)
                                    blockInput = ""
                                }
                            }
                        )
                    }
                }

                if (blockedNumbers.isEmpty()) {
                    item(key = "block_empty") {
                        Text(
                            text = "차단된 번호가 없습니다. 최근 통화에서도 원터치로 차단할 수 있습니다.",
                            color = colors.textMuted,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    items(blockedNumbers, key = { "blk_${it.id}" }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.surface)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MetroIcon(
                                type = MetroIconType.BLOCK,
                                tint = colors.missedRed,
                                size = 18.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = item.formattedNumber,
                                color = colors.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Light,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            MetroTileSurface(
                                modifier = Modifier.height(34.dp),
                                backgroundColor = Color.Transparent,
                                pressedColor = colors.accent,
                                borderColor = colors.foreground,
                                borderWidth = 1.5.dp,
                                onClick = { onUnblockNumber(item) }
                            ) {
                                Text(
                                    text = "해제",
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "div_2") {
                HorizontalDivider(color = colors.divider, thickness = 1.dp)
            }

            // Section 3: App Version & Auto-Updater
            item(key = "sec_about") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "메트로 전화 v$appVersion",
                            color = colors.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Light
                        )
                        Text(
                            text = "MetroCore 185Hz 엔진 / 완전 무료 오픈소스",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    MetroButton(
                        label = "업데이트 확인",
                        onClick = {
                            onDismiss()
                            onOpenUpdateCheck()
                        }
                    )
                }
            }
        }
    }
}

/**
 * Official Windows Phone 8.1 rectangular ToggleSwitch row.
 */
@Composable
private fun MetroToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalMetroColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) }
            )
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Light,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = if (checked) "켬" else "끔",
                color = if (checked) colors.accent else colors.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(3.dp))
            // Authentic WP8 0dp rectangular toggle switch
            Box(
                modifier = Modifier
                    .width(54.dp)
                    .height(22.dp)
                    .border(2.dp, colors.foreground, RectangleShape)
                    .padding(3.dp)
            ) {
                if (checked) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.accent, RectangleShape)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                        .width(14.dp)
                        .height(16.dp)
                        .background(colors.foreground, RectangleShape)
                )
            }
        }
    }
}
