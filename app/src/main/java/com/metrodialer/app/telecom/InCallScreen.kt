package com.metrodialer.app.telecom

import android.telecom.PhoneAccountHandle
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrodialer.app.engine.rememberContactPhoto
import com.metrodialer.app.ui.adaptive.rememberAdaptiveSpec
import com.metrodialer.app.ui.components.MetroTileSurface
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.motion.MetroCurves
import com.metrodialer.app.ui.motion.MetroProgressDots
import com.metrodialer.app.ui.motion.metroSwivelIn
import com.metrodialer.app.ui.motion.metroTurnstileFeather
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroSpec
import com.metrodialer.app.util.PhoneFormatUtil
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val QUICK_REPLY_PRESETS = listOf(
    "지금 통화가 어렵습니다. 잠시 후 연락드리겠습니다.",
    "회의 중입니다. 끝나고 바로 전화드리겠습니다.",
    "운전 중입니다. 도착 후 연락드리겠습니다.",
    "문자로 먼저 남겨주세요."
)

/**
 * Authentic Windows Phone 8 / 8.1 Classic In-Call Screen:
 * - Iconic WP8 5-Dot Indeterminate ProgressBar while dialing/ringing
 * - 3D Turnstile + Staggered Feather entrance on caller header & 2x3 control tile grid
 * - 3D Directional Perspective Tilt on every control button & full-width End Call bar
 * - 3D Swivel transition for the live ARS DTMF Keypad
 * - Custom WP8 geometric BUTT/MITER icons & full Dark/Light theme support
 * - Foldable inner displays: caller identity on the left, controls on the right (two panes).
 */
