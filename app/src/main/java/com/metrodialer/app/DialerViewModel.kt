package com.metrodialer.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.metrodialer.app.data.CallLogItem
import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.data.DialerRepository
import com.metrodialer.app.data.SpeedDialSlot
import com.metrodialer.app.data.T9MatchResult
import com.metrodialer.app.ui.theme.DesignStyle
import com.metrodialer.app.ui.theme.MetroAccent
import com.metrodialer.app.ui.theme.MetroThemeMode
import com.metrodialer.app.util.PhoneFormatUtil
import com.metrodialer.app.util.T9SearchEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DialerUiState(
    val accent: MetroAccent = MetroAccent.COBALT,
    val themeMode: MetroThemeMode = MetroThemeMode.DARK,
    val designStyle: DesignStyle = DesignStyle.METRO,
    val dialedNumber: String = "",
    val contacts: List<ContactItem> = emptyList(),
    val contactsPermissionGranted: Boolean = false,
    val callLogs: List<CallLogItem> = emptyList(),
    val callLogsPermissionGranted: Boolean = false,
    val t9Matches: List<T9MatchResult> = emptyList(),
    val speedDialSlots: List<SpeedDialSlot> = emptyList(),
    val lastDialedNumber: String? = null
)

class DialerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = DialerRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(
        DialerUiState(
            accent = repository.loadAccent(),
            themeMode = repository.loadThemeMode(),
            designStyle = repository.loadDesignStyle(),
            contactsPermissionGranted = repository.hasContactsPermission(),
            callLogsPermissionGranted = repository.hasCallLogPermission()
        )
    )
    val uiState: StateFlow<DialerUiState> = _uiState.asStateFlow()

    init {
        refreshAll()
    }

    fun refreshAll() {
        viewModelScope.launch {
            val contactsRes = repository.loadContacts()
            val logsRes = repository.loadCallLogs()
            val slots = buildSpeedDialSlots(contactsRes.contacts)
            val lastNum = logsRes.callLogs.firstOrNull()?.phoneNumber

            _uiState.update { state ->
                state.copy(
                    contacts = contactsRes.contacts,
                    contactsPermissionGranted = contactsRes.permissionGranted,
                    callLogs = logsRes.callLogs,
                    callLogsPermissionGranted = logsRes.permissionGranted,
                    speedDialSlots = slots,
                    lastDialedNumber = state.lastDialedNumber ?: lastNum,
                    t9Matches = T9SearchEngine.searchByT9(contactsRes.contacts, state.dialedNumber)
                )
            }
        }
    }

    fun setAccent(accent: MetroAccent) {
        repository.saveAccent(accent)
        _uiState.update { it.copy(accent = accent) }
    }

    fun setThemeMode(mode: MetroThemeMode) {
        repository.saveThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setDesignStyle(style: DesignStyle) {
        repository.saveDesignStyle(style)
        _uiState.update { it.copy(designStyle = style) }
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
            state.copy(
                dialedNumber = next,
                t9Matches = T9SearchEngine.searchByT9(state.contacts, next)
            )
        }
    }

    fun setDialedNumber(raw: String) {
        val clean = PhoneFormatUtil.stripToDialable(raw).take(24)
        _uiState.update { state ->
            state.copy(
                dialedNumber = clean,
                t9Matches = T9SearchEngine.searchByT9(state.contacts, clean)
            )
        }
    }

    fun backspace() {
        _uiState.update { state ->
            if (state.dialedNumber.isEmpty()) return@update state
            val next = state.dialedNumber.dropLast(1)
            state.copy(
                dialedNumber = next,
                t9Matches = T9SearchEngine.searchByT9(state.contacts, next)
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

    fun pinContactToFirstEmptySlot(contact: ContactItem): Int {
        val slots = _uiState.value.speedDialSlots
        val existing = slots.firstOrNull { it.contact?.id == contact.id }
        if (existing != null) return existing.slotNumber
        val targetSlot = slots.firstOrNull { it.contact == null }?.slotNumber ?: 7
        assignSpeedDial(targetSlot, contact)
        return targetSlot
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
