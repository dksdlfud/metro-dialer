package com.metrodialer.app

import com.metrodialer.app.data.ContactDetailInfo
import com.metrodialer.app.data.ContactEmailEntry
import com.metrodialer.app.data.ContactEmailLabel
import com.metrodialer.app.data.ContactPhoneEntry
import com.metrodialer.app.data.ContactPhoneLabel
import com.metrodialer.app.data.ContactSortMode
import com.metrodialer.app.data.PeopleProRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PeopleProTest {

    @Test
    fun sortMode_cyclesThroughAllFourModes() {
        assertEquals(ContactSortMode.RECENT_CALL, ContactSortMode.NAME.next())
        assertEquals(ContactSortMode.MOST_CALLED, ContactSortMode.RECENT_CALL.next())
        assertEquals(ContactSortMode.COMPANY, ContactSortMode.MOST_CALLED.next())
        assertEquals(ContactSortMode.NAME, ContactSortMode.COMPANY.next())
    }

    @Test
    fun buildVCardText_exportsFullSchemaCleanly() {
        val detail = ContactDetailInfo(
            systemContactId = "42",
            name = "김서연",
            phones = listOf(
                ContactPhoneEntry("010-2345-6789", ContactPhoneLabel.MOBILE, true),
                ContactPhoneEntry("02-555-1234", ContactPhoneLabel.WORK, false)
            ),
            emails = listOf(
                ContactEmailEntry("seoyeon@metro.kr", ContactEmailLabel.WORK)
            ),
            company = "메트로랩",
            department = "디자인팀",
            jobTitle = "수석 디자이너",
            address = "서울특별시 강남구",
            website = "https://metro.kr",
            birthday = "1994-05-12",
            note = "WP8 프로젝트 파트너"
        )
        val vcard = PeopleProRepository.buildVCardText(detail)
        assertTrue(vcard.contains("BEGIN:VCARD"))
        assertTrue(vcard.contains("VERSION:3.0"))
        assertTrue(vcard.contains("FN:김서연"))
        assertTrue(vcard.contains("TEL;TYPE=CELL:010-2345-6789"))
        assertTrue(vcard.contains("TEL;TYPE=WORK:02-555-1234"))
        assertTrue(vcard.contains("EMAIL;TYPE=WORK:seoyeon@metro.kr"))
        assertTrue(vcard.contains("ORG:메트로랩;디자인팀"))
        assertTrue(vcard.contains("TITLE:수석 디자이너"))
        assertTrue(vcard.contains("BDAY:1994-05-12"))
        assertTrue(vcard.contains("END:VCARD"))
    }
}
