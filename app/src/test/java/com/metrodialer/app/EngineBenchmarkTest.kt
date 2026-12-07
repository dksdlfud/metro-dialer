package com.metrodialer.app

import androidx.compose.animation.core.CubicBezierEasing
import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.data.T9MatchResult
import com.metrodialer.app.engine.MetroFastFormatter
import com.metrodialer.app.engine.MetroT9IndexEngine
import com.metrodialer.app.ui.motion.MetroCurves
import com.metrodialer.app.util.PhoneFormatUtil
import com.metrodialer.app.util.T9SearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.exp
import kotlin.random.Random

/**
 * Head-to-head apples-to-apples performance benchmark comparing exact v1.3.0 legacy algorithms
 * vs the new MetroCore engine in the same JVM under identical JIT warmup and datasets.
 */
class EngineBenchmarkTest {

    // Exact v1.3.0 legacy reference implementations preserved for fair in-process comparison
    private object LegacyV130 {
        private val CHOSEONG_LIST = charArrayOf(
            'ㄱ', 'ㄲ', 'ㄴ', 'ㄷ', 'ㄸ', 'ㄹ', 'ㅁ', 'ㅂ', 'ㅃ',
            'ㅅ', 'ㅆ', 'ㅇ', 'ㅈ', 'ㅉ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ'
        )

        private fun extractChoseong(ch: Char): Char {
            if (ch in '\uAC00'..'\uD7A3') return CHOSEONG_LIST[(ch.code - 0xAC00) / (21 * 28)]
            return ch
        }

        private fun extractChoseongString(text: String): String {
            val sb = StringBuilder(text.length)
            for (ch in text) if (!ch.isWhitespace()) sb.append(extractChoseong(ch))
            return sb.toString()
        }

        private fun charToT9Digit(ch: Char): Char? {
            val base = extractChoseong(ch)
            return when (base.uppercaseChar()) {
                'ㄱ', 'ㄲ', 'ㅋ' -> '1'
                'ㄴ', 'A', 'B', 'C' -> '2'
                'ㄷ', 'ㄸ', 'ㅌ', 'D', 'E', 'F' -> '3'
                'ㄹ', 'G', 'H', 'I' -> '4'
                'ㅁ', 'J', 'K', 'L' -> '5'
                'ㅂ', 'ㅃ', 'ㅍ', 'M', 'N', 'O' -> '6'
                'ㅅ', 'ㅆ', 'P', 'Q', 'R', 'S' -> '7'
                'ㅇ', 'T', 'U', 'V' -> '8'
                'ㅈ', 'ㅉ', 'ㅊ', 'W', 'X', 'Y', 'Z' -> '9'
                'ㅎ' -> '0'
                in '0'..'9' -> base
                else -> null
            }
        }

        private fun nameToT9Digits(name: String): String {
            val sb = StringBuilder(name.length)
            for (ch in name) charToT9Digit(ch)?.let { sb.append(it) }
            return sb.toString()
        }

        fun searchByT9(contacts: List<ContactItem>, rawDigits: String): List<T9MatchResult> {
            val query = rawDigits.filter { it.isDigit() }
            if (query.isEmpty()) return emptyList()
            val results = mutableListOf<T9MatchResult>()
            for (contact in contacts) {
                val t9Name = nameToT9Digits(contact.name)
                val nameMatchIdx = t9Name.indexOf(query)
                val numberMatchIdx = contact.normalizedNumber.indexOf(query)
                when {
                    nameMatchIdx == 0 -> results.add(T9MatchResult(contact, false, 0 until query.length, 100 - contact.name.length))
                    nameMatchIdx > 0 -> results.add(T9MatchResult(contact, false, nameMatchIdx until (nameMatchIdx + query.length), 70 - nameMatchIdx))
                    numberMatchIdx >= 0 -> results.add(T9MatchResult(contact, true, numberMatchIdx until (numberMatchIdx + query.length), if (numberMatchIdx == 0) 60 else 40))
                }
            }
            return results.sortedWith(
                compareByDescending<T9MatchResult> { it.score }
                    .thenByDescending { it.contact.isFavorite }
                    .thenBy { it.contact.name }
            )
        }

        fun filterContacts(contacts: List<ContactItem>, query: String): List<ContactItem> {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return contacts
            val lower = trimmed.lowercase()
            val queryDigits = trimmed.filter { it.isDigit() }
            return contacts.filter { contact ->
                contact.name.lowercase().contains(lower) ||
                    extractChoseongString(contact.name).contains(trimmed) ||
                    (queryDigits.isNotEmpty() && contact.normalizedNumber.contains(queryDigits))
            }
        }

