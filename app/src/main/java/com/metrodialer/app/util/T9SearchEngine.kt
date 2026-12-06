package com.metrodialer.app.util

import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.data.T9MatchResult

/**
 * Korean Choseong + English T9 Dialpad Search Engine & Windows Phone People Hub Jump List indexer.
 *
 * Standard Korean + English T9 keypad mapping:
 * 1: ㄱ ㅋ (ㄲ)
 * 2: ㄴ | A B C
 * 3: ㄷ ㅌ (ㄸ) | D E F
 * 4: ㄹ | G H I
 * 5: ㅁ | J K L
 * 6: ㅂ ㅍ (ㅃ) | M N O
 * 7: ㅅ (ㅆ) | P Q R S
 * 8: ㅇ | T U V
 * 9: ㅈ ㅊ (ㅉ) | W X Y Z
 * 0: ㅎ | +
 */
object T9SearchEngine {

    private val CHOSEONG_LIST = charArrayOf(
        'ㄱ', 'ㄲ', 'ㄴ', 'ㄷ', 'ㄸ', 'ㄹ', 'ㅁ', 'ㅂ', 'ㅃ',
        'ㅅ', 'ㅆ', 'ㅇ', 'ㅈ', 'ㅉ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ'
    )

    val JUMP_LIST_KEYS: List<String> = listOf(
        "ㄱ", "ㄴ", "ㄷ", "ㄹ", "ㅁ", "ㅂ", "ㅅ", "ㅇ", "ㅈ", "ㅊ", "ㅋ", "ㅌ", "ㅍ", "ㅎ",
        "A", "B", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L", "M",
        "N", "O", "P", "Q", "R", "S", "T", "U", "V", "W", "X", "Y", "Z",
        "#"
    )

    fun extractChoseong(ch: Char): Char {
        if (ch in '\uAC00'..'\uD7A3') {
            val index = (ch.code - 0xAC00) / (21 * 28)
            return CHOSEONG_LIST[index]
        }
        return ch
    }

    fun extractChoseongString(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (!ch.isWhitespace()) {
                sb.append(extractChoseong(ch))
            }
        }
        return sb.toString()
    }

    fun charToT9Digit(ch: Char): Char? {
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

    fun nameToT9Digits(name: String): String {
        val sb = StringBuilder(name.length)
        for (ch in name) {
            charToT9Digit(ch)?.let { sb.append(it) }
        }
        return sb.toString()
    }

    /**
     * Returns the Windows Phone People Hub Jump List group key (ㄱ..ㅎ, A..Z, or #).
     */
    fun jumpListKey(name: String): String {
        val first = name.trim().firstOrNull() ?: return "#"
        val cho = extractChoseong(first)
        return when (cho) {
            'ㄱ', 'ㄲ' -> "ㄱ"
            'ㄴ' -> "ㄴ"
            'ㄷ', 'ㄸ' -> "ㄷ"
            'ㄹ' -> "ㄹ"
            'ㅁ' -> "ㅁ"
            'ㅂ', 'ㅃ' -> "ㅂ"
            'ㅅ', 'ㅆ' -> "ㅅ"
            'ㅇ' -> "ㅇ"
            'ㅈ', 'ㅉ' -> "ㅈ"
            'ㅊ' -> "ㅊ"
            'ㅋ' -> "ㅋ"
            'ㅌ' -> "ㅌ"
            'ㅍ' -> "ㅍ"
            'ㅎ' -> "ㅎ"
            in 'a'..'z', in 'A'..'Z' -> cho.uppercaseChar().toString()
            else -> "#"
        }
    }

    /**
     * T9 keypad search: matches contacts by T9 name (Korean Choseong & English) or phone digits.
     */
    fun searchByT9(contacts: List<ContactItem>, rawDigits: String): List<T9MatchResult> {
        val query = rawDigits.filter { it.isDigit() }
        if (query.isEmpty()) return emptyList()

        val results = mutableListOf<T9MatchResult>()
        for (contact in contacts) {
            val t9Name = nameToT9Digits(contact.name)
            val nameMatchIdx = t9Name.indexOf(query)
            val numberMatchIdx = contact.normalizedNumber.indexOf(query)

            when {
                nameMatchIdx == 0 -> results.add(
                    T9MatchResult(
                        contact = contact,
                        matchedByNumber = false,
                        matchedIndices = 0 until query.length,
                        score = 100 - contact.name.length
                    )
                )
                nameMatchIdx > 0 -> results.add(
                    T9MatchResult(
                        contact = contact,
                        matchedByNumber = false,
                        matchedIndices = nameMatchIdx until (nameMatchIdx + query.length),
                        score = 70 - nameMatchIdx
                    )
                )
                numberMatchIdx >= 0 -> results.add(
                    T9MatchResult(
                        contact = contact,
                        matchedByNumber = true,
                        matchedIndices = numberMatchIdx until (numberMatchIdx + query.length),
                        score = if (numberMatchIdx == 0) 60 else 40
                    )
                )
            }
        }
        return results.sortedWith(
            compareByDescending<T9MatchResult> { it.score }
                .thenByDescending { it.contact.isFavorite }
                .thenBy { it.contact.name }
        )
    }

    /**
     * Free-text search for Contacts screen (supports full name, Hangul Choseong like "ㄱㅁㅅ", or phone digits).
     */
    fun filterContacts(contacts: List<ContactItem>, query: String): List<ContactItem> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return contacts
        val lower = trimmed.lowercase()
        val queryDigits = PhoneFormatUtil.digitsOnly(trimmed)

        return contacts.filter { contact ->
            contact.name.lowercase().contains(lower) ||
                extractChoseongString(contact.name).contains(trimmed) ||
                (queryDigits.isNotEmpty() && contact.normalizedNumber.contains(queryDigits))
        }
    }
}
