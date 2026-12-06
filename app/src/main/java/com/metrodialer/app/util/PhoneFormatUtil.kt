package com.metrodialer.app.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object PhoneFormatUtil {

    fun stripToDialable(input: String): String {
        val sb = StringBuilder()
        input.forEachIndexed { idx, ch ->
            when {
                ch.isDigit() || ch == '*' || ch == '#' -> sb.append(ch)
                ch == '+' && idx == 0 -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun digitsOnly(input: String): String = input.filter { it.isDigit() }

    /**
     * Formats Korean mobile, Seoul (02), regional (0xx), representative (15xx/16xx/18xx),
     * and +82 international numbers cleanly in real time.
     */
    fun formatKoreanPhoneNumber(raw: String): String {
        if (raw.isEmpty()) return ""
        val cleaned = stripToDialable(raw)
        if (cleaned.contains('*') || cleaned.contains('#')) return cleaned

        if (cleaned.startsWith("+82")) {
            val rest = cleaned.removePrefix("+82")
            if (rest.isEmpty()) return "+82"
            val formattedRest = when {
                rest.startsWith("10") && rest.length <= 6 ->
                    "${rest.take(2)}-${rest.drop(2)}"
                rest.startsWith("10") && rest.length <= 10 ->
                    "${rest.take(2)}-${rest.substring(2, 6)}-${rest.drop(6)}"
                else -> rest
            }
            return "+82 $formattedRest"
        }

        if (cleaned.startsWith("+")) return cleaned

        val d = cleaned
        val len = d.length

        // Seoul area code: 02
        if (d.startsWith("02")) {
            return when {
                len <= 2 -> d
                len <= 5 -> "${d.substring(0, 2)}-${d.substring(2)}"
                len <= 9 -> "${d.substring(0, 2)}-${d.substring(2, len - 4)}-${d.substring(len - 4)}"
                len == 10 -> "${d.substring(0, 2)}-${d.substring(2, 6)}-${d.substring(6)}"
                else -> d
            }
        }

        // Representative business numbers: 15xx, 16xx, 18xx
        if (d.startsWith("15") || d.startsWith("16") || d.startsWith("18")) {
            return when {
                len <= 4 -> d
                len <= 8 -> "${d.substring(0, 4)}-${d.substring(4)}"
                else -> d
            }
        }

        // Mobile (010, 011, ...) and regional/VoIP (031..070)
        if (d.startsWith("0")) {
            return when {
                len <= 3 -> d
                len <= 6 -> "${d.substring(0, 3)}-${d.substring(3)}"
                len <= 10 -> "${d.substring(0, 3)}-${d.substring(3, 6)}-${d.substring(6)}"
                len == 11 -> "${d.substring(0, 3)}-${d.substring(3, 7)}-${d.substring(7)}"
                else -> d
            }
        }

        // Short local numbers
        return when {
            len <= 4 -> d
            len <= 8 -> "${d.substring(0, len - 4)}-${d.substring(len - 4)}"
            else -> d
        }
    }

    fun formatCallDuration(seconds: Long): String {
        if (seconds <= 0L) return "0초"
        val hrs = seconds / 3600
        val mins = (seconds % 3600) / 60
        val secs = seconds % 60
        return when {
            hrs > 0 -> "${hrs}시간 ${mins}분 ${secs}초"
            mins > 0 -> "${mins}분 ${secs}초"
            else -> "${secs}초"
        }
    }

    fun formatCallTimer(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val hrs = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (hrs > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun formatRelativeTime(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diff = (nowMillis - timestampMillis).coerceAtLeast(0L)
        val minutes = diff / 60_000L
        val hours = diff / 3_600_000L

        if (minutes < 1) return "방금 전"
        if (minutes < 60) return "${minutes}분 전"
        if (hours < 6) return "${hours}시간 전"

        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val targetCal = Calendar.getInstance().apply { timeInMillis = timestampMillis }

        val timeFmt = SimpleDateFormat("a h:mm", Locale.KOREA)
        val sameYear = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR)
        val dayDiff = nowCal.get(Calendar.DAY_OF_YEAR) - targetCal.get(Calendar.DAY_OF_YEAR)

        return when {
            sameYear && dayDiff == 0 -> "오늘 ${timeFmt.format(Date(timestampMillis))}"
            sameYear && dayDiff == 1 -> "어제 ${timeFmt.format(Date(timestampMillis))}"
            sameYear -> SimpleDateFormat("M월 d일", Locale.KOREA).format(Date(timestampMillis))
            else -> SimpleDateFormat("yyyy.M.d", Locale.KOREA).format(Date(timestampMillis))
        }
    }
}