        fun formatKoreanPhoneNumber(raw: String): String {
            if (raw.isEmpty()) return ""
            val sb = StringBuilder()
            raw.forEachIndexed { idx, ch ->
                when {
                    ch.isDigit() || ch == '*' || ch == '#' -> sb.append(ch)
                    ch == '+' && idx == 0 -> sb.append(ch)
                }
            }
            val cleaned = sb.toString()
            if (cleaned.contains('*') || cleaned.contains('#')) return cleaned
            if (cleaned.startsWith("+82")) {
                val rest = cleaned.removePrefix("+82")
                if (rest.isEmpty()) return "+82"
                val formattedRest = when {
                    rest.startsWith("10") && rest.length <= 6 -> "${rest.take(2)}-${rest.drop(2)}"
                    rest.startsWith("10") && rest.length <= 10 -> "${rest.take(2)}-${rest.substring(2, 6)}-${rest.drop(6)}"
                    else -> rest
                }
                return "+82 $formattedRest"
            }
            if (cleaned.startsWith("+")) return cleaned
            val len = cleaned.length
            if (cleaned.startsWith("02")) {
                return when {
                    len <= 2 -> cleaned
                    len <= 5 -> "${cleaned.substring(0, 2)}-${cleaned.substring(2)}"
                    len <= 9 -> "${cleaned.substring(0, 2)}-${cleaned.substring(2, len - 4)}-${cleaned.substring(len - 4)}"
                    len == 10 -> "${cleaned.substring(0, 2)}-${cleaned.substring(2, 6)}-${cleaned.substring(6)}"
                    else -> cleaned
                }
            }
            if (cleaned.startsWith("15") || cleaned.startsWith("16") || cleaned.startsWith("18")) {
                return if (len <= 4) cleaned else if (len <= 8) "${cleaned.substring(0, 4)}-${cleaned.substring(4)}" else cleaned
            }
            if (cleaned.startsWith("0")) {
                return when {
                    len <= 3 -> cleaned
                    len <= 6 -> "${cleaned.substring(0, 3)}-${cleaned.substring(3)}"
                    len <= 10 -> "${cleaned.substring(0, 3)}-${cleaned.substring(3, 6)}-${cleaned.substring(6)}"
                    len == 11 -> "${cleaned.substring(0, 3)}-${cleaned.substring(3, 7)}-${cleaned.substring(7)}"
                    else -> cleaned
                }
            }
            return if (len <= 4) cleaned else if (len <= 8) "${cleaned.substring(0, len - 4)}-${cleaned.substring(len - 4)}" else cleaned
        }

        fun formatRelativeTime(timestampMillis: Long, nowMillis: Long): String {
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

        private val expDenom = exp(6.0) - 1.0
        fun expEaseOut6(fraction: Float): Float {
            if (fraction <= 0f) return 0f
            if (fraction >= 1f) return 1f
            return (1.0 - (exp(6.0 * (1.0 - fraction)) - 1.0) / expDenom).toFloat()
        }
    }

    companion object {
        private val SURNAMES = arrayOf("김", "이", "박", "최", "정", "강", "조", "윤", "장", "임", "한", "오", "서", "신", "권", "황", "안", "송", "전", "홍")
        private val GIVEN1 = arrayOf("민", "서", "도", "하", "지", "예", "수", "유", "현", "태", "준", "시", "은", "다", "건", "우", "채", "윤", "주", "성")
        private val GIVEN2 = arrayOf("수", "연", "윤", "은", "훈", "우", "빈", "아", "진", "호", "영", "림", "원", "혁", "솔", "희", "재", "겸", "민", "경")
        private val ENG_FIRST = arrayOf("Alex", "Chris", "David", "Emma", "Grace", "Hannah", "James", "Kevin", "Lucas", "Mia", "Noah", "Olivia")
        private val ENG_LAST = arrayOf("Carter", "Kim", "Park", "Miller", "Wilson", "Taylor", "Anderson", "Thomas", "Moore", "Martin")

        fun generateContacts(count: Int): List<ContactItem> {
            val rnd = Random(42)
            return List(count) { i ->
                val name = if (i % 5 == 0) {
                    "${ENG_FIRST[rnd.nextInt(ENG_FIRST.size)]} ${ENG_LAST[rnd.nextInt(ENG_LAST.size)]}"
                } else {
                    "${SURNAMES[rnd.nextInt(SURNAMES.size)]}${GIVEN1[rnd.nextInt(GIVEN1.size)]}${GIVEN2[rnd.nextInt(GIVEN2.size)]}"
                }
                val mid = 1000 + rnd.nextInt(9000)
                val last = 1000 + rnd.nextInt(9000)
                val normalized = "010$mid$last"
                ContactItem(
                    id = "c_$i",
                    name = name,
                    phoneNumber = "010-$mid-$last",
                    normalizedNumber = normalized,
                    label = if (i % 4 == 0) "직장" else "휴대전화",
                    isFavorite = i < 20
                )
            }
        }
    }

