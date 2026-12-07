package com.metrodialer.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.metrodialer.app.ui.motion.Metro3DTiltBox
import com.metrodialer.app.ui.motion.metroSwivelIn
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroAccent
import com.metrodialer.app.ui.theme.MetroSpec
import com.metrodialer.app.ui.theme.MetroThemeMode

private val SETTINGS_TABS = listOf("통화", "녹음", "차단", "테마")

/**
 * Intuitive Windows Phone 8.1 4-Tab Pivot Settings Hub:
 * - Tab 0 (통화): Essential daily toggles + default dialer / permissions (zero subtitle clutter)
 * - Tab 1 (녹음): Recording archive shortcut + auto-record + AGC + collapsible advanced options
 * - Tab 2 (차단): Focused OS-level BlockedNumberContract management
 * - Tab 3 (테마): Dark/Light + compact 4-column 20-color WP8 accent palette + app version/updater
 */
@Composable
fun MetroSettingsOverlay(
    initialTab: Int = 0,
    settings: DialerSettings,
    currentAccent: MetroAccent,
    currentThemeMode: MetroThemeMode,
    isDefaultDialer: Boolean,
    refreshInfo: DisplayRefreshInfo,
    accessibilityRecordingEnabled: Boolean,
    blockingSupported: Boolean,
    blockedNumbers: List<BlockedNumberItem>,
    appVersion: String,
    onUpdateSettings: ((DialerSettings) -> DialerSettings) -> Unit,
    onSelectAccent: (MetroAccent) -> Unit,
    onSelectThemeMode: (MetroThemeMode) -> Unit,
    onOpenRecordings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onBlockNumber: (String) -> Unit,
    onUnblockNumber: (BlockedNumberItem) -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onRequestPermissions: () -> Unit,
    onPinPhoneTile: () -> Unit = {},
    onOpenUpdateCheck: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMetroColors.current
    val pivotState = rememberMetroPivotState(
        pageCount = SETTINGS_TABS.size,
        initialPage = initialTab.coerceIn(0, SETTINGS_TABS.lastIndex)
    )

    LaunchedEffect(initialTab) {
        pivotState.jumpTo(initialTab.coerceIn(0, SETTINGS_TABS.lastIndex))
    }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .metroSwivelIn(triggerKey = "metro_settings_hub")
            .navigationBarsPadding()
    ) {
        MetroRingPivot(
            appTitle = "설정",
            tabs = SETTINGS_TABS,
            state = pivotState,
            modifier = Modifier.fillMaxSize(),
            trailingBadge = {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    MetroIcon(
                        type = MetroIconType.CLOSE,
                        tint = colors.foreground,
                        size = 19.dp
                    )
                }
            }
        ) { page ->
            when (page) {
                0 -> CallGeneralTab(
                    settings = settings,
                    isDefaultDialer = isDefaultDialer,
                    refreshInfo = refreshInfo,
                    onUpdateSettings = onUpdateSettings,
                    onRequestDefaultDialer = onRequestDefaultDialer,
                    onRequestPermissions = onRequestPermissions,
                    onPinPhoneTile = onPinPhoneTile
                )

                1 -> RecordingTab(
                    settings = settings,
                    accessibilityRecordingEnabled = accessibilityRecordingEnabled,
                    onUpdateSettings = onUpdateSettings,
                    onOpenRecordings = {
                        onDismiss()
                        onOpenRecordings()
                    },
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings
                )

                2 -> BlockListTab(
                    blockingSupported = blockingSupported,
                    blockedNumbers = blockedNumbers,
                    onBlockNumber = onBlockNumber,
                    onUnblockNumber = onUnblockNumber,
                    onRequestDefaultDialer = onRequestDefaultDialer
                )

                3 -> ThemeAndAboutTab(
                    currentAccent = currentAccent,
                    currentThemeMode = currentThemeMode,
                    appVersion = appVersion,
                    onSelectAccent = onSelectAccent,
                    onSelectThemeMode = onSelectThemeMode,
                    onOpenUpdateCheck = {
                        onDismiss()
                        onOpenUpdateCheck()
                    }
                )
            }
        }
    }
}

