package com.metrodialer.app

import com.metrodialer.app.data.CallLogItem
import com.metrodialer.app.data.CallLogType
import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.data.ContactPhoneLabel
import com.metrodialer.app.widget.MetroWidgetStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MetroWidgetLogicTest {

    @Test
    fun phoneTileSummary_emptyLogs_hasNoBackFlip() {
        val summary = MetroWidgetStore.buildPhoneTileSummary(emptyList(), nowMillis = 1_000_000L)
        assertEquals(0, summary.missedCount)
        assertFalse(summary.hasBackContent)
        assertEquals("최근 통화 없음", summary.backLine1)
    }

    @Test
    fun phoneTileSummary_prioritizesLatestMissedAndCapsAt99() {
        val now = 1_700_000_000_000L
        val logs = listOf(
            CallLogItem(
                id = "1",
                name = "김민수",
                phoneNumber = "010-1234-5678",
                type = CallLogType.OUTGOING,
                timestampMillis = now - 60_000L,
                durationSeconds = 42L,
                count = 1
            ),
            CallLogItem(
                id = "2",
                name = "이서연",
                phoneNumber = "010-9876-5432",
                type = CallLogType.MISSED,
                timestampMillis = now - 300_000L,
                durationSeconds = 0L,
                count = 60
            ),
            CallLogItem(
                id = "3",
                name = "박지훈",
                phoneNumber = "010-5555-7777",
                type = CallLogType.MISSED,
                timestampMillis = now - 600_000L,
                durationSeconds = 0L,
                count = 55
            )
        )

        val summary = MetroWidgetStore.buildPhoneTileSummary(logs, nowMillis = now)
        assertEquals(99, summary.missedCount)
        assertTrue(summary.hasBackContent)
        assertEquals("부재중 99건", summary.backLine1)
        assertEquals("이서연", summary.backLine2)
        assertTrue(summary.backLine3.isNotBlank())
    }

    @Test
    fun phoneTileSummary_noMissed_showsLatestIncomingOrOutgoing() {
        val now = 1_700_000_000_000L
        val logs = listOf(
            CallLogItem(
                id = "1",
                name = null,
                phoneNumber = "010-2222-3333",
                type = CallLogType.INCOMING,
                timestampMillis = now - 120_000L,
                durationSeconds = 18L,
                count = 1
            )
        )
        val summary = MetroWidgetStore.buildPhoneTileSummary(logs, nowMillis = now)
        assertEquals(0, summary.missedCount)
        assertTrue(summary.hasBackContent)
        assertEquals("최근 수신", summary.backLine1)
        assertEquals("010-2222-3333", summary.backLine2)
    }

    @Test
    fun contactTileSummary_noHistory_showsOneTapCallFallback() {
        val summary = MetroWidgetStore.buildContactTileSummary(
            contactName = "엄마",
            contactPhone = "01012345678",
            logs = emptyList(),
            nowMillis = 1_700_000_000_000L
        )
        assertEquals(0, summary.missedCount)
        assertTrue(summary.hasBackContent)
        assertEquals("원터치 발신", summary.backLine1)
        assertEquals("010-1234-5678", summary.backLine2)
        assertEquals("눌러서 바로 통화", summary.backLine3)
    }

    @Test
    fun contactTileSummary_matchesNormalizedDigitsAndCountsMissed() {
        val now = 1_700_000_000_000L
        val logs = listOf(
            CallLogItem(
                id = "10",
                name = "다른표기",
                phoneNumber = "010-4444-8888",
                type = CallLogType.MISSED,
                timestampMillis = now - 180_000L,
                durationSeconds = 0L,
                count = 3
            ),
            CallLogItem(
                id = "11",
                name = "다른사람",
                phoneNumber = "010-9999-0000",
                type = CallLogType.MISSED,
                timestampMillis = now - 60_000L,
                durationSeconds = 0L,
                count = 5
            )
        )
        val summary = MetroWidgetStore.buildContactTileSummary(
            contactName = "홍길동",
            contactPhone = "01044448888",
            logs = logs,
            nowMillis = now
        )
        assertEquals(3, summary.missedCount)
        assertEquals("부재중 3건", summary.backLine1)
        assertEquals("010-4444-8888", summary.backLine3)
    }

    @Test
    fun contactTileSummary_withDuration_displaysFormattedDuration() {
        val now = 1_700_000_000_000L
        val logs = listOf(
            CallLogItem(
                id = "20",
                name = "김대표",
                phoneNumber = "010-7777-1111",
                type = CallLogType.OUTGOING,
                timestampMillis = now - 240_000L,
                durationSeconds = 125L,
                count = 1
            )
        )
        val summary = MetroWidgetStore.buildContactTileSummary(
            contactName = "김대표",
            contactPhone = "010-7777-1111",
            logs = logs,
            nowMillis = now
        )
        assertEquals(0, summary.missedCount)
        assertEquals("최근 발신", summary.backLine1)
        assertEquals("통화 2분 5초", summary.backLine3)
    }

    @Test
    fun peopleTileSummary_emptyAndPopulatedPrioritizesFavorites() {
        val empty = MetroWidgetStore.buildPeopleTileSummary(emptyList())
        assertEquals(0, empty.missedCount)
        assertEquals("피플 허브", empty.backLine1)

        val contacts = listOf(
            ContactItem("10_01011112222", "김철수", "010-1111-2222", "01011112222", isFavorite = false),
            ContactItem("11_01033334444", "이서연", "010-3333-4444", "01033334444", isFavorite = true),
            ContactItem("12_01055556666", "박지훈", "010-5555-6666", "01055556666", isFavorite = true)
        )
        val summary = MetroWidgetStore.buildPeopleTileSummary(contacts)
        assertEquals(2, summary.missedCount)
        assertEquals("연락처 3명", summary.backLine1)
        assertEquals("즐겨찾기 2명", summary.backLine2)
        assertEquals("이서연, 박지훈, 김철수", summary.backLine3)
        assertEquals("11", contacts[1].systemContactId)
        assertEquals(ContactPhoneLabel.WORK, ContactPhoneLabel.fromLabel("직장"))
    }
}
