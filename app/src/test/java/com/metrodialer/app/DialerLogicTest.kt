package com.metrodialer.app

import com.metrodialer.app.data.CallLogItem
import com.metrodialer.app.data.CallLogType
import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.data.DialerRepository
import com.metrodialer.app.util.PhoneFormatUtil
import com.metrodialer.app.util.T9SearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DialerLogicTest {

    private val contacts = listOf(
        ContactItem("1", "김민수", "010-3829-1140", "01038291140"),
        ContactItem("2", "이유림", "010-1004-8181", "01010048181"),
        ContactItem("3", "Alex Carter", "010-9801-4420", "01098014420"),
        ContactItem("4", "Lumia Service", "1588-3366", "15883366")
    )

    @Test
    fun formatKoreanMobileAndSeoulNumbers() {
        assertEquals("010-1234-5678", PhoneFormatUtil.formatKoreanPhoneNumber("01012345678"))
        assertEquals("02-542-8100", PhoneFormatUtil.formatKoreanPhoneNumber("025428100"))
        assertEquals("02-1234-5678", PhoneFormatUtil.formatKoreanPhoneNumber("0212345678"))
        assertEquals("1588-3366", PhoneFormatUtil.formatKoreanPhoneNumber("15883366"))
        assertEquals("+82 10-1234-5678", PhoneFormatUtil.formatKoreanPhoneNumber("+821012345678"))
        assertEquals("*23#", PhoneFormatUtil.formatKoreanPhoneNumber("*23#"))
    }

    @Test
    fun t9SearchMatchesKoreanChoseong() {
        // 김(ㄱ=1) 민(ㅁ=5) 수(ㅅ=7) -> "157"
        val matches = T9SearchEngine.searchByT9(contacts, "157")
        assertTrue(matches.isNotEmpty())
        assertEquals("김민수", matches.first().contact.name)

        // 이(ㅇ=8) 유(ㅇ=8) 림(ㄹ=4) -> "884"
        val leeMatches = T9SearchEngine.searchByT9(contacts, "884")
        assertTrue(leeMatches.isNotEmpty())
        assertEquals("이유림", leeMatches.first().contact.name)
    }

    @Test
    fun t9SearchMatchesEnglishAndPhoneDigits() {
        // A(2) l(5) e(3) x(9) -> "2539"
        val engMatches = T9SearchEngine.searchByT9(contacts, "2539")
        assertTrue(engMatches.isNotEmpty())
        assertEquals("Alex Carter", engMatches.first().contact.name)

        // Phone substring match
        val numMatches = T9SearchEngine.searchByT9(contacts, "1588")
        assertTrue(numMatches.isNotEmpty())
        assertEquals("Lumia Service", numMatches.first().contact.name)
    }

    @Test
    fun jumpListKeyGroupsKoreanAndLatinProperly() {
        assertEquals("ㄱ", T9SearchEngine.jumpListKey("김민수"))
        assertEquals("ㄱ", T9SearchEngine.jumpListKey("까치"))
        assertEquals("ㅇ", T9SearchEngine.jumpListKey("이유림"))
        assertEquals("A", T9SearchEngine.jumpListKey("Alex Carter"))
        assertEquals("#", T9SearchEngine.jumpListKey("114 안내"))
    }

    @Test
    fun consecutiveCallLogsGroupSameNumberAndTypeOnly() {
        val raw = listOf(
            CallLogItem("10", "김민수", "010-3829-1140", CallLogType.MISSED, 3000L, 0L, 1, listOf("10")),
            CallLogItem("9", "김민수", "01038291140", CallLogType.MISSED, 2000L, 0L, 1, listOf("9")),
            CallLogItem("8", "김민수", "010-3829-1140", CallLogType.MISSED, 1500L, 0L, 1, listOf("8")),
            CallLogItem("7", "김민수", "010-3829-1140", CallLogType.INCOMING, 1200L, 42L, 1, listOf("7")),
            CallLogItem("6", "이유림", "010-1004-8181", CallLogType.MISSED, 1000L, 0L, 1, listOf("6")),
            CallLogItem("5", "김민수", "010-3829-1140", CallLogType.MISSED, 500L, 0L, 1, listOf("5"))
        )

        val grouped = DialerRepository.groupConsecutiveCallLogs(raw)
        assertEquals(4, grouped.size)

        // First 3 consecutive missed calls from 김민수 merge into count = 3 with all 3 IDs preserved
        assertEquals(3, grouped[0].count)
        assertEquals(listOf("10", "9", "8"), grouped[0].logIds)
        assertEquals(3000L, grouped[0].timestampMillis)

        // Different type (INCOMING) stays separate
        assertEquals(1, grouped[1].count)
        assertEquals(CallLogType.INCOMING, grouped[1].type)

        // Intervening caller stays separate, and earlier missed call from 김민수 stays separate
        assertEquals("이유림", grouped[2].name)
        assertEquals("5", grouped[3].id)
        assertEquals(1, grouped[3].count)
    }
}