@Composable
private fun CallGeneralTab(
    settings: DialerSettings,
    isDefaultDialer: Boolean,
    refreshInfo: DisplayRefreshInfo,
    onUpdateSettings: ((DialerSettings) -> DialerSettings) -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onRequestPermissions: () -> Unit,
    onPinPhoneTile: () -> Unit
) {
    val colors = LocalMetroColors.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = MetroSpec.PAGE_PAD, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "t_dtmf") {
            MetroCleanToggleRow(
                title = "키패드 터치음",
                checked = settings.dtmfSoundEnabled,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(dtmfSoundEnabled = checked) } }
            )
        }
        item(key = "t_haptic") {
            MetroCleanToggleRow(
                title = "키패드 진동",
                checked = settings.hapticEnabled,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(hapticEnabled = checked) } }
            )
        }
        item(key = "t_connect_vib") {
            MetroCleanToggleRow(
                title = "통화 연결 및 종료 진동",
                checked = settings.vibrateOnConnect,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(vibrateOnConnect = checked) } }
            )
        }
        item(key = "t_swipe") {
            MetroCleanToggleRow(
                title = "위로 밀어서 수신 받기",
                checked = settings.swipeUpToAnswer,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(swipeUpToAnswer = checked) } }
            )
        }
        item(key = "t_group") {
            MetroCleanToggleRow(
                title = "최근 통화 연속 묶기",
                checked = settings.groupConsecutiveLogs,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(groupConsecutiveLogs = checked) } }
            )
        }
        item(key = "t_185hz") {
            val hzTag = if (refreshInfo.maxSupportedHzRounded >= 90) {
                "최대 ${refreshInfo.maxSupportedHzRounded}Hz"
            } else {
                "현재 ${refreshInfo.activeHzRounded}Hz"
            }
            MetroCleanToggleRow(
                title = "185Hz 고속 렌더링",
                statusHint = hzTag,
                checked = settings.highRefreshRateEnabled,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(highRefreshRateEnabled = checked) } }
            )
        }

        item(key = "div_sys") {
            HorizontalDivider(color = colors.divider, thickness = 1.dp)
        }

        item(key = "sys_actions") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetroButton(
                        label = if (isDefaultDialer) "기본 전화 앱" else "기본 전화 설정",
                        filled = !isDefaultDialer,
                        onClick = onRequestDefaultDialer,
                        modifier = Modifier.weight(1f)
                    )
                    MetroButton(
                        label = "권한 설정",
                        onClick = onRequestPermissions,
                        modifier = Modifier.weight(1f)
                    )
                }
                MetroButton(
                    label = "홈 화면에 전화 라이브 타일 고정",
                    onClick = onPinPhoneTile,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun RecordingTab(
    settings: DialerSettings,
    accessibilityRecordingEnabled: Boolean,
    onUpdateSettings: ((DialerSettings) -> DialerSettings) -> Unit,
    onOpenRecordings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit
) {
    val colors = LocalMetroColors.current
    var showAdvanced by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = MetroSpec.PAGE_PAD, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "open_archive") {
            MetroTileSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                backgroundColor = colors.accent,
                pressedColor = colors.accentDark,
                onClick = onOpenRecordings,
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = "통화 녹음 보관함 열기",
                    color = colors.onAccent,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        item(key = "auto_mode") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "자동 녹음",
                    color = colors.textPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Light
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CallAutoRecordMode.entries.forEach { mode ->
                        val selected = settings.autoRecordMode == mode
                        MetroTileSurface(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                            backgroundColor = if (selected) colors.accent else colors.surface,
                            pressedColor = colors.accentDark,
                            borderColor = if (selected) colors.foreground else colors.divider,
                            borderWidth = if (selected) 2.dp else 1.dp,
                            onClick = { onUpdateSettings { it.copy(autoRecordMode = mode) } }
                        ) {
                            Text(
                                text = if (mode == CallAutoRecordMode.MANUAL) "끔" else mode.label,
                                color = if (selected) colors.onAccent else colors.textPrimary,
                                fontSize = 14.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        item(key = "agc_toggle") {
            MetroCleanToggleRow(
                title = "상대방 음량 자동 증폭",
                checked = settings.recordAgcBoostEnabled,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(recordAgcBoostEnabled = checked) } }
            )
        }

        item(key = "div_adv") {
            HorizontalDivider(color = colors.divider, thickness = 1.dp)
        }

        item(key = "adv_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showAdvanced = !showAdvanced }
                    )
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "고급 설정",
                    color = colors.accent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (showAdvanced) "닫기" else "열기",
                    color = colors.textSecondary,
                    fontSize = 13.sp
                )
            }
        }

        item(key = "adv_body") {
            AnimatedVisibility(visible = showAdvanced) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "오디오 소스",
                            color = colors.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Light
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val row1 = listOf(
                            CallRecordAudioSource.AUTO,
                            CallRecordAudioSource.VOICE_RECOGNITION,
                            CallRecordAudioSource.VOICE_COMMUNICATION
                        )
                        val row2 = listOf(
                            CallRecordAudioSource.VOICE_CALL,
                            CallRecordAudioSource.MIC
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row1.forEach { src ->
                                val selected = settings.recordAudioSource == src
                                MetroTileSurface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp),
                                    backgroundColor = if (selected) colors.accent else colors.surface,
                                    pressedColor = colors.accentDark,
                                    borderColor = if (selected) colors.foreground else colors.divider,
                                    borderWidth = if (selected) 2.dp else 1.dp,
                                    onClick = { onUpdateSettings { it.copy(recordAudioSource = src) } }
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
                            row2.forEach { src ->
                                val selected = settings.recordAudioSource == src
                                MetroTileSurface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp),
                                    backgroundColor = if (selected) colors.accent else colors.surface,
                                    pressedColor = colors.accentDark,
                                    borderColor = if (selected) colors.foreground else colors.divider,
                                    borderWidth = if (selected) 2.dp else 1.dp,
                                    onClick = { onUpdateSettings { it.copy(recordAudioSource = src) } }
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "접근성 동시 녹음 도우미",
                                color = colors.textPrimary,
                                fontSize = 17.sp,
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
            }
        }
    }
}

