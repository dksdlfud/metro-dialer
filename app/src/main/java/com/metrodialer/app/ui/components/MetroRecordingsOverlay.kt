package com.metrodialer.app.ui.components

import android.content.Intent
import android.media.MediaPlayer
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.metrodialer.app.data.CallRecordingItem
import com.metrodialer.app.telecom.CallRecorderEngine
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.motion.Metro3DTiltBox
import com.metrodialer.app.ui.motion.metroSwivelIn
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroSpec
import com.metrodialer.app.util.PhoneFormatUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure Windows Phone 8.1 Classic Metro Call Recording Archive Overlay:
 * - Pure typography hierarchy, sharp 0dp seek bar, zero decorative icon clutter or subtitles
 * - Built-in MediaPlayer playback, tap-to-seek, FileProvider sharing, and deletion
 */
@Composable
fun MetroRecordingsOverlay(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalMetroColors.current

    var recordings by remember { mutableStateOf<List<CallRecordingItem>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var playingId by remember { mutableStateOf<String?>(null) }
    var isPaused by remember { mutableStateOf(false) }
    var positionMs by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableIntStateOf(1) }

    val playerHolder = remember { arrayOfNulls<MediaPlayer>(1) }
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.KOREA) }

    fun stopPlayer() {
        try {
            playerHolder[0]?.stop()
        } catch (_: Throwable) {
        }
        try {
            playerHolder[0]?.release()
        } catch (_: Throwable) {
        }
        playerHolder[0] = null
        playingId = null
        isPaused = false
        positionMs = 0
        durationMs = 1
    }

    fun startOrTogglePlay(item: CallRecordingItem) {
        if (playingId == item.id && playerHolder[0] != null) {
            val mp = playerHolder[0] ?: return
            try {
                if (mp.isPlaying) {
                    mp.pause()
                    isPaused = true
                } else {
                    mp.start()
                    isPaused = false
                }
            } catch (_: Throwable) {
                stopPlayer()
            }
            return
        }

        stopPlayer()
        try {
            val mp = MediaPlayer().apply {
                setDataSource(item.filePath)
                prepare()
                setOnCompletionListener {
                    stopPlayer()
                }
                start()
            }
            playerHolder[0] = mp
            playingId = item.id
            isPaused = false
            durationMs = mp.duration.coerceAtLeast(1)
            positionMs = 0
        } catch (_: Throwable) {
            stopPlayer()
            Toast.makeText(context, "녹음 파일을 재생할 수 없습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareRecording(item: CallRecordingItem) {
        try {
            val file = File(item.filePath)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "audio/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(share, "통화 녹음 공유"))
        } catch (_: Throwable) {
            Toast.makeText(context, "녹음 파일을 공유할 수 없습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopPlayer() }
    }

    LaunchedEffect(Unit) {
        recordings = withContext(Dispatchers.IO) { CallRecorderEngine.listRecordings(context) }
        loaded = true
    }

    LaunchedEffect(playingId, isPaused) {
        while (playingId != null && !isPaused) {
            val mp = playerHolder[0]
            if (mp != null) {
                try {
                    positionMs = mp.currentPosition
                    durationMs = mp.duration.coerceAtLeast(1)
                } catch (_: Throwable) {
                }
            }
            delay(150L)
        }
    }

    BackHandler {
        stopPlayer()
        onDismiss()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .metroSwivelIn(triggerKey = "metro_recordings")
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "전화",
                color = colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clickable {
                        stopPlayer()
                        onDismiss()
                    },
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
            text = "통화 녹음",
            color = colors.textPrimary,
            fontSize = 38.sp,
            fontWeight = FontWeight.ExtraLight
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (loaded && recordings.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = "저장된 통화 녹음이 없습니다.",
                    color = colors.textMuted,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Light
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(recordings, key = { it.id }) { item ->
                    val isSelected = selectedId == item.id || playingId == item.id
                    val isThisPlaying = playingId == item.id
                    val progress = if (isThisPlaying) {
                        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        Metro3DTiltBox(
                            modifier = Modifier.fillMaxWidth(),
                            backgroundColor = Color.Transparent,
                            pressedColor = colors.surface.copy(alpha = 0.55f),
                            contentAlignment = Alignment.CenterStart,
                            onClick = {
                                selectedId = if (selectedId == item.id && !isThisPlaying) null else item.id
                            }
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = item.callerName ?: item.phoneNumber,
                                    color = if (isThisPlaying) colors.accent else colors.textPrimary,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Light,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                val dateStr = dateFmt.format(Date(item.timestampMillis))
                                val durStr = PhoneFormatUtil.formatCallTimer(item.durationSeconds)
                                val kbStr = "${(item.fileSizeBytes / 1024L).coerceAtLeast(1L)} KB"
                                Text(
                                    text = "$dateStr   $durStr   $kbStr",
                                    color = colors.textSecondary,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (item.callerName != null) {
                                    Text(
                                        text = item.phoneNumber,
                                        color = colors.textMuted,
                                        fontSize = 11.5.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = isSelected) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                            ) {
                                if (isThisPlaying) {
                                    // Pure WP8 sharp 0dp tap-to-seek progress bar
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(18.dp)
                                            .pointerInput(item.id, durationMs) {
                                                detectTapGestures { offset ->
                                                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                    val target = (frac * durationMs).toInt()
                                                    try {
                                                        playerHolder[0]?.seekTo(target)
                                                        positionMs = target
                                                    } catch (_: Throwable) {
                                                    }
                                                }
                                            },
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .background(colors.divider)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(progress)
                                                    .fillMaxHeight()
                                                    .background(colors.accent)
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = PhoneFormatUtil.formatCallTimer((positionMs / 1000L).toLong()),
                                            color = colors.accent,
                                            fontSize = 11.5.sp
                                        )
                                        Text(
                                            text = PhoneFormatUtil.formatCallTimer((durationMs / 1000L).toLong()),
                                            color = colors.textMuted,
                                            fontSize = 11.5.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MetroTileSurface(
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .height(40.dp),
                                        backgroundColor = colors.accent,
                                        pressedColor = colors.accentDark,
                                        onClick = { startOrTogglePlay(item) }
                                    ) {
                                        Text(
                                            text = when {
                                                isThisPlaying && !isPaused -> "일시정지"
                                                isThisPlaying && isPaused -> "계속 재생"
                                                else -> "재생"
                                            },
                                            color = colors.onAccent,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Normal
                                        )
                                    }

                                    MetroTileSurface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp),
                                        backgroundColor = colors.surface,
                                        pressedColor = colors.accent,
                                        onClick = { shareRecording(item) }
                                    ) {
                                        Text(
                                            text = "공유",
                                            color = colors.textPrimary,
                                            fontSize = 14.sp
                                        )
                                    }

                                    MetroTileSurface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp),
                                        backgroundColor = colors.endCallRed.copy(alpha = 0.24f),
                                        pressedColor = colors.endCallRed,
                                        onClick = {
                                            if (playingId == item.id) stopPlayer()
                                            if (CallRecorderEngine.deleteRecording(item.filePath)) {
                                                recordings = recordings.filterNot { it.id == item.id }
                                                if (selectedId == item.id) selectedId = null
                                                Toast.makeText(context, "녹음을 삭제했습니다.", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    ) {
                                        Text(
                                            text = "삭제",
                                            color = colors.textPrimary,
                                            fontSize = 14.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = colors.divider, thickness = 0.7.dp)
                }
            }
        }
    }
}
