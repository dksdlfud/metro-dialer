package com.metrodialer.app.data

import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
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

data class ContactProfileMatch(
    val displayName: String?,
    val photoUri: String?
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

    fun loadSettings(): DialerSettings = DialerSettings(
        dtmfSoundEnabled = prefs.getBoolean(KEY_DTMF_SOUND, true),
        hapticEnabled = prefs.getBoolean(KEY_HAPTIC, true),
        vibrateOnConnect = prefs.getBoolean(KEY_VIBRATE_ON_CONNECT, true),
        swipeUpToAnswer = prefs.getBoolean(KEY_SWIPE_UP_TO_ANSWER, true),
        groupConsecutiveLogs = prefs.getBoolean(KEY_GROUP_CALL_LOGS, true),
        highRefreshRateEnabled = prefs.getBoolean(KEY_HIGH_REFRESH_RATE, true),
        autoRecordMode = CallAutoRecordMode.fromName(prefs.getString(KEY_AUTO_RECORD_MODE, null)),
        recordAudioSource = CallRecordAudioSource.fromName(prefs.getString(KEY_RECORD_AUDIO_SOURCE, null)),
        recordAgcBoostEnabled = prefs.getBoolean(KEY_RECORD_AGC_BOOST, true)
    )

    fun saveSettings(settings: DialerSettings) {
        prefs.edit()
            .putBoolean(KEY_DTMF_SOUND, settings.dtmfSoundEnabled)
            .putBoolean(KEY_HAPTIC, settings.hapticEnabled)
            .putBoolean(KEY_VIBRATE_ON_CONNECT, settings.vibrateOnConnect)
            .putBoolean(KEY_SWIPE_UP_TO_ANSWER, settings.swipeUpToAnswer)
            .putBoolean(KEY_GROUP_CALL_LOGS, settings.groupConsecutiveLogs)
            .putBoolean(KEY_HIGH_REFRESH_RATE, settings.highRefreshRateEnabled)
            .putString(KEY_AUTO_RECORD_MODE, settings.autoRecordMode.name)
            .putString(KEY_RECORD_AUDIO_SOURCE, settings.recordAudioSource.name)
            .putBoolean(KEY_RECORD_AGC_BOOST, settings.recordAgcBoostEnabled)
            .apply()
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

    fun hasWriteContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    fun hasCallLogPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) ==
            PackageManager.PERMISSION_GRANTED

    fun hasWriteCallLogPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALL_LOG) ==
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
                ContactsContract.CommonDataKinds.Phone.STARRED,
                ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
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
                val photoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)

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
                    val photoUri = if (photoIdx >= 0) cursor.getString(photoIdx)?.takeIf { it.isNotBlank() } else null

                    list.add(
                        ContactItem(
                            id = "${id}_$normalized",
                            name = name,
                            phoneNumber = PhoneFormatUtil.formatKoreanPhoneNumber(rawNumber),
                            normalizedNumber = normalized,
                            label = label,
                            isFavorite = starred,
                            photoUri = photoUri
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            return@withContext ContactsLoadResult(emptyList(), permissionGranted = true)
        }

        val hydrated = PeopleProRepository.hydrateContactMetadata(context, list)
        val sorted = hydrated.sortedWith(
            compareBy<ContactItem> { T9SearchEngine.JUMP_LIST_KEYS.indexOf(T9SearchEngine.jumpListKey(it.name)) }
                .thenBy { it.name.lowercase() }
        )
        ContactsLoadResult(sorted, permissionGranted = true)
    }

    suspend fun loadContactGroups(contacts: List<ContactItem>): List<ContactGroupItem> {
        if (!hasContactsPermission()) return emptyList()
        return PeopleProRepository.loadContactGroups(context, contacts)
    }

    suspend fun createContactGroup(title: String): Long? {
        if (!hasWriteContactsPermission()) return null
        return PeopleProRepository.createContactGroup(context, title)
    }

    suspend fun deleteContactGroup(groupId: Long): Boolean {
        if (!hasWriteContactsPermission()) return false
        return PeopleProRepository.deleteContactGroup(context, groupId)
    }

    suspend fun loadContactDetail(contact: ContactItem): ContactDetailInfo =
        PeopleProRepository.loadContactDetail(context, contact)

    suspend fun saveFullContact(draft: ContactEditorDraft): Boolean {
        if (!hasWriteContactsPermission()) return false
        return PeopleProRepository.saveFullContact(context, draft)
    }

    suspend fun decodeSquarePhotoBytes(uri: android.net.Uri): ByteArray? =
        PeopleProRepository.decodeSquarePhotoBytes(context, uri)

    suspend fun loadCallLogs(groupConsecutive: Boolean = true): CallLogsLoadResult = withContext(Dispatchers.IO) {
        if (!hasCallLogPermission()) {
            return@withContext CallLogsLoadResult(emptyList(), permissionGranted = false)
        }

        val rawList = mutableListOf<CallLogItem>()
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
                while (cursor.moveToNext() && count < 250) {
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

                    rawList.add(
                        CallLogItem(
                            id = id,
                            name = name,
                            phoneNumber = PhoneFormatUtil.formatKoreanPhoneNumber(number),
                            type = type,
                            timestampMillis = date,
                            durationSeconds = duration,
                            count = 1,
                            logIds = listOf(id)
                        )
                    )
                    count++
                }
            }
        } catch (_: Throwable) {
            return@withContext CallLogsLoadResult(emptyList(), permissionGranted = true)
        }

        val finalList = if (groupConsecutive) groupConsecutiveCallLogs(rawList) else rawList
        CallLogsLoadResult(finalList, permissionGranted = true)
    }

    suspend fun deleteCallLogEntries(logIds: List<String>): Boolean = withContext(Dispatchers.IO) {
        if (!hasWriteCallLogPermission() || logIds.isEmpty()) return@withContext false
        try {
            val placeholders = logIds.joinToString(",") { "?" }
            val deleted = context.contentResolver.delete(
                CallLog.Calls.CONTENT_URI,
                "${CallLog.Calls._ID} IN ($placeholders)",
                logIds.toTypedArray()
            )
            deleted > 0
        } catch (_: Throwable) {
            false
        }
    }

    /** Inserts a new local contact natively into Android's ContactsContract provider. */
    suspend fun insertContact(
        name: String,
        phoneNumber: String,
        label: ContactPhoneLabel,
        isFavorite: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanName = name.trim()
        val cleanPhone = phoneNumber.trim()
        if (!hasWriteContactsPermission() || cleanName.isEmpty() || cleanPhone.isEmpty()) {
            return@withContext false
        }
        try {
            val ops = ArrayList<ContentProviderOperation>(3)
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                    .withValue(ContactsContract.RawContacts.STARRED, if (isFavorite) 1 else 0)
                    .build()
            )
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                    )
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, cleanName)
                    .build()
            )
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                    )
                    .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, cleanPhone)
                    .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, label.androidPhoneType)
                    .build()
            )
            context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            true
        } catch (_: Throwable) {
            false
        }
    }

    /** Updates an existing contact's display name, phone number, label, and favorite flag in-place. */
    suspend fun updateContact(
        systemContactId: String,
        name: String,
        phoneNumber: String,
        label: ContactPhoneLabel,
        isFavorite: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanName = name.trim()
        val cleanPhone = phoneNumber.trim()
        val contactIdLong = systemContactId.toLongOrNull() ?: return@withContext false
        if (!hasWriteContactsPermission() || cleanName.isEmpty() || cleanPhone.isEmpty()) {
            return@withContext false
        }
        try {
            // Find the first raw_contact_id belonging to this system contact
            val rawId = context.contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(ContactsContract.RawContacts._ID),
                "${ContactsContract.RawContacts.CONTACT_ID} = ? AND ${ContactsContract.RawContacts.DELETED} = 0",
                arrayOf(systemContactId),
                null
            )?.use { c -> if (c.moveToFirst()) c.getLong(0) else null } ?: return@withContext false

            val ops = ArrayList<ContentProviderOperation>(4)
            ops.add(
                ContentProviderOperation.newUpdate(
                    ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactIdLong)
                )
                    .withValue(ContactsContract.Contacts.STARRED, if (isFavorite) 1 else 0)
                    .build()
            )
            ops.add(
                ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                    .withSelection(
                        "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                        arrayOf(
                            rawId.toString(),
                            ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                        )
                    )
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, cleanName)
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME, null)
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME, null)
                    .build()
            )
            ops.add(
                ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                    .withSelection(
                        "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                        arrayOf(
                            rawId.toString(),
                            ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                        )
                    )
                    .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, cleanPhone)
                    .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, label.androidPhoneType)
                    .build()
            )
            context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            true
        } catch (_: Throwable) {
            false
        }
    }

    /** Deletes a system contact cleanly by its ContactsContract.Contacts._ID. */
    suspend fun deleteContact(systemContactId: String): Boolean = withContext(Dispatchers.IO) {
        if (!hasWriteContactsPermission() || systemContactId.toLongOrNull() == null) {
            return@withContext false
        }
        try {
            val deleted = context.contentResolver.delete(
                ContactsContract.RawContacts.CONTENT_URI,
                "${ContactsContract.RawContacts.CONTACT_ID} = ?",
                arrayOf(systemContactId)
            )
            deleted > 0
        } catch (_: Throwable) {
            false
        }
    }

    /** Toggles the native Android Contacts STARRED favorite state for a contact. */
    suspend fun setContactFavorite(systemContactId: String, favorite: Boolean): Boolean = withContext(Dispatchers.IO) {
        val contactIdLong = systemContactId.toLongOrNull() ?: return@withContext false
        if (!hasWriteContactsPermission()) return@withContext false
        try {
            val values = ContentValues().apply {
                put(ContactsContract.Contacts.STARRED, if (favorite) 1 else 0)
            }
            val updated = context.contentResolver.update(
                ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactIdLong),
                values,
                null,
                null
            )
            updated > 0
        } catch (_: Throwable) {
            false
        }
    }

    fun lookupContactProfileSync(phoneNumber: String): ContactProfileMatch {
        if (!hasContactsPermission()) return ContactProfileMatch(null, null)
        val target = PhoneFormatUtil.digitsOnly(phoneNumber)
        if (target.isEmpty()) return ContactProfileMatch(null, null)
        return try {
            val uri = android.net.Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                android.net.Uri.encode(phoneNumber)
            )
            context.contentResolver.query(
                uri,
                arrayOf(
                    ContactsContract.PhoneLookup.DISPLAY_NAME,
                    ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)?.takeIf { it.isNotBlank() }
                    val photo = cursor.getString(1)?.takeIf { it.isNotBlank() }
                    ContactProfileMatch(name, photo)
                } else {
                    ContactProfileMatch(null, null)
                }
            } ?: ContactProfileMatch(null, null)
        } catch (_: Throwable) {
            ContactProfileMatch(null, null)
        }
    }

    fun lookupContactNameSync(phoneNumber: String): String? =
        lookupContactProfileSync(phoneNumber).displayName

    companion object {
        private const val KEY_ACCENT = "metro_accent"
        private const val KEY_THEME_MODE = "metro_theme_mode"
        private const val KEY_SPEED_DIAL_PREFIX = "speed_dial_slot_"
        private const val KEY_DTMF_SOUND = "pref_dtmf_sound"
        private const val KEY_HAPTIC = "pref_haptic"
        private const val KEY_VIBRATE_ON_CONNECT = "pref_vibrate_on_connect"
        private const val KEY_SWIPE_UP_TO_ANSWER = "pref_swipe_up_to_answer"
        private const val KEY_GROUP_CALL_LOGS = "pref_group_call_logs"
        private const val KEY_HIGH_REFRESH_RATE = "pref_high_refresh_rate"
        private const val KEY_AUTO_RECORD_MODE = "pref_auto_record_mode"
        private const val KEY_RECORD_AUDIO_SOURCE = "pref_record_audio_source"
        private const val KEY_RECORD_AGC_BOOST = "pref_record_agc_boost"

        /**
         * Merges consecutive call log entries sharing the same normalized number and call type
         * (e.g. 3 consecutive missed calls from 김민수 -> "김민수 (3)").
         */
        fun groupConsecutiveCallLogs(logs: List<CallLogItem>): List<CallLogItem> {
            if (logs.size <= 1) return logs
            val out = ArrayList<CallLogItem>(logs.size)
            var i = 0
            while (i < logs.size) {
                val head = logs[i]
                val headDigits = PhoneFormatUtil.digitsOnly(head.phoneNumber)
                var mergedCount = head.count
                val mergedIds = ArrayList<String>(head.logIds)
                var name = head.name
                var j = i + 1
                while (j < logs.size) {
                    val next = logs[j]
                    val nextDigits = PhoneFormatUtil.digitsOnly(next.phoneNumber)
                    if (next.type == head.type && nextDigits == headDigits) {
                        mergedCount += next.count
                        mergedIds.addAll(next.logIds)
                        if (name == null && next.name != null) name = next.name
                        j++
                    } else {
                        break
                    }
                }
                if (mergedCount == head.count && mergedIds.size == head.logIds.size && name == head.name) {
                    out.add(head)
                } else {
                    out.add(
                        head.copy(
                            name = name,
                            count = mergedCount,
                            logIds = mergedIds
                        )
                    )
                }
                i = j
            }
            return out
        }
    }
}
