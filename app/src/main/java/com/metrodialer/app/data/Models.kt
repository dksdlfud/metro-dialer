package com.metrodialer.app.data

import androidx.compose.runtime.Immutable

enum class CallLogType {
    INCOMING,
    OUTGOING,
    MISSED,
    REJECTED
}

@Immutable
data class ContactItem(
    val id: String,
    val name: String,
    val phoneNumber: String,
    val normalizedNumber: String,
    val label: String = "휴대전화",
    val isFavorite: Boolean = false
)

@Immutable
data class CallLogItem(
    val id: String,
    val name: String?,
    val phoneNumber: String,
    val type: CallLogType,
    val timestampMillis: Long,
    val durationSeconds: Long,
    val count: Int = 1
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
