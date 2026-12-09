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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import com.metrodialer.app.data.CallLogItem
import com.metrodialer.app.data.ContactGroupItem
import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.data.ContactSortMode
import com.metrodialer.app.util.PhoneFormatUtil
import com.metrodialer.app.engine.rememberContactPhoto
import com.metrodialer.app.ui.components.MetroAvatarTile
import com.metrodialer.app.ui.components.MetroTextBox
import com.metrodialer.app.ui.components.MetroTileSurface
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.motion.Metro3DTiltBox
import com.metrodialer.app.ui.motion.MetroCurves
import com.metrodialer.app.ui.motion.MetroFeatherGate
import com.metrodialer.app.ui.motion.metroSwivelIn
import com.metrodialer.app.ui.motion.metroTurnstileFeather
import com.metrodialer.app.ui.motion.rememberMetroCameraDistance
import com.metrodialer.app.ui.motion.rememberMetroFeatherGate
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroSpec
import com.metrodialer.app.util.T9SearchEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private sealed interface ContactsListEntry {
    data class SectionHeader(val letter: String) : ContactsListEntry
    data class ContactRow(val contact: ContactItem) : ContactsListEntry
}

/**
 * Built-in Windows Phone 8.1 People Hub (Contacts Screen):
 * - Top 3-column sharp 0dp Live Tile Mosaic (favorites + top contacts with real 3D X-axis flip + New Contact tile)
 * - Alphabetical/Choseong People list with iconic WP8 Jump List
 * - Tapping any tile or row opens the built-in WP8 Contact Detail Card (zero external Contacts app needed)
 */
