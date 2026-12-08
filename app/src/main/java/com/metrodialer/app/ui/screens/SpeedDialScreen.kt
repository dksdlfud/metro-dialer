package com.metrodialer.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrodialer.app.data.CallLogItem
import com.metrodialer.app.data.CallLogType
import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.data.SpeedDialSlot
import com.metrodialer.app.engine.rememberContactPhoto
import com.metrodialer.app.ui.components.MetroAvatarTile
import com.metrodialer.app.ui.components.MetroTileSurface
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.motion.MetroCurves
import com.metrodialer.app.ui.motion.MetroFeatherGate
import com.metrodialer.app.ui.motion.metroSwivelIn
import com.metrodialer.app.ui.motion.metroTurnstileFeather
import com.metrodialer.app.ui.motion.rememberMetroCameraDistance
import com.metrodialer.app.ui.motion.rememberMetroFeatherGate
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroSpec
import com.metrodialer.app.util.PhoneFormatUtil
import kotlinx.coroutines.delay
import kotlin.random.Random

private data class LiveTileSummary(
    val missedCount: Int,
    val backLines: List<String>
)

/**
 * Windows Phone 8 Start-Screen Authentic 3D Flip Live Tile Grid:
 * - Slot #1 is a Wide 4x2 Hero Live Tile (WP8 Wide Tile template)
 * - Slots #2..#7 are Medium 2x2 Flip Live Tiles
 * - Randomized 3D X-axis Flip (0°->90° 400ms -> swap -> -90°->0° 400ms, max 2 flipped at once)
 * - Front Face: WP8 geometric icon + Iconic missed-call count badge + sharp edge-clipped title
 * - Back Face: Live dynamic call history summary (last call status, time, duration/number)
 * - Every tile uses real 3D Directional Perspective Tilt + Staggered Turnstile Feather entrance!
 */
