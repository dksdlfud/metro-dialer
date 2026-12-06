package com.metrodialer.app.telecom

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrodialer.app.ui.components.MetroTileSurface
import com.metrodialer.app.ui.harmony.HarmonyAvatarCircle
import com.metrodialer.app.ui.harmony.HarmonySpringSurface
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.motion.MetroProgressDots
import com.metrodialer.app.ui.motion.metroSwivelIn
import com.metrodialer.app.ui.motion.metroTurnstileFeather
import com.metrodialer.app.ui.theme.DesignStyle
import com.metrodialer.app.ui.theme.HarmonySpec
import com.metrodialer.app.ui.theme.LocalDesignStyle
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroSpec
import com.metrodialer.app.util.PhoneFormatUtil
import kotlinx.coroutines.delay

/**
 * Authentic Windows Phone 8 / 8.1 Classic In-Call Screen:
 * - Iconic WP8 5-Dot Indeterminate ProgressBar while dialing/ringing
 * - 3D Turnstile + Staggered Feather entrance on caller header & 2x3 control tile grid
 * - 3D Directional Perspective Tilt on every control button & full-width End Call bar
 * - 3D Swivel transition for the live ARS DTMF Keypad
 * - Custom WP8 geometric BUTT/MITER icons & full Dark/Light theme support.
 */
