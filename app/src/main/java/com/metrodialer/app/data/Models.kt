package com.metrodialer.app.data

enum class CallLogType {
    INCOMING,
    OUTGOING,
    MISSED,
    REJECTED
}

data class ContactItem(
    val id: String,
    val name: String,
    val phoneNumber: String,
    val normalizedNumber: String,
    val label: String = "휴대전화",
    val isFavorite: Boolean = false
)

data class CallLogItem(
    val id: String,
    val name: String?,
    val phoneNumber: String,
    val type: CallLogType,
    val timestampMillis: Long,
    val durationSeconds: Long,
    val count: Int = 1
)

data class T9MatchResult(
    val contact: ContactItem,
    val matchedByNumber: Boolean,
    val matchedIndices: IntRange = IntRange.EMPTY,
    val score: Int
)

data class SpeedDialSlot(
    val slotNumber: Int, // 1..9
    val contact: ContactItem?
)
