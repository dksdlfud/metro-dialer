package com.metrodialer.app.ui.components

import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrodialer.app.data.CallLogItem
import com.metrodialer.app.data.CallLogType
import com.metrodialer.app.data.CallRecordingItem
import com.metrodialer.app.data.ContactDetailInfo
import com.metrodialer.app.data.ContactEditorDraft
import com.metrodialer.app.data.ContactEmailEntry
import com.metrodialer.app.data.ContactEmailLabel
import com.metrodialer.app.data.ContactGroupItem
import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.data.ContactPhoneEntry
import com.metrodialer.app.data.ContactPhoneLabel
import com.metrodialer.app.data.ContactPhotoAction
import com.metrodialer.app.data.PeopleProRepository
import com.metrodialer.app.telecom.CallRecorderEngine
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroSpec
import com.metrodialer.app.util.PhoneFormatUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Pro-Grade Windows Phone 8.1 People Hub Contact Detail Card (Mini-CRM):
 * - Sharp 0dp 88dp avatar tile + name + company/jobTitle + favorite toggle
 * - Mini-CRM stats strip (total calls, cumulative duration, last contact time)
 * - 2x2 sharp 0dp Action Live Tiles (Call, SMS, Speed Dial, Pin Home Tile)
 * - Multi-phone list with direct Call/SMS per number
 * - Rich profile metadata (emails, org, address, website, birthday, groups, note)
 * - Inline call recordings playback matched to this contact
 * - vCard 3.0 sharing + Edit + Keypad Edit + 2-step Delete + Per-contact call history
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MetroContactDetailOverlay(
    contact: ContactItem,
    detail: ContactDetailInfo?,
    allGroups: List<ContactGroupItem>,
    callLogs: List<CallLogItem>,
    onCall: (String) -> Unit,
    onSendSms: (String) -> Unit,
    onEditInKeypad: (String) -> Unit,
    onPinToSpeedDial: () -> Unit,
    onPinHomeTile: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalMetroColors.current
    var confirmDelete by remember(contact.id) { mutableStateOf(false) }

    val phones = remember(detail, contact) {
        val list = detail?.phones.orEmpty()
        if (list.isNotEmpty()) list else listOf(
            ContactPhoneEntry(contact.phoneNumber, ContactPhoneLabel.fromLabel(contact.label), true)
        )
    }
    val allNormalizedDigits = remember(phones, contact) {
        phones.map { PhoneFormatUtil.digitsOnly(it.number) }.filter { it.isNotEmpty() }.toSet() +
            setOf(contact.normalizedNumber)
    }

    val relatedLogs = remember(callLogs, allNormalizedDigits) {
        callLogs.filter { allNormalizedDigits.contains(PhoneFormatUtil.digitsOnly(it.phoneNumber)) }
    }

    // Mini-CRM call statistics
    val totalCalls = remember(relatedLogs) { relatedLogs.sumOf { it.count } }
    val totalDurationSec = remember(relatedLogs) { relatedLogs.sumOf { it.durationSeconds } }
    val lastCallTimeText = remember(relatedLogs) {
        relatedLogs.firstOrNull()?.let { PhoneFormatUtil.formatRelativeTime(it.timestampMillis) } ?: "기록 없음"
    }

    // Load recordings matching this contact off the UI thread
    var relatedRecordings by remember(contact.id) { mutableStateOf<List<CallRecordingItem>>(emptyList()) }
    LaunchedEffect(contact.id, allNormalizedDigits) {
        relatedRecordings = withContext(Dispatchers.IO) {
            CallRecorderEngine.listRecordings(context).filter { rec ->
                allNormalizedDigits.contains(PhoneFormatUtil.digitsOnly(rec.phoneNumber))
            }.take(5)
        }
    }

    // Lightweight inline MediaPlayer for contact recordings
    var playingId by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            try {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            } catch (_: Throwable) {
            }
            mediaPlayer = null
        }
    }
    fun togglePlayRecording(rec: CallRecordingItem) {
        if (playingId == rec.id) {
            try {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            } catch (_: Throwable) {
            }
            mediaPlayer = null
            playingId = null
            return
        }
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            val mp = MediaPlayer().apply {
                setDataSource(rec.filePath)
                setOnCompletionListener {
                    playingId = null
                    release()
                    mediaPlayer = null
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            playingId = rec.id
        } catch (_: Throwable) {
            playingId = null
            Toast.makeText(context, "녹음 파일을 재생할 수 없습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler(onBack = onDismiss)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top WP8 Header Chrome
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "피플",
                color = colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp
            )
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

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = MetroSpec.PAGE_PAD, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Hero Identity Tile + Favorite Star Toggle
            item(key = "hero") {
                val orgSubtitle = listOf(
                    detail?.company.orEmpty().ifBlank { contact.company },
                    detail?.department.orEmpty(),
                    detail?.jobTitle.orEmpty().ifBlank { contact.jobTitle }
                ).filter { it.isNotBlank() }.joinToString(" / ")

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetroAvatarTile(
                        label = contact.name,
                        backgroundColor = colors.accent,
                        textColor = colors.onAccent,
                        sizeDp = 88,
                        photoUri = contact.photoUri
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = contact.name,
                            color = colors.textPrimary,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Light,
                            letterSpacing = (-0.8).sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (orgSubtitle.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = orgSubtitle,
                                color = colors.textSecondary,
                                fontSize = 13.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = contact.phoneNumber,
                            color = colors.accent,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    MetroTileSurface(
                        modifier = Modifier.size(44.dp),
                        backgroundColor = if (contact.isFavorite) colors.accent else colors.surface,
                        pressedColor = colors.accentDark,
                        onClick = onToggleFavorite
                    ) {
                        MetroIcon(
                            type = MetroIconType.STAR,
                            tint = if (contact.isFavorite) colors.onAccent else colors.textMuted,
                            size = 20.dp
                        )
                    }
                }
            }

            // 2. Mini-CRM Call Stats Strip (3 sharp 0dp metric tiles)
            item(key = "crm_stats") {
                val durLabel = when {
                    totalDurationSec >= 3600 -> "${totalDurationSec / 3600}시간 ${(totalDurationSec % 3600) / 60}분"
                    totalDurationSec >= 60 -> "${totalDurationSec / 60}분 ${totalDurationSec % 60}초"
                    else -> "${totalDurationSec}초"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CrmStatTile(label = "총 통화", value = "${totalCalls}회", modifier = Modifier.weight(1f))
                    CrmStatTile(label = "누적 시간", value = durLabel, modifier = Modifier.weight(1f))
                    CrmStatTile(label = "최근 연락", value = lastCallTimeText, modifier = Modifier.weight(1f))
                }
            }

            // 3. 2x2 Sharp 0dp WP8 Action Live Tiles
            item(key = "action_tiles") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PeopleActionTile(
                            icon = MetroIconType.PHONE,
                            label = "전화 걸기",
                            accented = true,
                            onClick = { onCall(contact.phoneNumber) },
                            modifier = Modifier.weight(1f)
                        )
                        PeopleActionTile(
                            icon = MetroIconType.MESSAGE,
                            label = "문자 보내기",
                            accented = false,
                            onClick = { onSendSms(contact.phoneNumber) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PeopleActionTile(
                            icon = MetroIconType.STAR,
                            label = "단축번호 등록",
                            accented = false,
                            onClick = onPinToSpeedDial,
                            modifier = Modifier.weight(1f)
                        )
                        PeopleActionTile(
                            icon = MetroIconType.DIALPAD,
                            label = "홈 타일 고정",
                            accented = false,
                            onClick = onPinHomeTile,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. Multi-Phone Numbers List (shown when contact has 2+ numbers, or always clean)
            if (phones.size > 1) {
                item(key = "multi_phones") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "전화번호 (${phones.size})",
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        phones.forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.surface)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.number,
                                        color = colors.textPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Light
                                    )
                                    Text(
                                        text = entry.label.label,
                                        color = colors.textMuted,
                                        fontSize = 12.sp
                                    )
                                }
                                MetroTileSurface(
                                    modifier = Modifier.size(36.dp),
                                    backgroundColor = colors.accent,
                                    pressedColor = colors.accentDark,
                                    onClick = { onCall(entry.number) }
                                ) {
                                    MetroIcon(type = MetroIconType.PHONE, tint = colors.onAccent, size = 16.dp)
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                MetroTileSurface(
                                    modifier = Modifier.size(36.dp),
                                    backgroundColor = colors.surfaceElevated,
                                    pressedColor = colors.accent,
                                    onClick = { onSendSms(entry.number) }
                                ) {
                                    MetroIcon(type = MetroIconType.MESSAGE, tint = colors.foreground, size = 16.dp)
                                }
                            }
                        }
                    }
                }
            }

            // 5. Rich Profile Metadata (Emails, Address, Website, Birthday, Groups, Note)
            val emails = detail?.emails.orEmpty()
            val address = detail?.address.orEmpty()
            val website = detail?.website.orEmpty()
            val birthday = detail?.birthday.orEmpty()
            val note = detail?.note.orEmpty().ifBlank { contact.note }
            val memberGroups = allGroups.filter { (detail?.groupIds ?: contact.groupIds).contains(it.id) }
            val hasRichInfo = emails.isNotEmpty() || address.isNotBlank() || website.isNotBlank() ||
                birthday.isNotBlank() || note.isNotBlank() || memberGroups.isNotEmpty()

            if (hasRichInfo) {
                item(key = "rich_info") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        emails.forEach { email ->
                            DetailInfoRow(
                                label = "이메일 (${email.label.label})",
                                value = email.address,
                                accentValue = true,
                                onClick = {
                                    try {
                                        context.startActivity(
                                            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${email.address}"))
                                        )
                                    } catch (_: Throwable) {
                                    }
                                }
                            )
                        }
                        if (birthday.isNotBlank()) {
                            DetailInfoRow(label = "생일", value = birthday)
                        }
                        if (address.isNotBlank()) {
                            DetailInfoRow(label = "주소", value = address)
                        }
                        if (website.isNotBlank()) {
                            DetailInfoRow(
                                label = "웹사이트",
                                value = website,
                                accentValue = true,
                                onClick = {
                                    try {
                                        val url = if (website.startsWith("http")) website else "https://$website"
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    } catch (_: Throwable) {
                                    }
                                }
                            )
                        }
                        if (memberGroups.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(text = "그룹", color = colors.textMuted, fontSize = 12.sp)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    memberGroups.forEach { g ->
                                        Box(
                                            modifier = Modifier
                                                .background(colors.accent)
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = g.title,
                                                color = colors.onAccent,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (note.isNotBlank()) {
                            DetailInfoRow(label = "메모", value = note)
                        }
                    }
                }
            }

            // 6. Inline Call Recordings for This Contact
            if (relatedRecordings.isNotEmpty()) {
                item(key = "contact_recordings") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "통화 녹음 (${relatedRecordings.size})",
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        relatedRecordings.forEach { rec ->
                            val isPlaying = playingId == rec.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isPlaying) colors.accent else colors.surface)
                                    .clickable { togglePlayRecording(rec) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPlaying) "재생 중 (눌러서 정지)" else PhoneFormatUtil.formatRelativeTime(rec.timestampMillis),
                                        color = if (isPlaying) colors.onAccent else colors.textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Light
                                    )
                                    Text(
                                        text = "${rec.durationSeconds}초 / ${rec.fileSizeBytes / 1024} KB",
                                        color = if (isPlaying) colors.onAccent.copy(alpha = 0.85f) else colors.textMuted,
                                        fontSize = 12.sp
                                    )
                                }
                                Text(
                                    text = if (isPlaying) "정지" else "재생",
                                    color = if (isPlaying) colors.onAccent else colors.accent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // 7. Management Actions (Edit, Share vCard, Keypad Edit, 2-step Delete)
            item(key = "manage_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetroButton(
                            label = "연락처 수정",
                            onClick = onEdit,
                            modifier = Modifier.weight(1f)
                        )
                        MetroButton(
                            label = "vCard 공유",
                            onClick = {
                                val effectiveDetail = detail ?: ContactDetailInfo(
                                    systemContactId = contact.systemContactId,
                                    name = contact.name,
                                    phones = phones,
                                    company = contact.company,
                                    jobTitle = contact.jobTitle,
                                    note = contact.note
                                )
                                val vcard = PeopleProRepository.buildVCardText(effectiveDetail)
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "${contact.name} 연락처")
                                    putExtra(Intent.EXTRA_TEXT, vcard)
                                }
                                try {
                                    context.startActivity(Intent.createChooser(share, "연락처 공유"))
                                } catch (_: Throwable) {
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetroButton(
                            label = "키패드 편집",
                            onClick = { onEditInKeypad(contact.phoneNumber) },
                            modifier = Modifier.weight(1f)
                        )
                        if (!confirmDelete) {
                            MetroButton(
                                label = "연락처 삭제",
                                onClick = { confirmDelete = true },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            MetroButton(
                                label = "정말 삭제",
                                filled = true,
                                onClick = onDelete,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (confirmDelete) {
                        MetroButton(
                            label = "삭제 취소",
                            onClick = { confirmDelete = false },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 8. Per-Contact Call History Timeline
            if (relatedLogs.isNotEmpty()) {
                item(key = "history_header") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.divider)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "최근 통화 기록",
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                items(items = relatedLogs.take(10), key = { "clog_${it.id}" }) { log ->
                    val isMissed = log.type == CallLogType.MISSED || log.type == CallLogType.REJECTED
                    val typeWord = when (log.type) {
                        CallLogType.INCOMING -> "수신"
                        CallLogType.OUTGOING -> "발신"
                        CallLogType.MISSED -> "부재중"
                        CallLogType.REJECTED -> "거절됨"
                    }
                    val dur = when {
                        log.durationSeconds >= 60 -> ", ${log.durationSeconds / 60}분 ${log.durationSeconds % 60}초"
                        log.durationSeconds > 0 -> ", ${log.durationSeconds}초"
                        else -> ""
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$typeWord$dur",
                            color = if (isMissed) colors.missedRed else colors.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Light
                        )
                        Text(
                            text = PhoneFormatUtil.formatRelativeTime(log.timestampMillis),
                            color = colors.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            item(key = "bottom_pad") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun CrmStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    Column(
        modifier = modifier
            .background(colors.surface)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = colors.textMuted,
            fontSize = 11.sp,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            color = colors.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DetailInfoRow(
    label: String,
    value: String,
    accentValue: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val colors = LocalMetroColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Text(text = label, color = colors.textMuted, fontSize = 12.sp)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            color = if (accentValue) colors.accent else colors.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Light
        )
    }
}

@Composable
private fun PeopleActionTile(
    icon: MetroIconType,
    label: String,
    accented: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    MetroTileSurface(
        modifier = modifier.height(74.dp),
        backgroundColor = if (accented) colors.accent else colors.surface,
        pressedColor = if (accented) colors.accentDark else colors.accent,
        onClick = onClick,
        contentAlignment = Alignment.BottomStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            MetroIcon(
                type = icon,
                tint = if (accented) colors.onAccent else colors.foreground,
                size = 22.dp,
                modifier = Modifier.align(Alignment.TopEnd)
            )
            Text(
                text = label,
                color = if (accented) colors.onAccent else colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier.align(Alignment.BottomStart)
            )
        }
    }
}

/**
 * Pro-Grade Windows Phone 8.1 Built-in Rich Contact Editor:
 * - Profile Photo picker with sharp 0dp square crop & delete
 * - Dynamic multi-phone & multi-email rows
 * - Company, Department, Job Title, Birthday, Address, Website, Note
 * - Group membership chips + inline New Group creator
 * - Favorite toggle + pinned bottom Save / Cancel bar
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MetroContactEditorOverlay(
    editingContact: ContactItem?,
    initialDetail: ContactDetailInfo?,
    allGroups: List<ContactGroupItem>,
    initialPhoneNumber: String = "",
    onDecodePhoto: (Uri, (ByteArray?) -> Unit) -> Unit,
    onCreateGroup: (String, (Long?) -> Unit) -> Unit,
    onSave: (ContactEditorDraft) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMetroColors.current
    val haptic = LocalHapticFeedback.current

    var name by remember(editingContact, initialDetail) {
        mutableStateOf(initialDetail?.name ?: editingContact?.name.orEmpty())
    }
    val phones = remember(editingContact, initialDetail, initialPhoneNumber) {
        mutableStateListOf<ContactPhoneEntry>().apply {
            val seed = initialDetail?.phones.orEmpty()
            if (seed.isNotEmpty()) {
                addAll(seed)
            } else {
                add(
                    ContactPhoneEntry(
                        number = editingContact?.phoneNumber ?: initialPhoneNumber,
                        label = ContactPhoneLabel.fromLabel(editingContact?.label),
                        isPrimary = true
                    )
                )
            }
        }
    }
    val emails = remember(editingContact, initialDetail) {
        mutableStateListOf<ContactEmailEntry>().apply {
            addAll(initialDetail?.emails.orEmpty())
        }
    }
    var company by remember(editingContact, initialDetail) {
        mutableStateOf(initialDetail?.company ?: editingContact?.company.orEmpty())
    }
    var department by remember(editingContact, initialDetail) {
        mutableStateOf(initialDetail?.department.orEmpty())
    }
    var jobTitle by remember(editingContact, initialDetail) {
        mutableStateOf(initialDetail?.jobTitle ?: editingContact?.jobTitle.orEmpty())
    }
    var birthday by remember(editingContact, initialDetail) {
        mutableStateOf(initialDetail?.birthday.orEmpty())
    }
    var address by remember(editingContact, initialDetail) {
        mutableStateOf(initialDetail?.address.orEmpty())
    }
    var website by remember(editingContact, initialDetail) {
        mutableStateOf(initialDetail?.website.orEmpty())
    }
    var note by remember(editingContact, initialDetail) {
        mutableStateOf(initialDetail?.note ?: editingContact?.note.orEmpty())
    }
    var isFavorite by remember(editingContact, initialDetail) {
        mutableStateOf(initialDetail?.isFavorite ?: editingContact?.isFavorite ?: false)
    }
    val selectedGroupIds = remember(editingContact, initialDetail) {
        mutableStateListOf<Long>().apply {
            addAll(initialDetail?.groupIds ?: editingContact?.groupIds.orEmpty())
        }
    }
    var newGroupTitle by remember { mutableStateOf("") }

    var photoAction by remember(editingContact) { mutableStateOf(ContactPhotoAction.KEEP) }
    var newPhotoBytes by remember(editingContact) { mutableStateOf<ByteArray?>(null) }
    val previewBitmap = remember(newPhotoBytes) {
        newPhotoBytes?.let { bytes ->
            try {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } catch (_: Throwable) {
                null
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onDecodePhoto(uri) { bytes ->
                if (bytes != null) {
                    newPhotoBytes = bytes
                    photoAction = ContactPhotoAction.REPLACE
                }
            }
        }
    }

    val canSave = name.trim().isNotEmpty() && phones.any { it.number.trim().isNotEmpty() }

    BackHandler(onBack = onDismiss)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "피플",
                color = colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp
            )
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

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = MetroSpec.PAGE_PAD, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "title") {
                Text(
                    text = if (editingContact == null) "새 연락처" else "연락처 수정",
                    color = colors.textPrimary,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-1.0).sp
                )
            }

            // 1. Profile Photo Picker Row (0dp square crop)
            item(key = "photo_picker") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (previewBitmap != null && photoAction == ContactPhotoAction.REPLACE) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(68.dp)
                        )
                    } else {
                        MetroAvatarTile(
                            label = name.ifBlank { "?" },
                            backgroundColor = colors.accent,
                            textColor = colors.onAccent,
                            sizeDp = 68,
                            photoUri = if (photoAction == ContactPhotoAction.REMOVE) null else editingContact?.photoUri
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetroButton(
                            label = "사진 선택",
                            onClick = { photoPickerLauncher.launch("image/*") },
                            modifier = Modifier.weight(1f)
                        )
                        if (photoAction == ContactPhotoAction.REPLACE ||
                            (photoAction == ContactPhotoAction.KEEP && !editingContact?.photoUri.isNullOrBlank())
                        ) {
                            MetroButton(
                                label = "사진 삭제",
                                onClick = {
                                    newPhotoBytes = null
                                    photoAction = ContactPhotoAction.REMOVE
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 2. Name
            item(key = "name_field") {
                EditorFieldBlock(
                    label = "이름",
                    value = name,
                    placeholder = "이름 입력",
                    onValueChange = { name = it }
                )
            }

            // 3. Dynamic Multi-Phone List
            item(key = "phones_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "전화번호", color = colors.textSecondary, fontSize = 14.sp)
                    phones.forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .border(1.5.dp, colors.accent)
                                    .clickable {
                                        val nextLabel = ContactPhoneLabel.entries[
                                            (entry.label.ordinal + 1) % ContactPhoneLabel.entries.size
                                        ]
                                        phones[idx] = entry.copy(label = nextLabel)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 11.dp)
                            ) {
                                Text(
                                    text = entry.label.label,
                                    color = colors.accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            MetroTextBox(
                                value = entry.number,
                                onValueChange = { phones[idx] = entry.copy(number = it) },
                                placeholder = "010-0000-0000",
                                leadingIcon = null,
                                onClear = if (entry.number.isNotEmpty()) ({ phones[idx] = entry.copy(number = "") }) else null,
                                modifier = Modifier.weight(1f)
                            )
                            if (phones.size > 1) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(colors.surface)
                                        .clickable { phones.removeAt(idx) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    MetroIcon(type = MetroIconType.CLOSE, tint = colors.textMuted, size = 16.dp)
                                }
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .background(colors.surface)
                            .clickable {
                                phones.add(ContactPhoneEntry("", ContactPhoneLabel.WORK, false))
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "+ 전화번호 추가",
                            color = colors.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // 4. Dynamic Multi-Email List
            item(key = "emails_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "이메일", color = colors.textSecondary, fontSize = 14.sp)
                    emails.forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .border(1.5.dp, colors.accent)
                                    .clickable {
                                        val nextLabel = ContactEmailLabel.entries[
                                            (entry.label.ordinal + 1) % ContactEmailLabel.entries.size
                                        ]
                                        emails[idx] = entry.copy(label = nextLabel)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 11.dp)
                            ) {
                                Text(
                                    text = entry.label.label,
                                    color = colors.accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            MetroTextBox(
                                value = entry.address,
                                onValueChange = { emails[idx] = entry.copy(address = it) },
                                placeholder = "example@domain.com",
                                leadingIcon = null,
                                onClear = if (entry.address.isNotEmpty()) ({ emails[idx] = entry.copy(address = "") }) else null,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(colors.surface)
                                    .clickable { emails.removeAt(idx) },
                                contentAlignment = Alignment.Center
                            ) {
                                MetroIcon(type = MetroIconType.CLOSE, tint = colors.textMuted, size = 16.dp)
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .background(colors.surface)
                            .clickable {
                                emails.add(ContactEmailEntry("", ContactEmailLabel.PERSONAL))
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "+ 이메일 추가",
                            color = colors.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // 5. Business & Profile Fields
            item(key = "org_fields") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EditorFieldBlock("회사", company, "회사명", { company = it })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EditorFieldBlock("부서", department, "부서명", { department = it }, Modifier.weight(1f))
                        EditorFieldBlock("직함", jobTitle, "직함", { jobTitle = it }, Modifier.weight(1f))
                    }
                    EditorFieldBlock("생일", birthday, "YYYY-MM-DD", { birthday = it })
                    EditorFieldBlock("주소", address, "주소 입력", { address = it })
                    EditorFieldBlock("웹사이트", website, "https://", { website = it })
                    EditorFieldBlock("메모", note, "관계 메모, 특이사항 등", { note = it })
                }
            }

            // 6. Group Membership Chips + Inline New Group
            item(key = "groups_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "그룹", color = colors.textSecondary, fontSize = 14.sp)
                    if (allGroups.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            allGroups.forEach { group ->
                                val selected = selectedGroupIds.contains(group.id)
                                Box(
                                    modifier = Modifier
                                        .background(if (selected) colors.accent else colors.surface)
                                        .clickable {
                                            if (selected) selectedGroupIds.remove(group.id)
                                            else selectedGroupIds.add(group.id)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = group.title,
                                        color = if (selected) colors.onAccent else colors.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MetroTextBox(
                            value = newGroupTitle,
                            onValueChange = { newGroupTitle = it },
                            placeholder = "새 그룹 이름 (예: 가족, 직장)",
                            leadingIcon = null,
                            onClear = if (newGroupTitle.isNotEmpty()) ({ newGroupTitle = "" }) else null,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .background(colors.accent)
                                .clickable(enabled = newGroupTitle.trim().isNotEmpty()) {
                                    val title = newGroupTitle.trim()
                                    newGroupTitle = ""
                                    onCreateGroup(title) { newId ->
                                        if (newId != null && !selectedGroupIds.contains(newId)) {
                                            selectedGroupIds.add(newId)
                                        }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp)
                        ) {
                            Text(
                                text = "추가",
                                color = colors.onAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // 7. Favorite Toggle
            item(key = "favorite_toggle") {
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                isFavorite = !isFavorite
                            }
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "즐겨찾기",
                        color = colors.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Light,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (isFavorite) "켬" else "끔",
                        color = if (isFavorite) colors.accent else colors.textMuted,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    MetroToggleSwitch(checked = isFavorite, depressed = pressed)
                }
            }
        }

        // Pinned Bottom Save / Cancel Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetroButton(
                label = "저장",
                filled = true,
                enabled = canSave,
                onClick = {
                    onSave(
                        ContactEditorDraft(
                            systemContactId = editingContact?.systemContactId,
                            name = name.trim(),
                            phones = phones.toList(),
                            emails = emails.toList(),
                            company = company.trim(),
                            department = department.trim(),
                            jobTitle = jobTitle.trim(),
                            address = address.trim(),
                            website = website.trim(),
                            birthday = birthday.trim(),
                            note = note.trim(),
                            isFavorite = isFavorite,
                            groupIds = selectedGroupIds.toList(),
                            photoAction = photoAction,
                            newPhotoBytes = newPhotoBytes
                        )
                    )
                },
                modifier = Modifier.weight(1f)
            )
            MetroButton(
                label = "취소",
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun EditorFieldBlock(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Text(text = label, color = colors.textSecondary, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(5.dp))
        MetroTextBox(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            leadingIcon = null,
            onClear = if (value.isNotEmpty()) ({ onValueChange("") }) else null
        )
    }
}