@Composable
fun InCallScreen(
    callState: ActiveCallUiState,
    onAnswer: () -> Unit,
    onEndCall: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleHold: () -> Unit,
    onToggleBluetooth: () -> Unit,
    onSendDtmf: (Char) -> Unit,
    onOpenDialer: () -> Unit
) {
    val colors = LocalMetroColors.current
    val designStyle = LocalDesignStyle.current
    var showKeypad by remember { mutableStateOf(false) }
    var elapsedSeconds by remember(callState.connectedAtMillis) { mutableLongStateOf(0L) }

    LaunchedEffect(callState.status, callState.connectedAtMillis) {
        val start = callState.connectedAtMillis
        if (start != null && (callState.status == CallStatus.ACTIVE || callState.status == CallStatus.HOLDING)) {
            while (true) {
                elapsedSeconds = ((System.currentTimeMillis() - start) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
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

    if (designStyle == DesignStyle.HARMONY) {
        HarmonyInCallScreen(
            callState = callState,
            statusText = statusText,
            showKeypad = showKeypad,
            onToggleKeypad = { showKeypad = !showKeypad },
            onAnswer = onAnswer,
            onEndCall = onEndCall,
            onToggleSpeaker = onToggleSpeaker,
            onToggleMute = onToggleMute,
            onToggleHold = onToggleHold,
            onToggleBluetooth = onToggleBluetooth,
            onSendDtmf = onSendDtmf,
            onOpenDialer = onOpenDialer
        )
        return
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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 14.dp)
        ) {
            Text(
                text = topHeaderLabel,
                color = colors.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                modifier = Modifier.metroTurnstileFeather(index = 0, triggerKey = "incall_open")
            )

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

                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(colors.accent.copy(alpha = pulseAlpha)),
                    contentAlignment = Alignment.Center
                ) {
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

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = callState.callerName ?: callState.phoneNumber.ifEmpty { "알 수 없음" },
                        color = colors.textPrimary,
                        fontSize = 34.sp,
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

            Spacer(modifier = Modifier.weight(1f))

            if (callState.status == CallStatus.RINGING) {
                // Classic Windows Phone 8.1 Incoming Call Dual 3D Tilt Action Tiles
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .metroSwivelIn(triggerKey = "ring_actions"),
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
                                onClick = { showKeypad = false }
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
                                    .height(54.dp),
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
                                onClick = onToggleSpeaker,
                                modifier = Modifier.weight(1f)
                            )
                            InCallMetroTile(
                                icon = MetroIconType.MIC_OFF,
                                label = "음소거",
                                active = callState.isMuted,
                                featherIndex = 4,
                                onClick = onToggleMute,
                                modifier = Modifier.weight(1f)
                            )
                            InCallMetroTile(
                                icon = MetroIconType.DIALPAD,
                                label = "키패드",
                                active = showKeypad,
                                featherIndex = 5,
                                onClick = { showKeypad = true },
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
                                onClick = onToggleHold,
                                modifier = Modifier.weight(1f)
                            )
                            InCallMetroTile(
                                icon = MetroIconType.BLUETOOTH,
                                label = "블루투스",
                                active = callState.isBluetoothOn,
                                featherIndex = 7,
                                onClick = onToggleBluetooth,
                                modifier = Modifier.weight(1f)
                            )
                            InCallMetroTile(
                                icon = MetroIconType.PERSON,
                                label = "다이얼러",
                                active = false,
                                featherIndex = 8,
                                onClick = onOpenDialer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }

                // Iconic Full-Width Windows Phone End Call Bar
                MetroTileSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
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

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun InCallMetroTile(
    icon: MetroIconType,
    label: String,
    active: Boolean,
    featherIndex: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    MetroTileSurface(
        modifier = modifier
            .height(92.dp)
            .metroTurnstileFeather(index = featherIndex, triggerKey = "incall_open"),
        backgroundColor = if (active) colors.accent else colors.surface,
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

/**
 * HarmonyOS Style Atmospheric In-Call Screen:
 * - Deep serene gradient canvas
 * - Centered glowing circular avatar + bold caller name + capsule status pill
 * - 2x3 translucent circular frosted controls + iconic 72dp circular red/green call buttons
 */
@Composable
private fun HarmonyInCallScreen(
    callState: ActiveCallUiState,
    statusText: String,
    showKeypad: Boolean,
    onToggleKeypad: () -> Unit,
    onAnswer: () -> Unit,
    onEndCall: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleHold: () -> Unit,
    onToggleBluetooth: () -> Unit,
    onSendDtmf: (Char) -> Unit,
    onOpenDialer: () -> Unit
) {
    val isConnecting = callState.status == CallStatus.DIALING || callState.status == CallStatus.RINGING
    val pulseTransition = rememberInfiniteTransition(label = "harmonyCallPulse")
    val ringScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isConnecting) 1.24f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "harmonyRingScale"
    )
    val ringAlpha by pulseTransition.animateFloat(
        initialValue = 0.28f,
        targetValue = if (isConnecting) 0.04f else 0.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "harmonyRingAlpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF152946),
                        Color(0xFF0D182B),
                        Color(0xFF070C15)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(28.dp))

        // Glowing circular avatar
        Box(
            modifier = Modifier.size(116.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size((92f * ringScale).dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = ringAlpha))
            )
            val displayName = callState.callerName ?: callState.phoneNumber.ifEmpty { "?" }
            HarmonyAvatarCircle(
                label = displayName,
                seed = displayName,
                sizeDp = 88
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = callState.callerName ?: callState.phoneNumber.ifEmpty { "알 수 없음" },
            color = Color.White,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (callState.callerName != null && callState.phoneNumber.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = callState.phoneNumber,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 15.sp
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .padding(horizontal = 14.dp, vertical = 5.dp)
        ) {
            Text(
                text = statusText,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        if (callState.status == CallStatus.RINGING) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    HarmonySpringSurface(
                        onClick = onEndCall,
                        modifier = Modifier.size(72.dp),
                        shape = CircleShape,
                        backgroundColor = HarmonySpec.END_CALL_RED,
                        pressedColor = HarmonySpec.END_CALL_RED_PRESSED,
                        pressedScale = 0.90f
                    ) {
                        MetroIcon(
                            type = MetroIconType.PHONE_END,
                            tint = Color.White,
                            size = 30.dp
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "거절",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 14.sp
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    HarmonySpringSurface(
                        onClick = onAnswer,
                        modifier = Modifier.size(72.dp),
                        shape = CircleShape,
                        backgroundColor = HarmonySpec.CALL_GREEN,
                        pressedColor = HarmonySpec.CALL_GREEN_PRESSED,
                        pressedScale = 0.90f
                    ) {
                        MetroIcon(
                            type = MetroIconType.PHONE,
                            tint = Color.White,
                            size = 30.dp
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "응답",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            AnimatedVisibility(visible = showKeypad) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = callState.dtmfSent.ifEmpty { "ARS 키패드" },
                            color = Color.White.copy(alpha = if (callState.dtmfSent.isEmpty()) 0.55f else 1f),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        HarmonySpringSurface(
                            onClick = onToggleKeypad,
                            shape = CircleShape,
                            backgroundColor = Color.White.copy(alpha = 0.16f),
                            pressedColor = Color.White.copy(alpha = 0.28f)
                        ) {
                            Text(
                                text = "숨기기",
                                color = Color.White,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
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
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            row.forEach { digit ->
                                HarmonySpringSurface(
                                    onClick = { onSendDtmf(digit) },
                                    modifier = Modifier.size(60.dp),
                                    shape = CircleShape,
                                    backgroundColor = Color.White.copy(alpha = 0.14f),
                                    pressedColor = Color.White.copy(alpha = 0.30f),
                                    pressedScale = 0.90f
                                ) {
                                    Text(
                                        text = digit.toString(),
                                        color = Color.White,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            AnimatedVisibility(visible = !showKeypad) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        HarmonyInCallButton(
                            icon = MetroIconType.SPEAKER,
                            label = "스피커",
                            active = callState.isSpeakerOn,
                            onClick = onToggleSpeaker
                        )
                        HarmonyInCallButton(
                            icon = MetroIconType.MIC_OFF,
                            label = "음소거",
                            active = callState.isMuted,
                            onClick = onToggleMute
                        )
                        HarmonyInCallButton(
                            icon = MetroIconType.DIALPAD,
                            label = "키패드",
                            active = showKeypad,
                            onClick = onToggleKeypad
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        HarmonyInCallButton(
                            icon = MetroIconType.PAUSE,
                            label = "대기",
                            active = callState.isOnHold,
                            onClick = onToggleHold
                        )
                        HarmonyInCallButton(
                            icon = MetroIconType.BLUETOOTH,
                            label = "블루투스",
                            active = callState.isBluetoothOn,
                            onClick = onToggleBluetooth
                        )
                        HarmonyInCallButton(
                            icon = MetroIconType.PERSON,
                            label = "다이얼러",
                            active = false,
                            onClick = onOpenDialer
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            // Iconic centered HarmonyOS 72dp circular red Hang-Up FAB
            HarmonySpringSurface(
                onClick = onEndCall,
                modifier = Modifier.size(72.dp),
                shape = CircleShape,
                backgroundColor = HarmonySpec.END_CALL_RED,
                pressedColor = HarmonySpec.END_CALL_RED_PRESSED,
                pressedScale = 0.90f
            ) {
                MetroIcon(
                    type = MetroIconType.PHONE_END,
                    tint = Color.White,
                    size = 30.dp
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun HarmonyInCallButton(
    icon: MetroIconType,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HarmonySpringSurface(
            onClick = onClick,
            modifier = Modifier.size(62.dp),
            shape = CircleShape,
            backgroundColor = if (active) Color.White else Color.White.copy(alpha = 0.14f),
            pressedColor = if (active) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.28f),
            pressedScale = 0.91f
        ) {
            MetroIcon(
                type = icon,
                tint = if (active) Color(0xFF0D182B) else Color.White,
                size = 24.dp
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.84f),
            fontSize = 12.5.sp
        )
    }
}
