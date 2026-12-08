package com.metrodialer.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrodialer.app.data.CallLogItem
import com.metrodialer.app.data.CallLogType
import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.data.ContactPhoneLabel
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroSpec
import com.metrodialer.app.util.PhoneFormatUtil

/**
 * Pure Windows Phone 8.1 Built-in People Card (Contact Detail Overlay):
 * - Sharp 0dp contact photo/initial hero tile + Light 34sp typography
 * - 2x2 sharp 0dp Live Action Tiles (Call, SMS, Speed Dial, Pin to Home Screen)
 * - In-app Edit, Favorite toggle, 2-step Delete, and per-contact call history timeline
 */
@Composable
fun MetroContactDetailOverlay(
    contact: ContactItem,
    callLogs: List<CallLogItem>,
    onCall: () -> Unit,
    onSms: () -> Unit,
    onEditInKeypad: () -> Unit,
    onPinToSpeedDial: () -> Unit,
    onPinToHomeTile: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCopyNumber: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMetroColors.current
    var confirmDelete by remember(contact.id) { mutableStateOf(false) }

    val contactHistory = remember(contact.normalizedNumber, contact.name, callLogs) {
        callLogs.filter { log ->
            PhoneFormatUtil.digitsOnly(log.phoneNumber) == contact.normalizedNumber ||
                (log.name != null && log.name == contact.name)
        }.take(12)
    }

    BackHandler(onBack = onDismiss)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Chrome Eyebrow + Close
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero WP8 Contact Header
            item(key = "hero") {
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
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Light,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = contact.phoneNumber,
                            color = colors.accent,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Normal,
                            modifier = Modifier.clickable(onClick = onCopyNumber)
                        )
                        Text(
                            text = contact.label,
                            color = colors.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                    MetroTileSurface(
                        modifier = Modifier.size(44.dp),
                        backgroundColor = if (contact.isFavorite) colors.accent else colors.surface,
                        pressedColor = colors.accentDark,
                        onClick = onToggleFavorite
                    ) {
                        MetroIcon(
                            type = MetroIconType.STAR,
                            tint = if (contact.isFavorite) colors.onAccent else colors.textSecondary,
                            size = 20.dp
                        )
                    }
                }
            }

            // 2x2 Sharp 0dp WP8 Action Live Tiles
            item(key = "action_tiles") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(MetroSpec.TILE_GAP)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MetroSpec.TILE_GAP)
                    ) {
                        PeopleActionTile(
                            icon = MetroIconType.PHONE,
                            label = "전화 걸기",
                            accented = true,
                            onClick = onCall,
                            modifier = Modifier.weight(1f)
                        )
                        PeopleActionTile(
                            icon = MetroIconType.MESSAGE,
                            label = "문자 보내기",
                            accented = false,
                            onClick = onSms,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MetroSpec.TILE_GAP)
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
                            onClick = onPinToHomeTile,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Built-in Contact Management Row (Edit / Copy / Keypad / Delete)
            item(key = "manage_row") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                            label = "키패드 편집",
                            onClick = onEditInKeypad,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (!confirmDelete) {
                        MetroButton(
                            label = "연락처 삭제",
                            onClick = { confirmDelete = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetroTileSurface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                                backgroundColor = colors.endCallRed,
                                pressedColor = colors.endCallRed.copy(alpha = 0.8f),
                                onClick = onDelete
                            ) {
                                Text(
                                    text = "삭제 확인",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            MetroButton(
                                label = "취소",
                                onClick = { confirmDelete = false },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item(key = "div_hist") {
                HorizontalDivider(color = colors.divider, thickness = 1.dp)
            }

            item(key = "hist_title") {
                Text(
                    text = "최근 통화 기록",
                    color = colors.textSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal
                )
            }

            if (contactHistory.isEmpty()) {
                item(key = "hist_empty") {
                    Text(
                        text = "통화 기록이 없습니다",
                        color = colors.textMuted,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Light,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            } else {
                items(
                    items = contactHistory,
                    key = { it.id },
                    contentType = { "contact_history_row" }
                ) { log ->
                    val isMissed = log.type == CallLogType.MISSED || log.type == CallLogType.REJECTED
                    val typeWord = when (log.type) {
                        CallLogType.INCOMING -> "수신"
                        CallLogType.OUTGOING -> "발신"
                        CallLogType.MISSED -> "부재중"
                        CallLogType.REJECTED -> "거절"
                    }
                    val dur = if (log.durationSeconds > 0L) {
                        ", ${PhoneFormatUtil.formatCallDuration(log.durationSeconds)}"
                    } else {
                        ""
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
private fun PeopleActionTile(
    icon: MetroIconType,
    label: String,
    accented: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    MetroTileSurface(
        modifier = modifier.height(78.dp),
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
                size = 24.dp,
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
 * Pure Windows Phone 8.1 Built-in Contact Editor (Create / Edit):
 * Zero external Contacts app dependency — writes natively to ContactsContract.
 */
@Composable
fun MetroContactEditorOverlay(
    editingContact: ContactItem?,
    initialPhoneNumber: String = "",
    onSave: (name: String, phoneNumber: String, label: ContactPhoneLabel, isFavorite: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMetroColors.current
    val haptic = LocalHapticFeedback.current
    var name by remember(editingContact) { mutableStateOf(editingContact?.name.orEmpty()) }
    var phone by remember(editingContact, initialPhoneNumber) {
        mutableStateOf(editingContact?.phoneNumber ?: initialPhoneNumber)
    }
    var selectedLabel by remember(editingContact) {
        mutableStateOf(ContactPhoneLabel.fromLabel(editingContact?.label))
    }
    var isFavorite by remember(editingContact) { mutableStateOf(editingContact?.isFavorite ?: false) }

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

            item(key = "name_field") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "이름",
                        color = colors.textSecondary,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    MetroTextBox(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = "이름 입력",
                        leadingIcon = null,
                        onClear = if (name.isNotEmpty()) ({ name = "" }) else null
                    )
                }
            }

            item(key = "phone_field") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "전화번호",
                        color = colors.textSecondary,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    MetroTextBox(
                        value = phone,
                        onValueChange = { phone = it },
                        placeholder = "010-0000-0000",
                        leadingIcon = null,
                        onClear = if (phone.isNotEmpty()) ({ phone = "" }) else null
                    )
                }
            }

            item(key = "label_picker") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "구분",
                        color = colors.textSecondary,
                        fontSize = 14.sp
                    )
                    ContactPhoneLabel.entries.forEach { option ->
                        val interaction = remember { MutableInteractionSource() }
                        val pressed by interaction.collectIsPressedAsState()
                        val selected = selectedLabel == option
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedLabel = option
                                    }
                                )
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MetroRadioButton(selected = selected, pressed = pressed)
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = option.label,
                                color = if (selected) colors.textPrimary else colors.textSecondary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Light
                            )
                        }
                    }
                }
            }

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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetroButton(
                label = "저장",
                filled = true,
                enabled = name.trim().isNotEmpty() && phone.trim().isNotEmpty(),
                onClick = { onSave(name.trim(), phone.trim(), selectedLabel, isFavorite) },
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