@Composable
fun ContactsScreen(
    contacts: List<ContactItem>,
    permissionGranted: Boolean,
    searchVisible: Boolean,
    visitTrigger: Int,
    onRequestPermissions: () -> Unit,
    onCallContact: (ContactItem) -> Unit,
    onOpenContactDetail: (ContactItem) -> Unit = {},
    onAddNewContact: () -> Unit = {},
    onSendSms: (String) -> Unit,
    onEditInKeypad: (String) -> Unit,
    onPinToSpeedDial: (ContactItem) -> Unit,
    callLogs: List<CallLogItem> = emptyList(),
    contactGroups: List<ContactGroupItem> = emptyList(),
    sortMode: ContactSortMode = ContactSortMode.NAME,
    selectedGroupId: Long? = null,
    onCycleSortMode: () -> Unit = {},
    onSelectGroup: (Long?) -> Unit = {},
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
                text = "저장된 연락처와 피플 허브 라이브 타일, 자체 연락처 관리를 사용하려면 권한을 허용하세요.",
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

    // Precompute per-number call stats for RECENT_CALL and MOST_CALLED sorting
    val callStatsByDigits = remember(callLogs) {
        val lastTs = HashMap<String, Long>(callLogs.size)
        val counts = HashMap<String, Int>(callLogs.size)
        for (log in callLogs) {
            val d = PhoneFormatUtil.digitsOnly(log.phoneNumber)
            if (d.isEmpty()) continue
            val prevTs = lastTs[d] ?: 0L
            if (log.timestampMillis > prevTs) lastTs[d] = log.timestampMillis
            counts[d] = (counts[d] ?: 0) + log.count
        }
        Pair(lastTs, counts)
    }

    // Power Search (name, choseong, phone, company, jobTitle, email, note) + Group Filter
    val filtered = remember(contacts, searchQuery, selectedGroupId) {
        val groupFiltered = when (selectedGroupId) {
            null -> contacts
            -1L -> contacts.filter { it.isFavorite }
            else -> contacts.filter { it.groupIds.contains(selectedGroupId) }
        }
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            groupFiltered
        } else {
            val baseMatches = T9SearchEngine.filterContacts(groupFiltered, q)
            val seen = HashSet<String>(baseMatches.size * 2)
            val merged = ArrayList<ContactItem>(baseMatches.size + 8)
            for (c in baseMatches) {
                if (seen.add(c.id)) merged.add(c)
            }
            val lower = q.lowercase()
            for (c in groupFiltered) {
                if (seen.contains(c.id)) continue
                if (c.company.lowercase().contains(lower) ||
                    c.jobTitle.lowercase().contains(lower) ||
                    c.email.lowercase().contains(lower) ||
                    c.note.lowercase().contains(lower)
                ) {
                    if (seen.add(c.id)) merged.add(c)
                }
            }
            merged
        }
    }

    // Featured contacts for the WP8 People Hub 3x2 Live Tile Mosaic (favorites first, up to 5 + Add tile = 6)
    val featuredContacts = remember(contacts) {
        val favs = contacts.filter { it.isFavorite }
        val rest = contacts.filter { !it.isFavorite }
        (favs + rest).take(5)
    }
    val showMosaic = searchQuery.isBlank() && selectedGroupId == null && sortMode == ContactSortMode.NAME

    // Randomized WP8 3D X-axis Live Tile Flip scheduler for People Hub Mosaic (max 2 flipped at once)
    val mosaicFlipped = remember { mutableStateMapOf<String, Boolean>() }
    LaunchedEffect(featuredContacts, showMosaic, showJumpList) {
        if (!showMosaic || showJumpList || featuredContacts.isEmpty()) return@LaunchedEffect
        val keys = featuredContacts.map { it.id }
        delay(2400L)
        while (true) {
            val backs = keys.filter { mosaicFlipped[it] == true }
            val pool = if (backs.size >= 2) backs else keys
            if (pool.isNotEmpty()) {
                val chosen = pool[Random.nextInt(pool.size)]
                mosaicFlipped[chosen] = !(mosaicFlipped[chosen] ?: false)
            }
            delay(Random.nextLong(2800L, 5000L))
        }
    }

    // Sort & Group contacts according to active ContactSortMode
    val groupedData = remember(filtered, showMosaic, sortMode, callStatsByDigits) {
        val entries = mutableListOf<ContactsListEntry>()
        val headerPositions = mutableMapOf<String, Int>()
        val activeKeysSet = mutableSetOf<String>()
        val offset = (if (showMosaic) 1 else 0) + 1 // +1 for filter/sort bar item

        when (sortMode) {
            ContactSortMode.NAME -> {
                val grouped = filtered.groupBy { T9SearchEngine.jumpListKey(it.name) }
                activeKeysSet.addAll(grouped.keys)
                T9SearchEngine.JUMP_LIST_KEYS.forEach { key ->
                    val group = grouped[key]
                    if (!group.isNullOrEmpty()) {
                        headerPositions[key] = entries.size + offset
                        entries.add(ContactsListEntry.SectionHeader(key))
                        group.forEach { contact ->
                            entries.add(ContactsListEntry.ContactRow(contact))
                        }
                    }
                }
            }
            ContactSortMode.RECENT_CALL -> {
                val lastTs = callStatsByDigits.first
                filtered.sortedByDescending { lastTs[it.normalizedNumber] ?: 0L }.forEach { contact ->
                    entries.add(ContactsListEntry.ContactRow(contact))
                }
            }
            ContactSortMode.MOST_CALLED -> {
                val counts = callStatsByDigits.second
                filtered.sortedByDescending { counts[it.normalizedNumber] ?: 0 }.forEach { contact ->
                    entries.add(ContactsListEntry.ContactRow(contact))
                }
            }
            ContactSortMode.COMPANY -> {
                val grouped = filtered.groupBy { it.company.ifBlank { "소속 없음" } }
                val sortedKeys = grouped.keys.sortedWith(
                    compareBy<String> { it == "소속 없음" }.thenBy { it.lowercase() }
                )
                sortedKeys.forEach { comp ->
                    entries.add(ContactsListEntry.SectionHeader(comp))
                    grouped[comp].orEmpty().forEach { contact ->
                        entries.add(ContactsListEntry.ContactRow(contact))
                    }
                }
            }
        }
        Triple(entries, headerPositions, activeKeysSet.toSet())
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
                    placeholder = "이름, 초성, 번호, 회사, 이메일, 메모 검색...",
                    leadingIcon = MetroIconType.SEARCH,
                    onClear = { searchQuery = "" },
                    modifier = Modifier.padding(horizontal = MetroSpec.PAGE_PAD, vertical = 8.dp)
                )
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = MetroSpec.PAGE_PAD, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showMosaic) {
                    item(key = "people_live_mosaic", contentType = "people_mosaic") {
                        PeopleHubLiveMosaic(
                            featured = featuredContacts,
                            flippedMap = mosaicFlipped,
                            onOpenDetail = onOpenContactDetail,
                            onCallContact = onCallContact,
                            onAddNewContact = onAddNewContact
                        )
                    }
                }

                item(key = "people_filter_sort_bar", contentType = "filter_bar") {
                    PeopleFilterSortBar(
                        sortMode = sortMode,
                        selectedGroupId = selectedGroupId,
                        contactGroups = contactGroups,
                        totalCount = contacts.size,
                        favoriteCount = contacts.count { it.isFavorite },
                        onCycleSortMode = onCycleSortMode,
                        onSelectGroup = onSelectGroup
                    )
                }

                if (listEntries.isEmpty()) {
                    item(key = "contacts_empty", contentType = "empty") {
                        Text(
                            text = if (searchQuery.isNotBlank() || selectedGroupId != null) {
                                "조건에 맞는 연락처가 없습니다."
                            } else {
                                "저장된 연락처가 없습니다. 위 새 연락처 타일로 추가하세요."
                            },
                            color = colors.textMuted,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Light,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                } else {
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
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .metroTurnstileFeather(
                                                index = idx.coerceAtMost(7),
                                                triggerKey = visitTrigger,
                                                enabled = idx < 8,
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
                                    ContactMetroRow(
                                        contact = c,
                                        index = idx,
                                        visitTrigger = visitTrigger,
                                        featherGate = featherGate,
                                        onOpenDetail = { onOpenContactDetail(c) },
                                        onCall = { onCallContact(c) }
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
                        text = "초성 이동",
                        color = colors.textPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Light
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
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
                    itemsIndexed(T9SearchEngine.JUMP_LIST_KEYS) { idx, letter ->
                        val hasGroup = activeKeys.contains(letter)
                        MetroTileSurface(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .metroSwivelIn(
                                    triggerKey = "jump_$showJumpList",
                                    delayMillis = (idx / 4) * 32
                                ),
                            backgroundColor = if (hasGroup) colors.accent else colors.surface,
                            pressedColor = colors.accentDark,
                            enabled = hasGroup,
                            onClick = {
                                showJumpList = false
                                val target = headerPositions[letter]
                                if (target != null) {
                                    scope.launch { listState.scrollToItem(target) }
                                }
                            },
                            contentAlignment = Alignment.BottomStart
                        ) {
                            Text(
                                text = letter,
                                color = if (hasGroup) colors.onAccent else colors.textMuted,
                                fontSize = 28.sp,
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

/**
 * Iconic Windows Phone 8.1 People Hub 3-Column Sharp 0dp Live Tile Mosaic:
 * Up to 5 featured contacts (3D X-axis flipping photo/initial <-> phone summary) + 1 sharp New Contact tile.
 */
@Composable
private fun PeopleHubLiveMosaic(
    featured: List<ContactItem>,
    flippedMap: Map<String, Boolean>,
    onOpenDetail: (ContactItem) -> Unit,
    onCallContact: (ContactItem) -> Unit,
    onAddNewContact: () -> Unit
) {
    val colors = LocalMetroColors.current
    val gap = 6.dp

    // Build rows of 3 cells: featured contacts + trailing "새 연락처" tile
    val totalSlots = featured.size + 1
    val rowCount = (totalSlots + 2) / 3

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        for (r in 0 until rowCount) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                for (c in 0 until 3) {
                    val slotIdx = r * 3 + c
                    when {
                        slotIdx < featured.size -> {
                            val contact = featured[slotIdx]
                            PeopleMosaicLiveTile(
                                contact = contact,
                                showBack = flippedMap[contact.id] == true,
                                onClick = { onOpenDetail(contact) },
                                onLongClick = { onCallContact(contact) },
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                            )
                        }
                        slotIdx == featured.size -> {
                            // Sharp 0dp "+ 새 연락처" tile
                            MetroTileSurface(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                                backgroundColor = colors.surface,
                                pressedColor = colors.accent,
                                borderColor = colors.divider,
                                borderWidth = 1.dp,
                                immediateFeedback = false,
                                onClick = onAddNewContact,
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(10.dp)
                                ) {
                                    MetroIcon(
                                        type = MetroIconType.PERSON_ADD,
                                        tint = colors.foreground,
                                        size = 28.dp,
                                        modifier = Modifier.align(Alignment.Center)
                                    )
                                    Text(
                                        text = "새 연락처",
                                        color = colors.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Clip,
                                        modifier = Modifier.align(Alignment.BottomStart)
                                    )
                                }
                            }
                        }
                        else -> {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeopleMosaicLiveTile(
    contact: ContactItem,
    showBack: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    val camDist = rememberMetroCameraDistance()
    val contactPhoto = rememberContactPhoto(contact.photoUri)
    var renderedBack by remember { mutableStateOf(false) }
    val flipAngle = remember { Animatable(0f) }

    LaunchedEffect(showBack) {
        if (showBack == renderedBack) return@LaunchedEffect
        flipAngle.animateTo(
            targetValue = 90f,
            animationSpec = tween(durationMillis = MetroCurves.FLIP_HALF_MS, easing = MetroCurves.FLIP_IN)
        )
        renderedBack = showBack
        flipAngle.snapTo(-90f)
        flipAngle.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = MetroCurves.FLIP_HALF_MS, easing = MetroCurves.FLIP_OUT)
        )
    }

    MetroTileSurface(
        modifier = modifier,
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
                    Image(
                        bitmap = contactPhoto,
                        contentDescription = contact.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    0.55f to Color(0x33000000),
                                    1.0f to Color(0xCC000000)
                                )
                            )
                    )
                } else {
                    Text(
                        text = contact.name.take(1).uppercase(),
                        color = colors.onAccent.copy(alpha = 0.92f),
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Light,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                if (contact.isFavorite) {
                    MetroIcon(
                        type = MetroIconType.STAR,
                        tint = Color.White.copy(alpha = 0.88f),
                        size = 13.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(7.dp)
                    )
                }
                Text(
                    text = contact.name,
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            } else {
                // Back Face: Solid Accent Tile with Phone + Label
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = contact.label,
                            color = colors.onAccent.copy(alpha = 0.82f),
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = contact.phoneNumber,
                            color = colors.onAccent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 2,
                            overflow = TextOverflow.Clip
                        )
                    }
                    Text(
                        text = contact.name,
                        color = colors.onAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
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
    onOpenDetail: () -> Unit,
    onCall: () -> Unit
) {
    val colors = LocalMetroColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .metroTurnstileFeather(
                index = index.coerceAtMost(7),
                triggerKey = visitTrigger,
                enabled = index < 8,
                itemKey = "cnt_${contact.id}",
                gate = featherGate
            )
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Metro3DTiltBox(
            modifier = Modifier.weight(1f),
            backgroundColor = Color.Transparent,
            pressedColor = colors.surface.copy(alpha = 0.55f),
            immediateFeedback = false,
            contentAlignment = Alignment.CenterStart,
            onClick = onOpenDetail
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
                    val orgLine = listOf(contact.company, contact.jobTitle)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                    val phoneLine = if (contact.extraPhoneCount > 0) {
                        "${contact.phoneNumber} 외 ${contact.extraPhoneCount}개"
                    } else {
                        contact.phoneNumber
                    }
                    Text(
                        text = if (orgLine.isNotEmpty()) "$orgLine / $phoneLine" else phoneLine,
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
            immediateFeedback = false,
            onClick = onCall
        ) {
            MetroIcon(
                type = MetroIconType.PHONE,
                tint = colors.foreground,
                size = 18.dp
            )
        }
    }
}

@Composable
private fun PeopleFilterSortBar(
    sortMode: ContactSortMode,
    selectedGroupId: Long?,
    contactGroups: List<ContactGroupItem>,
    totalCount: Int,
    favoriteCount: Int,
    onCycleSortMode: () -> Unit,
    onSelectGroup: (Long?) -> Unit
) {
    val colors = LocalMetroColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Sort Mode Cycler Chip (Sharp 0dp WP8 outline chip)
        Box(
            modifier = Modifier
                .border(1.5.dp, colors.accent)
                .background(colors.background)
                .clickable(onClick = onCycleSortMode)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = "정렬 ${sortMode.label}",
                color = colors.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }

        PeopleFilterChip(
            label = "전체 $totalCount",
            selected = selectedGroupId == null,
            onClick = { onSelectGroup(null) }
        )
        PeopleFilterChip(
            label = "즐겨찾기 $favoriteCount",
            selected = selectedGroupId == -1L,
            onClick = { onSelectGroup(if (selectedGroupId == -1L) null else -1L) }
        )
        contactGroups.forEach { group ->
            PeopleFilterChip(
                label = "${group.title} ${group.memberCount}",
                selected = selectedGroupId == group.id,
                onClick = { onSelectGroup(if (selectedGroupId == group.id) null else group.id) }
            )
        }
    }
}

@Composable
private fun PeopleFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalMetroColors.current
    Box(
        modifier = Modifier
            .background(if (selected) colors.accent else colors.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) colors.onAccent else colors.textPrimary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}