@Composable
fun InCallScreen(
    callState: ActiveCallUiState,
    initialShowKeypad: Boolean = false,
    swipeUpToAnswer: Boolean = true,
    onSelectSimAccount: (PhoneAccountHandle) -> Unit = {},
    onAnswer: () -> Unit,
    onEndCall: () -> Unit,
    onRejectWithMessage: (String) -> Unit = {},
    onToggleSpeaker: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleHold: () -> Unit,
    onToggleBluetooth: () -> Unit,
    onToggleRecord: () -> Unit = {},
    onSendDtmf: (Char) -> Unit,
    onOpenDialer: () -> Unit
) {
    val colors = LocalMetroColors.current
    val spec = rememberAdaptiveSpec()
    val compact = LocalConfiguration.current.screenHeightDp < 480
    var showKeypad by remember { mutableStateOf(initialShowKeypad) }
    var elapsedSeconds by remember(callState.connectedAtMillis) { mutableLongStateOf(0L) }
    var recordSeconds by remember(callState.recordingStartedAtMillis) { mutableLongStateOf(0L) }

    LaunchedEffect(initialShowKeypad) {
        if (initialShowKeypad) showKeypad = true
    }

    LaunchedEffect(callState.status, callState.connectedAtMillis) {
        val start = callState.connectedAtMillis
        if (start != null && (callState.status == CallStatus.ACTIVE || callState.status == CallStatus.HOLDING)) {
            while (true) {
                elapsedSeconds = ((System.currentTimeMillis() - start) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        }
    }

    LaunchedEffect(callState.isRecording, callState.recordingStartedAtMillis) {
        val start = callState.recordingStartedAtMillis
        if (callState.isRecording && start != null) {
            while (true) {
                recordSeconds = ((System.currentTimeMillis() - start) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        } else {
            recordSeconds = 0L
        }
    }

    val statusText = when (callState.status) {
        CallStatus.RINGING -> "수신 전화"
        CallStatus.DIALING -> "연결 중..."
        CallStatus.ACTIVE -> PhoneFormatUtil.formatCallTimer(elapsedSeconds)
        CallStatus.HOLDING -> "대기 중  ${PhoneFormatUtil.formatCallTimer(elapsedSeconds)}"
        CallStatus.DISCONNECTING -> "통화 종료 중"
        CallStatus.DISCONNECTED -> "통화 종료"
    }

    val topHeaderLabel = when {
        callState.status == CallStatus.RINGING -> "수신 전화"
        else -> "전화"
    }

    val showProgressDots = callState.status == CallStatus.DIALING || callState.status == CallStatus.RINGING

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Sharp top Accent bar + WP8 5-Dot Indeterminate ProgressBar while connecting/ringing!
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(if (callState.status == CallStatus.DISCONNECTED) colors.endCallRed else colors.accent)
        )
        if (showProgressDots) {
            MetroProgressDots(
                dotColor = colors.accent,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (spec.twoPane) {
            // Foldable inner display: caller identity | call controls
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Center
                ) {
                    CallerBlock(
                        callState = callState,
                        statusText = statusText,
                        topHeaderLabel = topHeaderLabel,
                        showProgressDots = showProgressDots,
                        nameSize = if (compact) 30.sp else 40.sp,
                        onOpenDialer = onOpenDialer
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(colors.divider)
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Center
                ) {
                    CallActions(
                        callState = callState,
                        recordSeconds = recordSeconds,
                        showKeypad = showKeypad,
                        swipeUpToAnswer = swipeUpToAnswer,
                        onSetKeypad = { showKeypad = it },
                        onSelectSimAccount = onSelectSimAccount,
                        compact = compact,
                        onAnswer = onAnswer,
                        onEndCall = onEndCall,
                        onRejectWithMessage = onRejectWithMessage,
                        onToggleSpeaker = onToggleSpeaker,
                        onToggleMute = onToggleMute,
                        onToggleHold = onToggleHold,
                        onToggleBluetooth = onToggleBluetooth,
                        onToggleRecord = onToggleRecord,
                        onSendDtmf = onSendDtmf
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 14.dp)
            ) {
                CallerBlock(
                    callState = callState,
                    statusText = statusText,
                    topHeaderLabel = topHeaderLabel,
                    showProgressDots = showProgressDots,
                    nameSize = 34.sp,
                    onOpenDialer = onOpenDialer
                )

                Spacer(modifier = Modifier.weight(1f))

                CallActions(
                    callState = callState,
                    recordSeconds = recordSeconds,
                    showKeypad = showKeypad,
                    swipeUpToAnswer = swipeUpToAnswer,
                    onSetKeypad = { showKeypad = it },
                    onSelectSimAccount = onSelectSimAccount,
                    compact = compact,
                    onAnswer = onAnswer,
                    onEndCall = onEndCall,
                    onRejectWithMessage = onRejectWithMessage,
                    onToggleSpeaker = onToggleSpeaker,
                    onToggleMute = onToggleMute,
                    onToggleHold = onToggleHold,
                    onToggleBluetooth = onToggleBluetooth,
                    onToggleRecord = onToggleRecord,
                    onSendDtmf = onSendDtmf
                )

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

/** Header label + WP8 caller identity tile + large status/timer line. */
@Composable
private fun CallerBlock(
    callState: ActiveCallUiState,
    statusText: String,
    topHeaderLabel: String,
    showProgressDots: Boolean,
    nameSize: TextUnit,
    onOpenDialer: () -> Unit
) {
    val colors = LocalMetroColors.current

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .metroTurnstileFeather(index = 0, triggerKey = "incall_open"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = topHeaderLabel,
                color = colors.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
            if (callState.status != CallStatus.RINGING) {
                Text(
                    text = "다이얼러",
                    color = colors.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable(onClick = onOpenDialer)
                        .padding(vertical = 2.dp, horizontal = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Caller Identity Block (WP8 huge ExtraLight typography + Turnstile entrance)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .metroTurnstileFeather(index = 1, triggerKey = "incall_open"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val pulseTransition = rememberInfiniteTransition(label = "ringPulse")
            val pulseAlpha by pulseTransition.animateFloat(
                initialValue = 1f,
                targetValue = if (showProgressDots) 0.55f else 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(800),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "ringPulseAlpha"
            )

            val callerPhoto = rememberContactPhoto(callState.callerPhotoUri)

            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(colors.accent.copy(alpha = pulseAlpha)),
                contentAlignment = Alignment.Center
            ) {
                if (callerPhoto != null) {
                    Image(
                        bitmap = callerPhoto,
                        contentDescription = callState.callerName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val avatarChar = callState.callerName?.firstOrNull()?.uppercaseChar()?.toString()
                    if (avatarChar != null) {
                        Text(
                            text = avatarChar,
                            color = colors.onAccent,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Light
                        )
                    } else {
                        MetroIcon(
                            type = MetroIconType.PERSON,
                            tint = colors.onAccent,
                            size = 34.dp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = callState.callerName ?: callState.phoneNumber.ifEmpty { "알 수 없음" },
                    color = colors.textPrimary,
                    fontSize = nameSize,
                    fontWeight = FontWeight.ExtraLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (callState.callerName != null && callState.phoneNumber.isNotEmpty()) {
                    Text(
                        text = callState.phoneNumber,
                        color = colors.textSecondary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Light
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = statusText,
            color = if (callState.status == CallStatus.HOLDING) colors.accent else colors.textPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = 1.sp,
            modifier = Modifier.metroTurnstileFeather(index = 2, triggerKey = "incall_open")
        )
    }
}

/** Ringing answer/ignore tiles, or the 2x3 control grid / ARS keypad + full-width end bar. */
@Composable
private fun CallActions(
    callState: ActiveCallUiState,
    recordSeconds: Long,
    showKeypad: Boolean,
    swipeUpToAnswer: Boolean,
    onSetKeypad: (Boolean) -> Unit,
    onSelectSimAccount: (PhoneAccountHandle) -> Unit,
    compact: Boolean,
    onAnswer: () -> Unit,
    onEndCall: () -> Unit,
    onRejectWithMessage: (String) -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleHold: () -> Unit,
    onToggleBluetooth: () -> Unit,
    onToggleRecord: () -> Unit,
    onSendDtmf: (Char) -> Unit
) {
    val colors = LocalMetroColors.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val tileHeight = if (compact) 64.dp else 92.dp
    val keyHeight = if (compact) 38.dp else 54.dp
    val endBarHeight = if (compact) 48.dp else 60.dp
    val ringHeight = if (compact) 56.dp else 68.dp

    var ringUnlocked by remember(callState.status, swipeUpToAnswer) {
        mutableStateOf(!swipeUpToAnswer)
    }
    var showQuickReply by remember(callState.status) { mutableStateOf(false) }
    val dragY = remember(callState.status) { Animatable(0f) }
    val unlockThresholdPx = with(density) { 58.dp.toPx() }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (callState.pendingSimOptions.isNotEmpty()) {
            // Dual-SIM account picker when Android Telecom waits in STATE_SELECT_PHONE_ACCOUNT
            Text(
                text = "발신할 SIM 선택",
                color = colors.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                callState.pendingSimOptions.forEach { option ->
                    MetroTileSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        backgroundColor = colors.accent,
                        pressedColor = colors.accentDark,
                        onClick = { onSelectSimAccount(option.handle) }
                    ) {
                        Text(
                            text = option.label,
                            color = colors.onAccent,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Normal
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                MetroTileSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(endBarHeight),
                    backgroundColor = colors.endCallRed,
                    pressedColor = Color(0xFF9E0D00),
                    onClick = onEndCall
                ) {
                    Text(
                        text = "취소",
                        color = Color.White,
                        fontSize = 18.sp
                    )
                }
            }
        } else if (callState.status == CallStatus.RINGING) {
            if (!ringUnlocked) {
                // Authentic Windows Phone 8.1 Slide-Up-To-Unlock Incoming Call Curtain
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { translationY = dragY.value }
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { _, dragAmount ->
                                    val next = (dragY.value + dragAmount).coerceIn(-unlockThresholdPx * 1.8f, 0f)
                                    scope.launch { dragY.snapTo(next) }
                                },
                                onDragEnd = {
                                    if (dragY.value <= -unlockThresholdPx) {
                                        ringUnlocked = true
                                    } else {
                                        scope.launch {
                                            dragY.animateTo(
                                                0f,
                                                tween(220, easing = MetroCurves.EASE_OUT_6)
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch { dragY.animateTo(0f, tween(180)) }
                                }
                            )
                        }
                        .background(colors.surface)
                        .border(MetroSpec.BORDER_THICKNESS, colors.accent, RectangleShape)
                        .clickable { ringUnlocked = true }
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "▲",
                        color = colors.accent,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Light
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "위로 밀어서 응답 또는 무시",
                        color = colors.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Light
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "주머니 오터치 방지 잠금",
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                }
            } else if (showQuickReply) {
                // WP8.1 Quick Reject with SMS Preset List
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .metroSwivelIn(triggerKey = "quick_reply_sheet"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "문자로 응답 (거절 후 발송)",
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        MetroTileSurface(
                            modifier = Modifier.height(34.dp),
                            backgroundColor = colors.surface,
                            pressedColor = colors.accent,
                            onClick = { showQuickReply = false }
                        ) {
                            Text(
                                text = "돌아가기",
                                color = colors.textPrimary,
                                fontSize = 12.5.sp,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }
                    QUICK_REPLY_PRESETS.forEach { preset ->
                        MetroTileSurface(
                            modifier = Modifier.fillMaxWidth(),
                            backgroundColor = colors.surface,
                            pressedColor = colors.accent,
                            contentAlignment = Alignment.CenterStart,
                            onClick = { onRejectWithMessage(preset) }
                        ) {
                            Text(
                                text = preset,
                                color = colors.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Light,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            } else {
                // Classic Windows Phone 8.1 Incoming Call Dual 3D Tilt Action Tiles + Quick SMS Reply
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .metroSwivelIn(triggerKey = "ring_actions"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ringHeight),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetroTileSurface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            backgroundColor = colors.callGreen,
                            pressedColor = Color(0xFF005C00),
                            onClick = onAnswer
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MetroIcon(
                                    type = MetroIconType.PHONE,
                                    tint = Color.White,
                                    size = 23.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "응답",
                                    color = Color.White,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Normal
                                )
                            }
                        }

                        MetroTileSurface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            backgroundColor = colors.endCallRed,
                            pressedColor = Color(0xFF9E0D00),
                            onClick = onEndCall
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MetroIcon(
                                    type = MetroIconType.PHONE_END,
                                    tint = Color.White,
                                    size = 23.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "무시",
                                    color = Color.White,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Normal
                                )
                            }
                        }
                    }

                    MetroTileSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        backgroundColor = colors.surface,
                        pressedColor = colors.accent,
                        borderColor = colors.divider,
                        borderWidth = 1.dp,
                        onClick = { showQuickReply = true }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MetroIcon(
                                type = MetroIconType.MESSAGE,
                                tint = colors.foreground,
                                size = 18.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "문자로 응답",
                                color = colors.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Normal
                            )
                        }
                    }
                }
            }
        } else {
            // Swivel Live In-Call ARS DTMF Keypad
            AnimatedVisibility(visible = showKeypad) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .metroSwivelIn(triggerKey = "incall_keypad"),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = callState.dtmfSent.ifEmpty { "키패드 입력 (ARS)" },
                            color = if (callState.dtmfSent.isEmpty()) colors.textMuted else colors.accent,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Light,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        MetroTileSurface(
                            modifier = Modifier.height(34.dp),
                            backgroundColor = colors.surface,
                            pressedColor = colors.accent,
                            onClick = { onSetKeypad(false) }
                        ) {
                            Text(
                                text = "숨기기",
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }

                    val rows = listOf(
                        listOf('1', '2', '3'),
                        listOf('4', '5', '6'),
                        listOf('7', '8', '9'),
                        listOf('*', '0', '#')
                    )
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(keyHeight),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            row.forEach { digit ->
                                MetroTileSurface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    backgroundColor = colors.surface,
                                    pressedColor = colors.accent,
                                    onClick = { onSendDtmf(digit) }
                                ) {
                                    Text(
                                        text = digit.toString(),
                                        color = colors.textPrimary,
                                        fontSize = 26.sp,
                                        fontWeight = FontWeight.Light
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            // Iconic 2x3 WP8 3D Tilt Control Grid with Turnstile Feather entrance
            AnimatedVisibility(visible = !showKeypad) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InCallMetroTile(
                            icon = MetroIconType.SPEAKER,
                            label = "스피커",
                            active = callState.isSpeakerOn,
                            featherIndex = 3,
                            tileHeight = tileHeight,
                            onClick = onToggleSpeaker,
                            modifier = Modifier.weight(1f)
                        )
                        InCallMetroTile(
                            icon = MetroIconType.MIC_OFF,
                            label = "음소거",
                            active = callState.isMuted,
                            featherIndex = 4,
                            tileHeight = tileHeight,
                            onClick = onToggleMute,
                            modifier = Modifier.weight(1f)
                        )
                        InCallMetroTile(
                            icon = MetroIconType.DIALPAD,
                            label = "키패드",
                            active = showKeypad,
                            featherIndex = 5,
                            tileHeight = tileHeight,
                            onClick = { onSetKeypad(true) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InCallMetroTile(
                            icon = MetroIconType.PAUSE,
                            label = "대기",
                            active = callState.isOnHold,
                            featherIndex = 6,
                            tileHeight = tileHeight,
                            onClick = onToggleHold,
                            modifier = Modifier.weight(1f)
                        )
                        InCallMetroTile(
                            icon = MetroIconType.BLUETOOTH,
                            label = "블루투스",
                            active = callState.isBluetoothOn,
                            featherIndex = 7,
                            tileHeight = tileHeight,
                            onClick = onToggleBluetooth,
                            modifier = Modifier.weight(1f)
                        )
                        InCallMetroTile(
                            icon = MetroIconType.RECORD,
                            label = if (callState.isRecording) PhoneFormatUtil.formatCallTimer(recordSeconds) else "녹음",
                            active = callState.isRecording,
                            activeBgOverride = colors.endCallRed,
                            featherIndex = 8,
                            tileHeight = tileHeight,
                            onClick = onToggleRecord,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(if (compact) 4.dp else 12.dp))
                }
            }

            // Iconic Full-Width Windows Phone End Call Bar
            MetroTileSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(endBarHeight)
                    .metroTurnstileFeather(index = 9, triggerKey = "incall_open"),
                backgroundColor = colors.endCallRed,
                pressedColor = Color(0xFF9E0D00),
                onClick = onEndCall
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    MetroIcon(
                        type = MetroIconType.PHONE_END,
                        tint = Color.White,
                        size = 24.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "통화 종료",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun InCallMetroTile(
    icon: MetroIconType,
    label: String,
    active: Boolean,
    featherIndex: Int,
    tileHeight: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeBgOverride: Color? = null
) {
    val colors = LocalMetroColors.current
    val activeBg = activeBgOverride ?: colors.accent
    MetroTileSurface(
        modifier = modifier
            .height(tileHeight)
            .metroTurnstileFeather(index = featherIndex, triggerKey = "incall_open"),
        backgroundColor = if (active) activeBg else colors.surface,
        pressedColor = if (active) colors.accentDark else colors.accent,
        borderColor = if (active) colors.foreground else colors.divider,
        borderWidth = if (active) MetroSpec.BORDER_THICKNESS else 1.dp,
        onClick = onClick
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            MetroIcon(
                type = icon,
                tint = if (active) colors.onAccent else colors.foreground,
                size = 27.dp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                color = if (active) colors.onAccent else colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal
            )
        }
    }
}