@Composable
private fun BlockListTab(
    blockingSupported: Boolean,
    blockedNumbers: List<BlockedNumberItem>,
    onBlockNumber: (String) -> Unit,
    onUnblockNumber: (BlockedNumberItem) -> Unit,
    onRequestDefaultDialer: () -> Unit
) {
    val colors = LocalMetroColors.current
    var blockInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = MetroSpec.PAGE_PAD, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!blockingSupported) {
            item(key = "blk_need_default") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "기본 전화 앱으로 설정하면 OS 차원에서 스팸 번호를 차단할 수 있습니다.",
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Light,
                        lineHeight = 21.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    MetroButton(
                        label = "기본 전화 설정",
                        filled = true,
                        onClick = onRequestDefaultDialer
                    )
                }
            }
        } else {
            item(key = "blk_input") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetroTextBox(
                        value = blockInput,
                        onValueChange = { blockInput = it },
                        placeholder = "차단할 전화번호 입력",
                        leadingIcon = null,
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
                item(key = "blk_empty") {
                    Text(
                        text = "차단된 번호가 없습니다.",
                        color = colors.textMuted,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Light,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            } else {
                items(blockedNumbers, key = { "blk_${it.id}" }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.formattedNumber,
                            color = colors.textPrimary,
                            fontSize = 18.sp,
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
    }
}

@Composable
private fun ThemeAndAboutTab(
    currentAccent: MetroAccent,
    currentThemeMode: MetroThemeMode,
    appVersion: String,
    onSelectAccent: (MetroAccent) -> Unit,
    onSelectThemeMode: (MetroThemeMode) -> Unit,
    onOpenUpdateCheck: () -> Unit
) {
    val colors = LocalMetroColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetroThemeMode.entries.forEach { mode ->
                val selected = mode == currentThemeMode
                Metro3DTiltBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp),
                    backgroundColor = if (selected) colors.accent else colors.surface,
                    pressedColor = colors.accentDark,
                    borderColor = if (selected) colors.foreground else colors.divider,
                    onClick = { onSelectThemeMode(mode) }
                ) {
                    Text(
                        text = mode.displayName,
                        color = if (selected) colors.onAccent else colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            items(MetroAccent.entries, key = { it.name }) { accent ->
                val selected = accent == currentAccent
                Metro3DTiltBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    backgroundColor = accent.color,
                    pressedColor = accent.darkShade,
                    borderColor = if (selected) colors.foreground else null,
                    borderWidth = MetroSpec.BORDER_THICKNESS,
                    onClick = { onSelectAccent(accent) },
                    contentAlignment = Alignment.BottomStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                    ) {
                        if (selected) {
                            MetroIcon(
                                type = MetroIconType.CHECK,
                                tint = Color.White,
                                size = 14.dp,
                                modifier = Modifier.align(Alignment.TopEnd)
                            )
                        }
                        Text(
                            text = accent.displayName,
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.align(Alignment.BottomStart)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = colors.divider, thickness = 1.dp)
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "메트로 전화 v$appVersion",
                color = colors.textSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Light
            )
            MetroButton(
                label = "업데이트 확인",
                onClick = onOpenUpdateCheck
            )
        }
    }
}

/**
 * Pure Windows Phone 8.1 single-line rectangular ToggleSwitch row (zero subtitle clutter).
 */
@Composable
private fun MetroCleanToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    statusHint: String? = null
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
                fontSize = 19.sp,
                fontWeight = FontWeight.Light,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (statusHint != null) {
                Text(
                    text = statusHint,
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = if (checked) "켬" else "끔",
            color = if (checked) colors.accent else colors.textMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .width(52.dp)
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