    @Test
    fun verifyExactParityAndBenchmarkHeadToHead() {
        val contacts = generateContacts(3000)
        val t9Queries = arrayOf("1", "15", "157", "884", "670", "010", "0103", "253", "546", "782")
        val textQueries = arrayOf("ㄱ", "ㄱㅁ", "ㄱㅁㅅ", "김민", "박", "010", "alex", "ㅇㅅ", "ㅈㅎ", "99")
        val phoneSamples = arrayOf("01012345678", "025428100", "0212345678", "15883366", "+821098765432", "0312345678", "07012345678", "*23#")
        val now = 1796550000000L
        val timestamps = LongArray(200) { i -> now - (i * 37L * 60_000L) - 400_000L }

        // 1. Verify exact parity between legacy v1.3.0 and MetroCore
        val idxStart = System.nanoTime()
        val index = MetroT9IndexEngine.buildIndex(contacts)
        val idxBuildMs = (System.nanoTime() - idxStart) / 1_000_000.0

        for (q in t9Queries) {
            val expectedTop5 = LegacyV130.searchByT9(contacts, q).take(5).map { it.contact.id }
            val actualTop5 = index.searchByT9(q, limit = 6).take(5).map { it.contact.id }
            assertEquals("T9 Top-5 mismatch for query=$q", expectedTop5, actualTop5)
        }
        for (q in textQueries) {
            val expected = LegacyV130.filterContacts(contacts, q).map { it.id }
            val actual = index.filterContacts(q).map { it.id }
            assertEquals("Filter mismatch for query=$q", expected, actual)
        }
        for (p in phoneSamples) {
            assertEquals("Phone format mismatch for $p", LegacyV130.formatKoreanPhoneNumber(p), MetroFastFormatter.formatKoreanPhoneNumber(p))
        }
        for (ts in timestamps) {
            assertEquals("Relative time mismatch for $ts", LegacyV130.formatRelativeTime(ts, now), MetroFastFormatter.formatRelativeTime(ts, now))
        }

        // 2. JIT Warmup for both engines
        repeat(40) { i ->
            LegacyV130.searchByT9(contacts, t9Queries[i % t9Queries.size])
            index.searchByT9(t9Queries[i % t9Queries.size], limit = 6)
            LegacyV130.filterContacts(contacts, textQueries[i % textQueries.size])
            index.filterContacts(textQueries[i % textQueries.size])
        }
        repeat(2000) { i ->
            LegacyV130.formatKoreanPhoneNumber(phoneSamples[i % phoneSamples.size])
            PhoneFormatUtil.formatKoreanPhoneNumber(phoneSamples[i % phoneSamples.size])
            LegacyV130.formatRelativeTime(timestamps[i % timestamps.size], now)
            PhoneFormatUtil.formatRelativeTime(timestamps[i % timestamps.size], now)
            LegacyV130.expEaseOut6((i % 100) / 100f)
            MetroCurves.EASE_OUT_6.transform((i % 100) / 100f)
        }

        var sink = 0.0

        // Benchmark 1: T9 Keypad Search (200 queries x 3,000 contacts)
        val oldT9Start = System.nanoTime()
        repeat(200) { i -> sink += LegacyV130.searchByT9(contacts, t9Queries[i % t9Queries.size]).size }
        val oldT9Ms = (System.nanoTime() - oldT9Start) / 1_000_000.0

        val newT9Start = System.nanoTime()
        repeat(200) { i -> sink += index.searchByT9(t9Queries[i % t9Queries.size], limit = 6).size }
        val newT9Ms = (System.nanoTime() - newT9Start) / 1_000_000.0

        // Benchmark 2: Contact Choseong/Text Filter (200 queries x 3,000 contacts)
        val oldFiltStart = System.nanoTime()
        repeat(200) { i -> sink += LegacyV130.filterContacts(contacts, textQueries[i % textQueries.size]).size }
        val oldFiltMs = (System.nanoTime() - oldFiltStart) / 1_000_000.0

        val newFiltStart = System.nanoTime()
        repeat(200) { i -> sink += index.filterContacts(textQueries[i % textQueries.size]).size }
        val newFiltMs = (System.nanoTime() - newFiltStart) / 1_000_000.0

        // Benchmark 3: Call Log Relative Time Formatting (20,000 rows)
        val oldTimeStart = System.nanoTime()
        repeat(20_000) { i -> sink += LegacyV130.formatRelativeTime(timestamps[i % timestamps.size], now).length }
        val oldTimeMs = (System.nanoTime() - oldTimeStart) / 1_000_000.0

        val newTimeStart = System.nanoTime()
        repeat(20_000) { i -> sink += PhoneFormatUtil.formatRelativeTime(timestamps[i % timestamps.size], now).length }
        val newTimeMs = (System.nanoTime() - newTimeStart) / 1_000_000.0

        // Benchmark 4: Korean Phone Formatting (100,000 calls)
        val oldPhoneStart = System.nanoTime()
        repeat(100_000) { i -> sink += LegacyV130.formatKoreanPhoneNumber(phoneSamples[i % phoneSamples.size]).length }
        val oldPhoneMs = (System.nanoTime() - oldPhoneStart) / 1_000_000.0

        val newPhoneStart = System.nanoTime()
        repeat(100_000) { i -> sink += PhoneFormatUtil.formatKoreanPhoneNumber(phoneSamples[i % phoneSamples.size]).length }
        val newPhoneMs = (System.nanoTime() - newPhoneStart) / 1_000_000.0

        // Benchmark 5: WP8 Motion Curve Easing (2,000,000 frame evaluations)
        val oldEaseStart = System.nanoTime()
        repeat(2_000_000) { i -> sink += LegacyV130.expEaseOut6((i and 1023) / 1023f) }
        val oldEaseMs = (System.nanoTime() - oldEaseStart) / 1_000_000.0

        val newEaseStart = System.nanoTime()
        repeat(2_000_000) { i -> sink += MetroCurves.EASE_OUT_6.transform((i and 1023) / 1023f) }
        val newEaseMs = (System.nanoTime() - newEaseStart) / 1_000_000.0

        // Benchmark 6: 185Hz CubicBezier FlySpline (2,000,000 evaluations: Compose CubicBezierEasing vs 1024-LUT)
        val legacyBezier = CubicBezierEasing(0.1f, 0.9f, 0.2f, 1.0f)
        repeat(4000) { i ->
            legacyBezier.transform((i and 1023) / 1023f)
            MetroCurves.FLY_SPLINE.transform((i and 1023) / 1023f)
        }
        val oldBezierStart = System.nanoTime()
        repeat(2_000_000) { i -> sink += legacyBezier.transform((i and 1023) / 1023f) }
        val oldBezierMs = (System.nanoTime() - oldBezierStart) / 1_000_000.0

        val newBezierStart = System.nanoTime()
        repeat(2_000_000) { i -> sink += MetroCurves.FLY_SPLINE.transform((i and 1023) / 1023f) }
        val newBezierMs = (System.nanoTime() - newBezierStart) / 1_000_000.0

        println("================ METROCORE 185HZ HEAD-TO-HEAD BENCHMARK ================")
        println(String.format("Index Build (one-time, 3,000 contacts): %.2f ms", idxBuildMs))
        println(String.format("1. T9 Search (200x3k)   : v1.3.0 = %7.2f ms | MetroCore = %6.2f ms | Speedup = %6.1fx", oldT9Ms, newT9Ms, oldT9Ms / newT9Ms))
        println(String.format("2. Contact Filter(200x3k): v1.3.0 = %7.2f ms | MetroCore = %6.2f ms | Speedup = %6.1fx", oldFiltMs, newFiltMs, oldFiltMs / newFiltMs))
        println(String.format("3. Relative Time (20k)  : v1.3.0 = %7.2f ms | MetroCore = %6.2f ms | Speedup = %6.1fx", oldTimeMs, newTimeMs, oldTimeMs / newTimeMs))
        println(String.format("4. Phone Format (100k)  : v1.3.0 = %7.2f ms | MetroCore = %6.2f ms | Speedup = %6.1fx", oldPhoneMs, newPhoneMs, oldPhoneMs / newPhoneMs))
        println(String.format("5. Exp EaseOut6 (2M)    : v1.3.0 = %7.2f ms | 1024-LUT  = %6.2f ms | Speedup = %6.1fx", oldEaseMs, newEaseMs, oldEaseMs / newEaseMs))
        println(String.format("6. FlySpline Bezier (2M): Bezier = %7.2f ms | 1024-LUT  = %6.2f ms | Speedup = %6.1fx", oldBezierMs, newBezierMs, oldBezierMs / newBezierMs))
        println("sink=$sink")
        assertTrue(newT9Ms < oldT9Ms)
        assertTrue(newFiltMs < oldFiltMs)
        assertTrue(newTimeMs < oldTimeMs)
        assertTrue(newPhoneMs < oldPhoneMs)
        assertTrue(newBezierMs < oldBezierMs)
    }
}
