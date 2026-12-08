package com.metrodialer.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.ui.components.MetroAvatarTile
import com.metrodialer.app.ui.components.MetroInfoBanner
import com.metrodialer.app.ui.components.MetroTextBox
import com.metrodialer.app.ui.components.MetroTileSurface
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.motion.Metro3DTiltBox
import com.metrodialer.app.ui.motion.MetroFeatherGate
import com.metrodialer.app.ui.motion.metroSwivelIn
import com.metrodialer.app.ui.motion.metroTurnstileFeather
import com.metrodialer.app.ui.motion.rememberMetroFeatherGate
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroSpec
import com.metrodialer.app.util.T9SearchEngine
import kotlinx.coroutines.launch

private sealed interface ContactsListEntry {
    data class SectionHeader(val letter: String) : ContactsListEntry
    data class ContactRow(val contact: ContactItem) : ContactsListEntry
}

@Composable
fun ContactsScreen(
    contacts: List<ContactItem>,
    permissionGranted: Boolean,
    searchVisible: Boolean,
    visitTrigger: Int,
    onRequestPermissions: () -> Unit,
    onCallContact: (ContactItem) -> Unit,
    onSendSms: (String) -> Unit,
    onEditInKeypad: (String) -> Unit,
    onPinToSpeedDial: (ContactItem) -> Unit,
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
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var showJumpList by remember { mutableStateOf(false) }
    var expandedContactId by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = showJumpList) {
        showJumpList = false
    }

    if (!permissionGranted) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(colors.background)
                .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 28.dp),
            verticalArrangement = Arrangement.Top
        ) {
            Text(
                text = "연락처 권한이 필요합니다",
                color = colors.textPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Light
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "저장된 연락처와 초성 T9 검색, 단축번호를 사용하려면 권한을 허용하세요.",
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

    val filtered = remember(contacts, searchQuery) {
        T9SearchEngine.filterContacts(contacts, searchQuery)
    }

    // Group contacts by Windows Phone People Hub Jump List key (ㄱ..ㅎ, A..Z, #)
    val groupedData = remember(filtered) {
        val grouped = filtered.groupBy { T9SearchEngine.jumpListKey(it.name) }
        val entries = mutableListOf<ContactsListEntry>()
        val headerPositions = mutableMapOf<String, Int>()

        T9SearchEngine.JUMP_LIST_KEYS.forEach { key ->
            val group = grouped[key]
            if (!group.isNullOrEmpty()) {
                headerPositions[key] = entries.size
                entries.add(ContactsListEntry.SectionHeader(key))
                group.forEach { contact ->
                    entries.add(ContactsListEntry.ContactRow(contact))
                }
            }
        }
        Triple(entries, headerPositions, grouped.keys)
    }

    val listEntries = groupedData.first
    val headerPositions = groupedData.second
    val activeKeys = groupedData.third

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {

            // Official WP8 TextBox Search Input (solid gray idle -> white + 3px Accent border focused)
            AnimatedVisibility(visible = searchVisible || searchQuery.isNotEmpty()) {
                MetroTextBox(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "이름, 초성(ㄱㅁㅅ), 번호 검색...",
                    leadingIcon = MetroIconType.SEARCH,
                    onClear = { searchQuery = "" },
                    modifier = Modifier.padding(horizontal = MetroSpec.PAGE_PAD, vertical = 8.dp)
                )
            }

            if (listEntries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "검색된 연락처가 없습니다.",
                        color = colors.textMuted,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Light
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = MetroSpec.PAGE_PAD, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(
                        items = listEntries,
                        key = { _, entry ->
                            when (entry) {
                                is ContactsListEntry.SectionHeader -> "hdr_${entry.letter}"
                                is ContactsListEntry.ContactRow -> "cnt_${entry.contact.id}"
                            }
                        },
                        contentType = { _, entry ->
                            when (entry) {
                                is ContactsListEntry.SectionHeader -> "section_hdr"
                                is ContactsListEntry.ContactRow -> "contact_row"
                            }
                        }
                    ) { idx, entry ->
                        when (entry) {
                            is ContactsListEntry.SectionHeader -> {
                                // Iconic Windows Phone 8 People Hub Square Accent Letter Tile!
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .metroTurnstileFeather(
                                            index = idx.coerceAtMost(8),
                                            triggerKey = visitTrigger,
                                            enabled = idx < 10,
                                            itemKey = "hdr_${entry.letter}",
                                            gate = featherGate
                                        )
                                        .padding(top = 6.dp, bottom = 2.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    MetroTileSurface(
                                        modifier = Modifier.size(44.dp),
                                        backgroundColor = colors.accent,
                                        pressedColor = colors.accentDark,
                                        immediateFeedback = false,
                                        onClick = { showJumpList = true },
                                        contentAlignment = Alignment.BottomStart
                                    ) {
                                        Text(
                                            text = entry.letter,
                                            color = colors.onAccent,
                                            fontSize = 23.sp,
                                            fontWeight = FontWeight.Normal,
                                            modifier = Modifier.padding(start = 7.dp, bottom = 3.dp)
                                        )
                                    }
                                }
                            }
                            is ContactsListEntry.ContactRow -> {
                                val c = entry.contact
                                val expanded = expandedContactId == c.id
                                ContactMetroRow(
                                    contact = c,
                                    index = idx,
                                    visitTrigger = visitTrigger,
                                    featherGate = featherGate,
                                    expanded = expanded,
                                    onToggleExpand = {
                                        expandedContactId = if (expanded) null else c.id
                                    },
                                    onCall = { onCallContact(c) },
                                    onSms = { onSendSms(c.phoneNumber) },
                                    onEditInKeypad = { onEditInKeypad(c.phoneNumber) },
                                    onPinToSpeedDial = { onPinToSpeedDial(c) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Iconic Full-Screen Windows Phone 8.1 People Jump List with 3D Row Swivel Cascade!
        AnimatedVisibility(
            visible = showJumpList,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background.copy(alpha = 0.97f))
                    .clickable { showJumpList = false }
                    .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "빠른 이동",
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clickable { showJumpList = false },
                        contentAlignment = Alignment.Center
                    ) {
                        MetroIcon(
                            type = MetroIconType.CLOSE,
                            tint = colors.foreground,
                            size = 20.dp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(T9SearchEngine.JUMP_LIST_KEYS) { idx, key ->
                        val hasItems = key in activeKeys
                        val rowIdx = idx / 4
                        MetroTileSurface(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .metroSwivelIn(
                                    triggerKey = "jumplist_open",
                                    delayMillis = (rowIdx * 26).coerceAtMost(240),
                                    startAngle = 52f
                                ),
                            backgroundColor = if (hasItems) colors.accent else colors.surface.copy(alpha = 0.55f),
                            pressedColor = if (hasItems) colors.accentDark else colors.surface.copy(alpha = 0.55f),
                            enabled = hasItems,
                            onClick = {
                                if (hasItems) {
                                    val targetIdx = headerPositions[key] ?: 0
                                    showJumpList = false
                                    scope.launch {
                                        listState.animateScrollToItem(targetIdx)
                                    }
                                }
                            },
                            contentAlignment = Alignment.BottomStart
                        ) {
                            Text(
                                text = key,
                                color = if (hasItems) colors.onAccent else colors.textMuted.copy(alpha = 0.45f),
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Light,
                                modifier = Modifier.padding(start = 10.dp, bottom = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactMetroRow(
    contact: ContactItem,
    index: Int,
    visitTrigger: Int,
    featherGate: MetroFeatherGate,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onCall: () -> Unit,
    onSms: () -> Unit,
    onEditInKeypad: () -> Unit,
    onPinToSpeedDial: () -> Unit
) {
    val colors = LocalMetroColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .metroTurnstileFeather(
                index = index.coerceAtMost(8),
                triggerKey = visitTrigger,
                enabled = index < 10,
                itemKey = "cnt_${contact.id}",
                gate = featherGate
            )
            .padding(vertical = 2.dp)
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
                onClick = onToggleExpand
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetroAvatarTile(
                        label = contact.name,
                        backgroundColor = colors.surfaceElevated,
                        textColor = colors.textPrimary,
                        sizeDp = 46,
                        photoUri = contact.photoUri
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = contact.name,
                                color = colors.textPrimary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Light,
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
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            MetroTileSurface(
                modifier = Modifier.size(42.dp),
                backgroundColor = colors.surface,
                pressedColor = colors.accent,
                onClick = onCall
            ) {
                MetroIcon(
                    type = MetroIconType.PHONE,
                    tint = colors.foreground,
                    size = 18.dp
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
                ContactQuickAction(
                    icon = MetroIconType.PHONE,
                    label = "통화",
                    highlighted = true,
                    onClick = onCall,
                    modifier = Modifier.weight(1f)
                )
                ContactQuickAction(
                    icon = MetroIconType.MESSAGE,
                    label = "문자",
                    onClick = onSms,
                    modifier = Modifier.weight(1f)
                )
                ContactQuickAction(
                    icon = MetroIconType.STAR,
                    label = "단축등록",
                    onClick = onPinToSpeedDial,
                    modifier = Modifier.weight(1f)
                )
                ContactQuickAction(
                    icon = MetroIconType.DIALPAD,
                    label = "키패드",
                    onClick = onEditInKeypad,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ContactQuickAction(
    icon: MetroIconType,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    val colors = LocalMetroColors.current
    MetroTileSurface(
        modifier = modifier.height(40.dp),
        backgroundColor = if (highlighted) colors.accent else colors.surface,
        pressedColor = if (highlighted) colors.accentDark else colors.accent,
        onClick = onClick
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            MetroIcon(
                type = icon,
                tint = if (highlighted) colors.onAccent else colors.foreground,
                size = 15.dp
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                color = if (highlighted) colors.onAccent else colors.textPrimary,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}
