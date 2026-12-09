package com.metrodialer.app.data

import androidx.compose.runtime.Immutable

enum class CallLogType {
    INCOMING,
    OUTGOING,
    MISSED,
    REJECTED
}

enum class ContactPhoneLabel(val label: String, val androidPhoneType: Int) {
    MOBILE("휴대전화", 2),
    WORK("직장", 3),
    HOME("집", 1),
    FAX("팩스", 4),
    MAIN("대표번호", 12);

    companion object {
        fun fromLabel(label: String?): ContactPhoneLabel =
            entries.firstOrNull { it.label == label } ?: MOBILE

        fun fromAndroidType(type: Int): ContactPhoneLabel =
            entries.firstOrNull { it.androidPhoneType == type } ?: MOBILE
    }
}

enum class ContactEmailLabel(val label: String, val androidEmailType: Int) {
    PERSONAL("개인", 1),
    WORK("직장", 2),
    OTHER("기타", 3);

    companion object {
        fun fromAndroidType(type: Int): ContactEmailLabel =
            entries.firstOrNull { it.androidEmailType == type } ?: PERSONAL
    }
}

enum class ContactSortMode(val label: String) {
    NAME("이름순"),
    RECENT_CALL("최근 통화순"),
    MOST_CALLED("통화 빈도순"),
    COMPANY("회사별");

    fun next(): ContactSortMode = entries[(ordinal + 1) % entries.size]
}

@Immutable
data class ContactPhoneEntry(
    val number: String,
    val label: ContactPhoneLabel = ContactPhoneLabel.MOBILE,
    val isPrimary: Boolean = false
)

@Immutable
data class ContactEmailEntry(
    val address: String,
    val label: ContactEmailLabel = ContactEmailLabel.PERSONAL
)

@Immutable
data class ContactGroupItem(
    val id: Long,
    val title: String,
    val memberCount: Int = 0
)

enum class ContactPhotoAction {
    KEEP,
    REPLACE,
    REMOVE
}

@Immutable
data class ContactDetailInfo(
    val systemContactId: String,
    val name: String,
    val isFavorite: Boolean = false,
    val photoUri: String? = null,
    val phones: List<ContactPhoneEntry> = emptyList(),
    val emails: List<ContactEmailEntry> = emptyList(),
    val company: String = "",
    val department: String = "",
    val jobTitle: String = "",
    val address: String = "",
    val website: String = "",
    val birthday: String = "",
    val note: String = "",
    val groupIds: List<Long> = emptyList()
)

data class ContactEditorDraft(
    val systemContactId: String? = null,
    val name: String,
    val phones: List<ContactPhoneEntry>,
    val emails: List<ContactEmailEntry> = emptyList(),
    val company: String = "",
    val department: String = "",
    val jobTitle: String = "",
    val address: String = "",
    val website: String = "",
    val birthday: String = "",
    val note: String = "",
    val isFavorite: Boolean = false,
    val groupIds: List<Long> = emptyList(),
    val photoAction: ContactPhotoAction = ContactPhotoAction.KEEP,
    val newPhotoBytes: ByteArray? = null
)

@Immutable
data class ContactItem(
    val id: String,
    val name: String,
    val phoneNumber: String,
    val normalizedNumber: String,
    val label: String = "휴대전화",
    val isFavorite: Boolean = false,
    val photoUri: String? = null,
    val company: String = "",
    val jobTitle: String = "",
    val email: String = "",
    val note: String = "",
    val groupIds: List<Long> = emptyList(),
    val extraPhoneCount: Int = 0
) {
    /** System ContactsContract.Contacts._ID extracted from the composite `${contactId}_${normalized}` key. */
    val systemContactId: String
        get() = id.substringBefore("_")
}

@Immutable
data class CallLogItem(
    val id: String,
    val name: String?,
    val phoneNumber: String,
    val type: CallLogType,
    val timestampMillis: Long,
    val durationSeconds: Long,
    val count: Int = 1,
    val logIds: List<String> = listOf(id)
)

@Immutable
data class T9MatchResult(
    val contact: ContactItem,
    val matchedByNumber: Boolean,
    val matchedIndices: IntRange = IntRange.EMPTY,
    val score: Int
)

@Immutable
data class SpeedDialSlot(
    val slotNumber: Int, // 1..9
    val contact: ContactItem?
)

enum class CallAutoRecordMode(val label: String) {
    MANUAL("수동"),
    ALL("모든 통화"),
    UNKNOWN_ONLY("미등록 번호");

    companion object {
        fun fromName(name: String?): CallAutoRecordMode =
            entries.firstOrNull { it.name == name } ?: MANUAL
    }
}

enum class CallRecordAudioSource(val label: String) {
    AUTO("자동"),
    VOICE_RECOGNITION("음성 인식"),
    VOICE_COMMUNICATION("통화 통신"),
    VOICE_CALL("회선 직접"),
    MIC("마이크");

    companion object {
        fun fromName(name: String?): CallRecordAudioSource =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

@Immutable
data class DialerSettings(
    val dtmfSoundEnabled: Boolean = true,
    val hapticEnabled: Boolean = true,
    val vibrateOnConnect: Boolean = true,
    val swipeUpToAnswer: Boolean = true,
    val groupConsecutiveLogs: Boolean = true,
    val highRefreshRateEnabled: Boolean = true,
    val autoRecordMode: CallAutoRecordMode = CallAutoRecordMode.MANUAL,
    val recordAudioSource: CallRecordAudioSource = CallRecordAudioSource.AUTO,
    val recordAgcBoostEnabled: Boolean = true
)

@Immutable
data class CallRecordingItem(
    val id: String,
    val filePath: String,
    val fileName: String,
    val callerName: String?,
    val phoneNumber: String,
    val timestampMillis: Long,
    val durationSeconds: Long,
    val fileSizeBytes: Long
)

@Immutable
data class BlockedNumberItem(
    val id: String,
    val number: String,
    val formattedNumber: String
)
