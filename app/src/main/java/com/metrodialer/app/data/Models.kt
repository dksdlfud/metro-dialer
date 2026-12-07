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
    val isFavorite: Boolean = false,
    val photoUri: String? = null
)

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

@Immutable
data class DialerSettings(
    val dtmfSoundEnabled: Boolean = true,
    val hapticEnabled: Boolean = true,
    val vibrateOnConnect: Boolean = true,
    val swipeUpToAnswer: Boolean = true,
    val groupConsecutiveLogs: Boolean = true,
    val highRefreshRateEnabled: Boolean = true
)

@Immutable
data class BlockedNumberItem(
    val id: String,
    val number: String,
    val formattedNumber: String
)