@Composable
fun SpeedDialScreen(
    slots: List<SpeedDialSlot>,
    contacts: List<ContactItem>,
    callLogs: List<CallLogItem>,
    visitTrigger: Int,
    onCallContact: (ContactItem) -> Unit,
    onAssignSlot: (Int, ContactItem?) -> Unit,
    onPinTileToHome: (ContactItem) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    val gridState = rememberLazyGridState()
    val featherGate = rememberMetroFeatherGate(
        visitTrigger = visitTrigger,
        scrollLocked = gridState.isScrollInProgress ||
            gridState.firstVisibleItemIndex > 0 ||
            gridState.firstVisibleItemScrollOffset > 0
    )
    var pickingSlot by remember { mutableStateOf<Int?>(null) }

    BackHandler(enabled = pickingSlot != null) {
        pickingSlot = null
    }

    // Build live BackContent & missed-call count for each speed-dial contact
    val liveSummaries = remember(slots, callLogs) {
        slots.associate { slot ->
            val contact = slot.contact
            if (contact == null) {
                slot.slotNumber to LiveTileSummary(0, emptyList())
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
                val backLines = if (latest != null) {
                    val statusWord = when (latest.type) {
                        CallLogType.MISSED -> "부재중 ${latest.count}건"
                        CallLogType.INCOMING -> "최근 수신"
                        CallLogType.OUTGOING -> "최근 발신"
                        CallLogType.REJECTED -> "거절된 통화"
                    }
                    val timeStr = PhoneFormatUtil.formatRelativeTime(latest.timestampMillis)
                    val thirdLine = if (latest.durationSeconds > 0) {
                        "통화 ${PhoneFormatUtil.formatCallDuration(latest.durationSeconds)}"
                    } else {
                        contact.phoneNumber
                    }
                    listOf(statusWord, timeStr, thirdLine)
                } else {
                    listOf(contact.label, contact.phoneNumber)
                }
                slot.slotNumber to LiveTileSummary(missed, backLines)
            }
        }
    }

    // Authentic WP8 randomized Live Tile flip scheduler (2.5~4.8s interval, max 2 showing back at once)
    val flippedState = remember { mutableStateMapOf<Int, Boolean>() }

    LaunchedEffect(slots, pickingSlot) {
        if (pickingSlot != null) return@LaunchedEffect
        val eligible = slots.filter { it.contact != null }.map { it.slotNumber }
        if (eligible.isEmpty()) return@LaunchedEffect

        // Initial gentle reveal flip after 2.2s so the user sees Live Tiles come alive!
        delay(2200L)
        while (true) {
            val currentBacks = eligible.filter { flippedState[it] == true }
            val candidates = if (currentBacks.size >= 2) {
                currentBacks // Flip one back to front
            } else {
                eligible
            }
            if (candidates.isNotEmpty()) {
                val chosen = candidates[Random.nextInt(candidates.size)]
                flippedState[chosen] = !(flippedState[chosen] ?: false)
            }
            delay(Random.nextLong(2600L, 4800L))
        }
    }

    // Wide panes (foldable inner display) use a 3-column grid: the 4x2 hero tile spans
    // two columns exactly like the Windows Phone Start screen (wide = 2 medium tiles).
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        val gridColumns = if (maxWidth >= 520.dp) 3 else 2
        Column(modifier = Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(gridColumns),
                contentPadding = PaddingValues(horizontal = MetroSpec.PAGE_PAD, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(MetroSpec.TILE_GAP),
                verticalArrangement = Arrangement.spacedBy(MetroSpec.TILE_GAP),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(
                    items = slots,
                    key = { _, it -> it.slotNumber },
                    contentType = { idx, slot ->
                        when {
                            idx == 0 -> "wide_tile"
                            slot.contact != null -> "contact_tile"
                            else -> "empty_tile"
                        }
                    },
                    span = { idx, _ ->
                        // Slot #1 is a WP8 Wide 4x2 Hero Live Tile!
                        GridItemSpan(if (idx == 0) 2 else 1)
                    }
                ) { idx, slot ->
                    val isWide = idx == 0
                    val contact = slot.contact
                    val summary = liveSummaries[slot.slotNumber] ?: LiveTileSummary(0, emptyList())
                    val showBack = flippedState[slot.slotNumber] == true && contact != null

                    if (contact != null) {
                        MetroFlipLiveTile(
                            slotNumber = slot.slotNumber,
                            contact = contact,
                            summary = summary,
                            isWide = isWide,
                            showBack = showBack,
                            featherIndex = idx,
                            visitTrigger = visitTrigger,
                            featherGate = featherGate,
                            onClick = { onCallContact(contact) },
                            onLongClick = { pickingSlot = slot.slotNumber }
                        )
                    } else {
                        MetroTileSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(if (isWide) 2.06f else 1.0f)
                                .metroTurnstileFeather(
                                    index = idx,
                                    triggerKey = visitTrigger,
                                    itemKey = slot.slotNumber,
                                    gate = featherGate
                                ),
                            backgroundColor = colors.surface.copy(alpha = 0.65f),
                            pressedColor = colors.surfaceElevated,
                            borderColor = colors.divider,
                            borderWidth = 1.dp,
                            immediateFeedback = false,
                            onClick = { pickingSlot = slot.slotNumber },
                            contentAlignment = Alignment.TopStart
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = slot.slotNumber.toString(),
                                    color = colors.textMuted.copy(alpha = 0.45f),
                                    fontSize = 44.sp,
                                    fontWeight = FontWeight.ExtraLight,
                                    modifier = Modifier.align(Alignment.TopEnd)
                                )
                                Row(
                                    modifier = Modifier.align(Alignment.BottomStart),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MetroIcon(
                                        type = MetroIconType.ADD,
                                        tint = colors.textSecondary,
                                        size = 15.dp
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "단축번호 지정",
                                        color = colors.textSecondary,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Swivel 3D Contact Picker Overlay for Speed Dial slot assignment
        AnimatedVisibility(
            visible = pickingSlot != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val activeSlot = pickingSlot ?: return@AnimatedVisibility
            val currentAssigned = slots.firstOrNull { it.slotNumber == activeSlot }?.contact

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background.copy(alpha = 0.98f))
                    .metroSwivelIn(triggerKey = "speed_pick_$activeSlot")
                    .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "단축번호 $activeSlot 번 지정",
                        color = colors.textPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Light
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clickable { pickingSlot = null },
                        contentAlignment = Alignment.Center
                    ) {
                        MetroIcon(
                            type = MetroIconType.CLOSE,
                            tint = colors.foreground,
                            size = 20.dp
                        )
                    }
                }

                if (currentAssigned != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    MetroTileSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        backgroundColor = colors.accent,
                        pressedColor = colors.accentDark,
                        onClick = {
                            onPinTileToHome(currentAssigned)
                            pickingSlot = null
                        }
                    ) {
                        Text(
                            text = "홈 화면에 라이브 타일 고정 (${currentAssigned.name})",
                            color = colors.onAccent,
                            fontSize = 14.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    MetroTileSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        backgroundColor = colors.endCallRed.copy(alpha = 0.25f),
                        pressedColor = colors.endCallRed,
                        onClick = {
                            onAssignSlot(activeSlot, null)
                            pickingSlot = null
                        }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MetroIcon(
                                type = MetroIconType.TRASH,
                                tint = colors.textPrimary,
                                size = 17.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "현재 지정 해제 (${currentAssigned.name})",
                                color = colors.textPrimary,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(contacts, key = { it.id }) { contact ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAssignSlot(activeSlot, contact)
                                    pickingSlot = null
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MetroAvatarTile(
                                label = contact.name,
                                backgroundColor = colors.accent,
                                textColor = colors.onAccent,
                                sizeDp = 40,
                                photoUri = contact.photoUri
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = contact.name,
                                    color = colors.textPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Light
                                )
                                Text(
                                    text = contact.phoneNumber,
                                    color = colors.textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        HorizontalDivider(color = colors.divider, thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

/**
 * Single WP8 3D Flip Live Tile:
 * - Outer container handles 3D Directional Tilt + Staggered Turnstile Feather
 * - Inner face handles independent 3D X-axis Flip (0°->90° FLIP_IN, swap face, -90°->0° FLIP_OUT)
 *   so Tilt and Flip rotations never conflict (exact architecture of MetroTiles.java!).
 */
@Composable
private fun MetroFlipLiveTile(
    slotNumber: Int,
    contact: ContactItem,
    summary: LiveTileSummary,
    isWide: Boolean,
    showBack: Boolean,
    featherIndex: Int,
    visitTrigger: Int,
    featherGate: MetroFeatherGate,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = LocalMetroColors.current
    val camDist = rememberMetroCameraDistance()
    val contactPhoto = rememberContactPhoto(contact.photoUri)

    var renderedBack by remember { mutableStateOf(false) }
    val flipAngle = remember { Animatable(0f) }

    LaunchedEffect(showBack) {
        if (showBack == renderedBack) return@LaunchedEffect
        // First half: 0° -> 90° (FLIP_IN, 400ms)
        flipAngle.animateTo(
            targetValue = 90f,
            animationSpec = tween(
                durationMillis = MetroCurves.FLIP_HALF_MS,
                easing = MetroCurves.FLIP_IN
            )
        )
        // Swap front/back face at exactly 90° edge-on!
        renderedBack = showBack
        flipAngle.snapTo(-90f)
        // Second half: -90° -> 0° (FLIP_OUT, 400ms)
        flipAngle.animateTo(
            targetValue = 0f,
            animationSpec = tween(
                durationMillis = MetroCurves.FLIP_HALF_MS,
                easing = MetroCurves.FLIP_OUT
            )
        )
    }

    MetroTileSurface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(if (isWide) 2.06f else 1.0f)
            .metroTurnstileFeather(
                index = featherIndex,
                triggerKey = visitTrigger,
                itemKey = slotNumber,
                gate = featherGate
            ),
        backgroundColor = Color.Transparent,
        pressedColor = colors.accentDark,
        immediateFeedback = false,
        onClick = onClick,
        onLongClick = onLongClick
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationX = flipAngle.value
                    cameraDistance = camDist
                }
                .background(colors.accent)
                .clipToBounds()
        ) {
            if (!renderedBack) {
                if (contactPhoto != null) {
                    // FRONT FACE (WP8 People Hub Full-Bleed Contact Photo Live Tile!)
                    Image(
                        bitmap = contactPhoto,
                        contentDescription = contact.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Subtle top-right & bottom gradient scrim so white WP8 text stays razor sharp
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color(0x55000000),
                                    0.35f to Color.Transparent,
                                    0.60f to Color(0x38000000),
                                    1.0f to Color(0xCC000000)
                                )
                            )
                    )
                    // Top-right slot index + missed-call badge
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (summary.missedCount > 0) {
                            Box(
                                modifier = Modifier
                                    .background(colors.accent)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = summary.missedCount.coerceAtMost(99).toString(),
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Text(
                            text = slotNumber.toString(),
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = if (isWide) 28.sp else 22.sp,
                            fontWeight = FontWeight.Light
                        )
                    }
                    // Bottom-left Title over dark scrim
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = contact.name,
                            color = Color.White,
                            fontSize = if (isWide) 20.sp else 17.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                        if (isWide) {
                            Text(
                                text = contact.phoneNumber,
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                } else {
                    // FRONT FACE (WP8 Iconic Live Tile Template when contact has no photo)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    ) {
                        Text(
                            text = slotNumber.toString(),
                            color = Color.White.copy(alpha = 0.22f),
                            fontSize = if (isWide) 64.sp else 48.sp,
                            fontWeight = FontWeight.ExtraLight,
                            modifier = Modifier.align(Alignment.TopEnd)
                        )

                        // Center Iconic Glyph + Missed-Call Count (exact WP8 Iconic layout)
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            MetroIcon(
                                type = MetroIconType.PHONE,
                                tint = Color.White,
                                size = if (isWide) 44.dp else 38.dp
                            )
                            if (summary.missedCount > 0) {
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = summary.missedCount.coerceAtMost(99).toString(),
                                    color = Color.White,
                                    fontSize = if (isWide) 36.sp else 30.sp,
                                    fontWeight = FontWeight.Light
                                )
                            }
                        }

                        // Bottom-left Title (sharp WP8 edge-clipping without ellipsis!)
                        Column(modifier = Modifier.align(Alignment.BottomStart)) {
                            Text(
                                text = contact.name,
                                color = Color.White,
                                fontSize = if (isWide) 20.sp else 17.sp,
                                fontWeight = FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                            if (isWide) {
                                Text(
                                    text = contact.phoneNumber,
                                    color = Color.White.copy(alpha = 0.82f),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip
                                )
                            }
                        }
                    }
                }
            } else {
                // BACK FACE (WP8 Flip Tile Template: 3-line BackContent top + BackTitle bottom-left)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopStart)
                    ) {
                        summary.backLines.take(3).forEachIndexed { lineIdx, line ->
                            Text(
                                text = line,
                                color = Color.White.copy(alpha = if (lineIdx == 0) 1f else 0.88f),
                                fontSize = if (lineIdx == 0) 18.sp else 14.sp,
                                fontWeight = if (lineIdx == 0) FontWeight.Light else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 20.sp
                            )
                        }
                    }

                    Text(
                        text = contact.name,
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.align(Alignment.BottomStart)
                    )
                }
            }
        }
    }
}
