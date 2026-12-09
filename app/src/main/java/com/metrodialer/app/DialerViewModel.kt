package com.metrodialer.app

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.metrodialer.app.data.BlockedNumberItem
import com.metrodialer.app.data.CallLogItem
import com.metrodialer.app.data.ContactDetailInfo
import com.metrodialer.app.data.ContactEditorDraft
import com.metrodialer.app.data.ContactGroupItem
import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.data.ContactPhoneLabel
import com.metrodialer.app.data.ContactPhotoAction
import com.metrodialer.app.data.ContactSortMode
import com.metrodialer.app.data.DialerRepository
import com.metrodialer.app.data.DialerSettings
import com.metrodialer.app.data.SpeedDialSlot
import com.metrodialer.app.data.T9MatchResult
import com.metrodialer.app.engine.ContactPhotoEngine
import com.metrodialer.app.engine.MetroContactIndex
import com.metrodialer.app.telecom.BlockNumberManager
import com.metrodialer.app.ui.theme.MetroAccent
import com.metrodialer.app.ui.theme.MetroThemeMode
import com.metrodialer.app.util.PhoneFormatUtil
import com.metrodialer.app.util.T9SearchEngine
import com.metrodialer.app.widget.MetroWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class DialerUiState(
    val accent: MetroAccent = MetroAccent.COBALT,
    val themeMode: MetroThemeMode = MetroThemeMode.DARK,
    val settings: DialerSettings = DialerSettings(),
    val dialedNumber: String = "",
    val contacts: List<ContactItem> = emptyList(),
    val contactGroups: List<ContactGroupItem> = emptyList(),
    val contactSortMode: ContactSortMode = ContactSortMode.NAME,
    val selectedGroupId: Long? = null, // null = 전체, -1L = 즐겨찾기, >0 = 그룹 ID
    val contactsPermissionGranted: Boolean = false,
    val callLogs: List<CallLogItem> = emptyList(),
    val callLogsPermissionGranted: Boolean = false,
    val t9Matches: List<T9MatchResult> = emptyList(),
    val speedDialSlots: List<SpeedDialSlot> = emptyList(),
    val lastDialedNumber: String? = null,
    val blockedNumbers: List<BlockedNumberItem> = emptyList(),
    val blockingSupported: Boolean = false
)

class DialerViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = DialerRepository(appContext)
    @Volatile
    private var contactIndex: MetroContactIndex? = null

    private val _uiState = MutableStateFlow(
        DialerUiState(
            accent = repository.loadAccent(),
            themeMode = repository.loadThemeMode(),
            settings = repository.loadSettings(),
            contactsPermissionGranted = repository.hasContactsPermission(),
            callLogsPermissionGranted = repository.hasCallLogPermission(),
            blockingSupported = BlockNumberManager.isSupported(appContext)
        )
    )
    val uiState: StateFlow<DialerUiState> = _uiState.asStateFlow()

    init {
        refreshAll()
    }

    fun refreshAll() {
        viewModelScope.launch {
            val currentSettings = _uiState.value.settings
            val blockSupported = BlockNumberManager.isSupported(appContext)

            // Parallel IO pipeline: load contacts, call logs, and blocked list concurrently
            val (contactsRes, logsRes, blocked) = coroutineScope {
                val contactsDef = async { repository.loadContacts() }
                val logsDef = async {
                    repository.loadCallLogs(groupConsecutive = currentSettings.groupConsecutiveLogs)
                }
                val blockedDef = async(Dispatchers.IO) {
                    if (blockSupported) BlockNumberManager.loadBlockedNumbers(appContext) else emptyList()
                }
                Triple(contactsDef.await(), logsDef.await(), blockedDef.await())
            }

            val groups = repository.loadContactGroups(contactsRes.contacts)
            val builtIndex = withContext(Dispatchers.Default) {
                T9SearchEngine.getOrBuildIndex(contactsRes.contacts)
            }
            contactIndex = builtIndex
            val slots = buildSpeedDialSlots(contactsRes.contacts)
            val lastNum = logsRes.callLogs.firstOrNull()?.phoneNumber

            _uiState.update { state ->
                val validSelectedGroup = state.selectedGroupId?.takeIf { sel ->
                    sel == -1L || groups.any { it.id == sel }
                }
                state.copy(
                    contacts = contactsRes.contacts,
                    contactGroups = groups,
                    selectedGroupId = validSelectedGroup,
                    contactsPermissionGranted = contactsRes.permissionGranted,
                    callLogs = logsRes.callLogs,
                    callLogsPermissionGranted = logsRes.permissionGranted,
                    speedDialSlots = slots,
                    lastDialedNumber = state.lastDialedNumber ?: lastNum,
                    t9Matches = builtIndex.searchByT9(state.dialedNumber, limit = 6),
                    blockedNumbers = blocked,
                    blockingSupported = blockSupported
                )
            }

            // Pre-warm GPU contact photos for SpeedDial + top visible contacts off the UI thread
            val prefetchUris = buildList(24) {
                for (s in slots) {
                    val u = s.contact?.photoUri
                    if (!u.isNullOrBlank()) add(u)
                }
                for (c in contactsRes.contacts) {
                    if (size >= 24) break
                    if (!c.photoUri.isNullOrBlank()) add(c.photoUri)
                }
            }
            if (prefetchUris.isNotEmpty()) {
                ContactPhotoEngine.prefetch(viewModelScope, appContext, prefetchUris, maxCount = 18)
            }
            MetroWidgetUpdater.refreshAllWidgetsAsync(appContext)
        }
    }

    fun updateSettings(transform: (DialerSettings) -> DialerSettings) {
        val prev = _uiState.value.settings
        val next = transform(prev)
        repository.saveSettings(next)
        _uiState.update { it.copy(settings = next) }
        if (prev.groupConsecutiveLogs != next.groupConsecutiveLogs) {
            refreshAll()
        }
    }

    fun setAccent(accent: MetroAccent) {
        repository.saveAccent(accent)
        _uiState.update { it.copy(accent = accent) }
        MetroWidgetUpdater.refreshAllWidgetsAsync(appContext)
    }

    fun setThemeMode(mode: MetroThemeMode) {
        repository.saveThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun toggleThemeMode() {
        val next = if (_uiState.value.themeMode == MetroThemeMode.DARK) {
            MetroThemeMode.LIGHT
        } else {
            MetroThemeMode.DARK
        }
        setThemeMode(next)
    }

    fun appendDigit(digit: String) {
        _uiState.update { state ->
            val next = (state.dialedNumber + digit).take(24)
            val matches = contactIndex?.searchByT9(next, limit = 6)
                ?: T9SearchEngine.searchByT9(state.contacts, next, limit = 6)
            state.copy(
                dialedNumber = next,
                t9Matches = matches
            )
        }
    }

    fun setDialedNumber(raw: String) {
        val clean = PhoneFormatUtil.stripToDialable(raw).take(24)
        _uiState.update { state ->
            val matches = contactIndex?.searchByT9(clean, limit = 6)
                ?: T9SearchEngine.searchByT9(state.contacts, clean, limit = 6)
            state.copy(
                dialedNumber = clean,
                t9Matches = matches
            )
        }
    }

    fun backspace() {
        _uiState.update { state ->
            if (state.dialedNumber.isEmpty()) return@update state
            val next = state.dialedNumber.dropLast(1)
            val matches = if (next.isEmpty()) {
                emptyList()
            } else {
                contactIndex?.searchByT9(next, limit = 6)
                    ?: T9SearchEngine.searchByT9(state.contacts, next, limit = 6)
            }
            state.copy(
                dialedNumber = next,
                t9Matches = matches
            )
        }
    }

    fun clearDialedNumber() {
        _uiState.update { it.copy(dialedNumber = "", t9Matches = emptyList()) }
    }

    fun recordLastDialed(number: String) {
        _uiState.update { it.copy(lastDialedNumber = PhoneFormatUtil.formatKoreanPhoneNumber(number)) }
    }

    fun assignSpeedDial(slot: Int, contact: ContactItem?) {
        repository.setSpeedDialContactId(slot, contact?.id)
        _uiState.update { state ->
            state.copy(speedDialSlots = buildSpeedDialSlots(state.contacts))
        }
    }

    fun hasWriteContactsPermission(): Boolean = repository.hasWriteContactsPermission()

    fun createContact(
        name: String,
        phoneNumber: String,
        label: ContactPhoneLabel,
        isFavorite: Boolean,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val ok = repository.insertContact(name, phoneNumber, label, isFavorite)
            if (ok) refreshAll()
            onDone(ok)
        }
    }

    fun updateContact(
        contact: ContactItem,
        name: String,
        phoneNumber: String,
        label: ContactPhoneLabel,
        isFavorite: Boolean,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val ok = repository.updateContact(contact.systemContactId, name, phoneNumber, label, isFavorite)
            if (ok) refreshAll()
            onDone(ok)
        }
    }

    fun deleteContact(contact: ContactItem, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = repository.deleteContact(contact.systemContactId)
            if (ok) refreshAll()
            onDone(ok)
        }
    }

    fun toggleContactFavorite(contact: ContactItem, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = repository.setContactFavorite(contact.systemContactId, !contact.isFavorite)
            if (ok) refreshAll()
            onDone(ok)
        }
    }

    fun cycleContactSortMode() {
        _uiState.update { it.copy(contactSortMode = it.contactSortMode.next()) }
    }

    fun selectContactGroup(groupId: Long?) {
        _uiState.update { it.copy(selectedGroupId = groupId) }
    }

    fun createContactGroup(title: String, onDone: (Long?) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.createContactGroup(title)
            if (id != null) refreshAll()
            onDone(id)
        }
    }

    fun deleteContactGroup(groupId: Long, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = repository.deleteContactGroup(groupId)
            if (ok) refreshAll()
            onDone(ok)
        }
    }

    fun loadContactDetail(contact: ContactItem, onLoaded: (ContactDetailInfo) -> Unit) {
        viewModelScope.launch {
            val detail = repository.loadContactDetail(contact)
            onLoaded(detail)
        }
    }

    fun saveFullContact(draft: ContactEditorDraft, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = repository.saveFullContact(draft)
            if (ok) {
                if (draft.photoAction != ContactPhotoAction.KEEP) {
                    ContactPhotoEngine.clear()
                }
                refreshAll()
            }
            onDone(ok)
        }
    }

    fun decodeSquarePhotoBytes(uri: android.net.Uri, onDecoded: (ByteArray?) -> Unit) {
        viewModelScope.launch {
            val bytes = repository.decodeSquarePhotoBytes(uri)
            onDecoded(bytes)
        }
    }

    fun pinContactToFirstEmptySlot(contact: ContactItem): Int {
        val slots = _uiState.value.speedDialSlots
        val existing = slots.firstOrNull { it.contact?.id == contact.id }
        if (existing != null) return existing.slotNumber
        val targetSlot = slots.firstOrNull { it.contact == null }?.slotNumber ?: 7
        assignSpeedDial(targetSlot, contact)
        return targetSlot
    }

    fun deleteCallLog(item: CallLogItem, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = repository.deleteCallLogEntries(item.logIds)
            if (ok) {
                refreshAll()
            }
            onResult(ok)
        }
    }

    fun blockNumber(rawNumber: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = BlockNumberManager.blockNumber(appContext, rawNumber)
            if (ok) {
                refreshAll()
            }
            onResult(ok)
        }
    }

    fun unblockNumber(number: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = BlockNumberManager.unblockNumber(appContext, number)
            if (ok) {
                refreshAll()
            }
            onResult(ok)
        }
    }

    private fun buildSpeedDialSlots(contacts: List<ContactItem>): List<SpeedDialSlot> {
        val byId = contacts.associateBy { it.id }
        val favorites = contacts.filter { it.isFavorite }
        var hasAnySaved = false
        for (i in 1..7) {
            if (repository.getSpeedDialContactId(i) != null) {
                hasAnySaved = true
                break
            }
        }

        return (1..7).map { slotNum ->
            val savedId = repository.getSpeedDialContactId(slotNum)
            val contact = when {
                savedId != null -> byId[savedId]
                !hasAnySaved && slotNum <= favorites.size -> favorites[slotNum - 1]
                else -> null
            }
            SpeedDialSlot(slotNumber = slotNum, contact = contact)
        }
    }
}
