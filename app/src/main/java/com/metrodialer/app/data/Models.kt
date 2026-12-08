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
    HOME("집", 1),
    WORK("직장", 3),
    MAIN("대표번호", 12);

    companion object {
        fun fromLabel(label: String?): ContactPhoneLabel =
            entries.firstOrNull { it.label == label } ?: MOBILE
    }
}

@Immutable
data class ContactItem(
    val id: String,
    val name: String,
    val phoneNumber: String,
    val normalizedNumber: String,
    val label: String = "휴대전화",
    val isFavorite: Boolean = false,
    val photoUri: String? = null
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
