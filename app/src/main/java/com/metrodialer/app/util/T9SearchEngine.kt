package com.metrodialer.app.util

import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.data.T9MatchResult
import com.metrodialer.app.engine.MetroContactIndex
import com.metrodialer.app.engine.MetroT9IndexEngine

/**
 * Korean Choseong + English T9 Dialpad Search Engine & Windows Phone People Hub Jump List indexer.
 * Powered by [MetroT9IndexEngine] (flat-array Radix-10 inverted posting index + Top-K selection).
 */
object T9SearchEngine {

    val JUMP_LIST_KEYS: List<String> = listOf(
        "ㄱ", "ㄴ", "ㄷ", "ㄹ", "ㅁ", "ㅂ", "ㅅ", "ㅇ", "ㅈ", "ㅊ", "ㅋ", "ㅌ", "ㅍ", "ㅎ",
        "A", "B", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L", "M",
        "N", "O", "P", "Q", "R", "S", "T", "U", "V", "W", "X", "Y", "Z",
        "#"
    )

    @Volatile
    private var cachedIndex: MetroContactIndex? = null

    fun getOrBuildIndex(contacts: List<ContactItem>): MetroContactIndex {
        val existing = cachedIndex
        if (existing != null && existing.sourceRef === contacts) {
            return existing
        }
        val built = MetroT9IndexEngine.buildIndex(contacts)
        cachedIndex = built
        return built
    }

    fun extractChoseong(ch: Char): Char = MetroT9IndexEngine.extractChoseongFast(ch)

    fun extractChoseongString(text: String): String = MetroT9IndexEngine.extractChoseongStringFast(text)

    fun charToT9Digit(ch: Char): Char? {
        val d = MetroT9IndexEngine.charToT9DigitFast(ch)
        return if (d == '\u0000') null else d
    }

    fun nameToT9Digits(name: String): String = MetroT9IndexEngine.nameToT9DigitsFast(name)

    fun jumpListKey(name: String): String = MetroT9IndexEngine.jumpListKeyFast(name)

    fun searchByT9(contacts: List<ContactItem>, rawDigits: String, limit: Int = 20): List<T9MatchResult> {
        if (rawDigits.isEmpty() || contacts.isEmpty()) return emptyList()
        return getOrBuildIndex(contacts).searchByT9(rawDigits, limit)
    }

    fun filterContacts(contacts: List<ContactItem>, query: String): List<ContactItem> {
        if (query.isBlank() || contacts.isEmpty()) return contacts
        return getOrBuildIndex(contacts).filterContacts(query)
    }
}
