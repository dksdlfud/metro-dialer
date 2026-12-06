package com.metrodialer.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.metrodialer.app.ui.theme.DesignStyle
import com.metrodialer.app.ui.theme.MetroAccent
import com.metrodialer.app.ui.theme.MetroThemeMode
import com.metrodialer.app.util.PhoneFormatUtil
import com.metrodialer.app.util.T9SearchEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ContactsLoadResult(
    val contacts: List<ContactItem>,
    val permissionGranted: Boolean
)

data class CallLogsLoadResult(
    val callLogs: List<CallLogItem>,
    val permissionGranted: Boolean
)

class DialerRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("metro_dialer_prefs", Context.MODE_PRIVATE)

    fun loadAccent(): MetroAccent = MetroAccent.fromName(prefs.getString(KEY_ACCENT, null))

    fun saveAccent(accent: MetroAccent) {
        prefs.edit().putString(KEY_ACCENT, accent.name).apply()
    }

    fun loadThemeMode(): MetroThemeMode = MetroThemeMode.fromName(prefs.getString(KEY_THEME_MODE, null))

    fun saveThemeMode(mode: MetroThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun loadDesignStyle(): DesignStyle = DesignStyle.fromName(prefs.getString(KEY_DESIGN_STYLE, null))

    fun saveDesignStyle(style: DesignStyle) {
        prefs.edit().putString(KEY_DESIGN_STYLE, style.name).apply()
    }

    fun getSpeedDialContactId(slot: Int): String? =
        prefs.getString("$KEY_SPEED_DIAL_PREFIX$slot", null)

    fun setSpeedDialContactId(slot: Int, contactId: String?) {
        val editor = prefs.edit()
        if (contactId == null) {
            editor.remove("$KEY_SPEED_DIAL_PREFIX$slot")
        } else {
            editor.putString("$KEY_SPEED_DIAL_PREFIX$slot", contactId)
        }
        editor.apply()
    }

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    fun hasCallLogPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun loadContacts(): ContactsLoadResult = withContext(Dispatchers.IO) {
        if (!hasContactsPermission()) {
            return@withContext ContactsLoadResult(emptyList(), permissionGranted = false)
        }

        val list = mutableListOf<ContactItem>()
        val seenKeys = hashSetOf<String>()

        try {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.TYPE,
                ContactsContract.CommonDataKinds.Phone.STARRED
            )
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val typeIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TYPE)
                val starIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.STARRED)

                while (cursor.moveToNext()) {
                    val id = cursor.getString(idIdx) ?: continue
                    val name = cursor.getString(nameIdx)?.trim().orEmpty()
                    val rawNumber = cursor.getString(numIdx)?.trim().orEmpty()
                    if (name.isEmpty() || rawNumber.isEmpty()) continue

                    val normalized = PhoneFormatUtil.digitsOnly(rawNumber)
                    if (normalized.isEmpty()) continue
                    val dedupeKey = "$id|$normalized"
                    if (!seenKeys.add(dedupeKey)) continue

                    val typeInt = if (typeIdx >= 0) cursor.getInt(typeIdx) else ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                    val label = when (typeInt) {
                        ContactsContract.CommonDataKinds.Phone.TYPE_HOME -> "집"
                        ContactsContract.CommonDataKinds.Phone.TYPE_WORK -> "직장"
                        ContactsContract.CommonDataKinds.Phone.TYPE_MAIN -> "대표번호"
                        else -> "휴대전화"
                    }
                    val starred = starIdx >= 0 && cursor.getInt(starIdx) == 1

                    list.add(
                        ContactItem(
                            id = "${id}_$normalized",
                            name = name,
                            phoneNumber = PhoneFormatUtil.formatKoreanPhoneNumber(rawNumber),
                            normalizedNumber = normalized,
                            label = label,
                            isFavorite = starred
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            return@withContext ContactsLoadResult(emptyList(), permissionGranted = true)
        }

        val sorted = list.sortedWith(
            compareBy<ContactItem> { T9SearchEngine.JUMP_LIST_KEYS.indexOf(T9SearchEngine.jumpListKey(it.name)) }
                .thenBy { it.name.lowercase() }
        )
        ContactsLoadResult(sorted, permissionGranted = true)
    }

    suspend fun loadCallLogs(): CallLogsLoadResult = withContext(Dispatchers.IO) {
        if (!hasCallLogPermission()) {
            return@withContext CallLogsLoadResult(emptyList(), permissionGranted = false)
        }

        val list = mutableListOf<CallLogItem>()
        try {
            val projection = arrayOf(
                CallLog.Calls._ID,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.NUMBER,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION
            )
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(CallLog.Calls._ID)
                val nameIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)
                val durIdx = cursor.getColumnIndex(CallLog.Calls.DURATION)

                var count = 0
                while (cursor.moveToNext() && count < 200) {
                    val id = cursor.getString(idIdx) ?: continue
                    val name = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }
                    val number = cursor.getString(numIdx).orEmpty()
                    if (number.isBlank()) continue
                    val type = when (cursor.getInt(typeIdx)) {
                        CallLog.Calls.INCOMING_TYPE -> CallLogType.INCOMING
                        CallLog.Calls.OUTGOING_TYPE -> CallLogType.OUTGOING
                        CallLog.Calls.MISSED_TYPE -> CallLogType.MISSED
                        CallLog.Calls.REJECTED_TYPE -> CallLogType.REJECTED
                        else -> CallLogType.INCOMING
                    }
                    val date = cursor.getLong(dateIdx)
                    val duration = cursor.getLong(durIdx)

                    list.add(
                        CallLogItem(
                            id = id,
                            name = name,
                            phoneNumber = PhoneFormatUtil.formatKoreanPhoneNumber(number),
                            type = type,
                            timestampMillis = date,
                            durationSeconds = duration
                        )
                    )
                    count++
                }
            }
        } catch (_: Throwable) {
            return@withContext CallLogsLoadResult(emptyList(), permissionGranted = true)
        }

        CallLogsLoadResult(list, permissionGranted = true)
    }

    fun lookupContactNameSync(phoneNumber: String): String? {
        if (!hasContactsPermission()) return null
        val target = PhoneFormatUtil.digitsOnly(phoneNumber)
        if (target.isEmpty()) return null
        return try {
            val uri = android.net.Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                android.net.Uri.encode(phoneNumber)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0)?.takeIf { it.isNotBlank() } else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun lookupContactName(phoneNumber: String, contacts: List<ContactItem>): String? {
        val target = PhoneFormatUtil.digitsOnly(phoneNumber)
        if (target.isEmpty()) return null
        return contacts.firstOrNull {
            it.normalizedNumber == target ||
                (target.length >= 8 && it.normalizedNumber.endsWith(target.takeLast(8)))
        }?.name
    }

    companion object {
        private const val KEY_ACCENT = "metro_accent"
        private const val KEY_THEME_MODE = "metro_theme_mode"
        private const val KEY_DESIGN_STYLE = "design_style"
        private const val KEY_SPEED_DIAL_PREFIX = "speed_dial_slot_"
    }
}
