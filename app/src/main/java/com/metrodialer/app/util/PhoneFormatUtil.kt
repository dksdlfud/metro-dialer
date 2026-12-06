package com.metrodialer.app.util

import com.metrodialer.app.engine.MetroFastFormatter

/**
 * Korean phone number, call duration, call timer, and relative call-log time formatting.
 * Powered by [MetroFastFormatter] (zero-allocation stack CharArray & O(1) epoch Gregorian math).
 */
object PhoneFormatUtil {

    fun stripToDialable(input: String): String = MetroFastFormatter.stripToDialable(input)

    fun digitsOnly(input: String): String = MetroFastFormatter.digitsOnly(input)

    fun formatKoreanPhoneNumber(raw: String): String = MetroFastFormatter.formatKoreanPhoneNumber(raw)

    fun formatCallDuration(seconds: Long): String = MetroFastFormatter.formatCallDuration(seconds)

    fun formatCallTimer(seconds: Long): String = MetroFastFormatter.formatCallTimer(seconds)

    fun formatRelativeTime(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String =
        MetroFastFormatter.formatRelativeTime(timestampMillis, nowMillis)
}
