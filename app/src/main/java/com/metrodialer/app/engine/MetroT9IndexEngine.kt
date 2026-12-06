package com.metrodialer.app.engine

import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.data.T9MatchResult

/**
 * MetroCore High-Speed Search & Split Inverted Radix-10 T9 Index Engine.
 *
 * Architecture:
 * - Branchless 128-entry ASCII LUT + 19-entry Hangul Choseong LUT
 * - Split inverted posting lists: `namePost` (tiny, ~3 chars/contact) vs `phonePost`
 *   - Scans `namePost` first; if Top-K is filled with scores > 60, skips `phonePost` completely!
 * - Choseong 1st-consonant posting table (`choPost[19]`) so queries like "ㄱㅁㅅ" scan only ~5% of contacts
 * - Bounded Top-K insertion buffer (zero full O(M log M) sort and zero Comparator allocations)
 * - Zero per-contact String/StringBuilder allocations on interactive keystrokes.
 */
object MetroT9IndexEngine {

    private val CHOSEONG_CHARS = charArrayOf(
        'ㄱ', 'ㄲ', 'ㄴ', 'ㄷ', 'ㄸ', 'ㄹ', 'ㅁ', 'ㅂ', 'ㅃ',
        'ㅅ', 'ㅆ', 'ㅇ', 'ㅈ', 'ㅉ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ'
    )

    private val CHOSEONG_TO_T9 = charArrayOf(
        '1', '1', '2', '3', '3', '4', '5', '6', '6',
        '7', '7', '8', '9', '9', '9', '1', '3', '6', '0'
    )

    private val JAMO_TO_T9 = CharArray(30) { '\u0000' }.apply {
        val map = mapOf(
            'ㄱ' to '1', 'ㄲ' to '1', 'ㅋ' to '1',
            'ㄴ' to '2',
            'ㄷ' to '3', 'ㄸ' to '3', 'ㅌ' to '3',
            'ㄹ' to '4',
            'ㅁ' to '5',
            'ㅂ' to '6', 'ㅃ' to '6', 'ㅍ' to '6',
            'ㅅ' to '7', 'ㅆ' to '7',
            'ㅇ' to '8',
            'ㅈ' to '9', 'ㅉ' to '9', 'ㅊ' to '9',
            'ㅎ' to '0'
        )
        for ((k, v) in map) {
            val idx = k.code - 0x3131
            if (idx in indices) this[idx] = v
        }
    }

    // Compatibility Jamo (0x3131..0x314E) -> choseong bucket index (0..18), -1 if not choseong
    internal val JAMO_TO_CHO_BUCKET = IntArray(30) { -1 }.apply {
        for (i in CHOSEONG_CHARS.indices) {
            val idx = CHOSEONG_CHARS[i].code - 0x3131
            if (idx in indices) this[idx] = i
        }
    }

    private val ASCII_TO_T9 = CharArray(128) { '\u0000' }.apply {
        for (d in '0'..'9') this[d.code] = d
        val groups = arrayOf("ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ")
        for (g in groups.indices) {
            val digit = ('2'.code + g).toChar()
            for (ch in groups[g]) {
                this[ch.code] = digit
                this[ch.lowercaseChar().code] = digit
            }
        }
    }

    private val CHOSEONG_TO_JUMP = arrayOf(
        "ㄱ", "ㄱ", "ㄴ", "ㄷ", "ㄷ", "ㄹ", "ㅁ", "ㅂ", "ㅂ",
        "ㅅ", "ㅅ", "ㅇ", "ㅈ", "ㅈ", "ㅊ", "ㅋ", "ㅌ", "ㅍ", "ㅎ"
    )

    fun extractChoseongFast(ch: Char): Char {
        val code = ch.code
        if (code in 0xAC00..0xD7A3) {
            return CHOSEONG_CHARS[(code - 0xAC00) / 588]
        }
        return ch
    }

    fun charToT9DigitFast(ch: Char): Char {
        val code = ch.code
        if (code < 128) return ASCII_TO_T9[code]
        if (code in 0xAC00..0xD7A3) {
            return CHOSEONG_TO_T9[(code - 0xAC00) / 588]
        }
        if (code in 0x3131..0x314E) {
            return JAMO_TO_T9[code - 0x3131]
        }
        return '\u0000'
    }

    fun extractChoseongStringFast(text: String): String {
        val len = text.length
        val buf = CharArray(len)
        var out = 0
        for (i in 0 until len) {
            val ch = text[i]
            if (ch > ' ') {
                buf[out++] = extractChoseongFast(ch)
            }
        }
        return String(buf, 0, out)
    }

    fun nameToT9DigitsFast(name: String): String {
        val len = name.length
        val buf = CharArray(len)
        var out = 0
        for (i in 0 until len) {
            val d = charToT9DigitFast(name[i])
            if (d != '\u0000') buf[out++] = d
        }
        return String(buf, 0, out)
    }

    fun jumpListKeyFast(name: String): String {
        val len = name.length
        var i = 0
        while (i < len && name[i] <= ' ') i++
        if (i >= len) return "#"
        val code = name[i].code
        if (code in 0xAC00..0xD7A3) {
            return CHOSEONG_TO_JUMP[(code - 0xAC00) / 588]
        }
        if (code in 0x3131..0x314E) {
            return when (name[i]) {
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
                else -> "#"
            }
        }
        if (code in 'A'.code..'Z'.code) return name[i].toString()
        if (code in 'a'.code..'z'.code) return (code - 32).toChar().toString()
        return "#"
    }

    fun buildIndex(contacts: List<ContactItem>): MetroContactIndex {
        val n = contacts.size
        val arr = Array(n) { contacts[it] }
        val t9Names = Array(n) { "" }
        val choseongs = Array(n) { "" }
        val namesLower = Array(n) { "" }
        val phoneDigits = Array(n) { "" }

        // Separate Name vs Phone Radix-10 inverted posting counts
        val nCount1 = IntArray(10); val nCount2 = IntArray(100); val nCount3 = IntArray(1000)
        val pCount1 = IntArray(10); val pCount2 = IntArray(100); val pCount3 = IntArray(1000)
        // Choseong inverted index (19 consonants)
        val choCount = IntArray(19)

        val seen1 = IntArray(10); val seen2 = IntArray(100); val seen3 = IntArray(1000)
        val seenCho = IntArray(19)

        for (i in 0 until n) {
            val c = arr[i]
            val t9 = nameToT9DigitsFast(c.name)
            val cho = extractChoseongStringFast(c.name)
            t9Names[i] = t9
            choseongs[i] = cho
            namesLower[i] = c.name.lowercase()
            val phone = c.normalizedNumber
            phoneDigits[i] = phone

            val stampN = (i shl 1) + 1
            countGrams(t9, stampN, seen1, seen2, seen3, nCount1, nCount2, nCount3)
            val stampP = stampN + 1
            countGrams(phone, stampP, seen1, seen2, seen3, pCount1, pCount2, pCount3)

            for (k in 0 until cho.length) {
                val jIdx = cho[k].code - 0x3131
                if (jIdx in 0..29) {
                    val b = JAMO_TO_CHO_BUCKET[jIdx]
                    if (b >= 0 && seenCho[b] != stampN) {
                        seenCho[b] = stampN
                        choCount[b]++
                    }
                }
            }
        }

        val nOff1 = prefixSum(nCount1); val nOff2 = prefixSum(nCount2); val nOff3 = prefixSum(nCount3)
        val pOff1 = prefixSum(pCount1); val pOff2 = prefixSum(pCount2); val pOff3 = prefixSum(pCount3)
        val choOff = prefixSum(choCount)

        val nPost1 = IntArray(nOff1[10]); val nPost2 = IntArray(nOff2[100]); val nPost3 = IntArray(nOff3[1000])
        val pPost1 = IntArray(pOff1[10]); val pPost2 = IntArray(pOff2[100]); val pPost3 = IntArray(pOff3[1000])
        val choPost = IntArray(choOff[19])

        val nCur1 = nOff1.copyOf(10); val nCur2 = nOff2.copyOf(100); val nCur3 = nOff3.copyOf(1000)
        val pCur1 = pOff1.copyOf(10); val pCur2 = pOff2.copyOf(100); val pCur3 = pOff3.copyOf(1000)
        val choCur = choOff.copyOf(19)
        seen1.fill(0); seen2.fill(0); seen3.fill(0); seenCho.fill(0)

        for (i in 0 until n) {
            val stampN = (i shl 1) + 1
            fillGrams(t9Names[i], i, stampN, seen1, seen2, seen3, nCur1, nCur2, nCur3, nPost1, nPost2, nPost3)
            val stampP = stampN + 1
            fillGrams(phoneDigits[i], i, stampP, seen1, seen2, seen3, pCur1, pCur2, pCur3, pPost1, pPost2, pPost3)

            val cho = choseongs[i]
            for (k in 0 until cho.length) {
                val jIdx = cho[k].code - 0x3131
                if (jIdx in 0..29) {
                    val b = JAMO_TO_CHO_BUCKET[jIdx]
                    if (b >= 0 && seenCho[b] != stampN) {
                        seenCho[b] = stampN
                        choPost[choCur[b]++] = i
                    }
                }
            }
        }

        return MetroContactIndex(
            sourceRef = contacts,
            contacts = arr,
            t9Names = t9Names,
            choseongs = choseongs,
            namesLower = namesLower,
            phoneDigits = phoneDigits,
            nOff1 = nOff1, nPost1 = nPost1,
            nOff2 = nOff2, nPost2 = nPost2,
            nOff3 = nOff3, nPost3 = nPost3,
            pOff1 = pOff1, pPost1 = pPost1,
            pOff2 = pOff2, pPost2 = pPost2,
            pOff3 = pOff3, pPost3 = pPost3,
            choOff = choOff, choPost = choPost
        )
    }

    private fun prefixSum(counts: IntArray): IntArray {
        val off = IntArray(counts.size + 1)
        for (i in counts.indices) off[i + 1] = off[i] + counts[i]
        return off
    }

    private fun countGrams(
        digits: String,
        stamp: Int,
        seen1: IntArray,
        seen2: IntArray,
        seen3: IntArray,
        count1: IntArray,
        count2: IntArray,
        count3: IntArray
    ) {
        val len = digits.length
        for (p in 0 until len) {
            val d0 = digits[p].code - 48
            if (d0 !in 0..9) continue
            if (seen1[d0] != stamp) {
                seen1[d0] = stamp
                count1[d0]++
            }
            if (p + 1 < len) {
                val d1 = digits[p + 1].code - 48
                if (d1 in 0..9) {
                    val k2 = d0 * 10 + d1
                    if (seen2[k2] != stamp) {
                        seen2[k2] = stamp
                        count2[k2]++
                    }
                    if (p + 2 < len) {
                        val d2 = digits[p + 2].code - 48
                        if (d2 in 0..9) {
                            val k3 = k2 * 10 + d2
                            if (seen3[k3] != stamp) {
                                seen3[k3] = stamp
                                count3[k3]++
                            }
                        }
                    }
                }
            }
        }
    }

    private fun fillGrams(
        digits: String,
        contactIdx: Int,
        stamp: Int,
        seen1: IntArray,
        seen2: IntArray,
        seen3: IntArray,
        cursor1: IntArray,
        cursor2: IntArray,
        cursor3: IntArray,
        post1: IntArray,
        post2: IntArray,
        post3: IntArray
    ) {
        val len = digits.length
        for (p in 0 until len) {
            val d0 = digits[p].code - 48
            if (d0 !in 0..9) continue
            if (seen1[d0] != stamp) {
                seen1[d0] = stamp
                post1[cursor1[d0]++] = contactIdx
            }
            if (p + 1 < len) {
                val d1 = digits[p + 1].code - 48
                if (d1 in 0..9) {
                    val k2 = d0 * 10 + d1
                    if (seen2[k2] != stamp) {
                        seen2[k2] = stamp
                        post2[cursor2[k2]++] = contactIdx
                    }
                    if (p + 2 < len) {
                        val d2 = digits[p + 2].code - 48
                        if (d2 in 0..9) {
                            val k3 = k2 * 10 + d2
                            if (seen3[k3] != stamp) {
                                seen3[k3] = stamp
                                post3[cursor3[k3]++] = contactIdx
                            }
                        }
                    }
                }
            }
        }
    }
}

class MetroContactIndex internal constructor(
    internal val sourceRef: List<ContactItem>,
    private val contacts: Array<ContactItem>,
    private val t9Names: Array<String>,
    private val choseongs: Array<String>,
    private val namesLower: Array<String>,
    private val phoneDigits: Array<String>,
    private val nOff1: IntArray, private val nPost1: IntArray,
    private val nOff2: IntArray, private val nPost2: IntArray,
    private val nOff3: IntArray, private val nPost3: IntArray,
    private val pOff1: IntArray, private val pPost1: IntArray,
    private val pOff2: IntArray, private val pPost2: IntArray,
    private val pOff3: IntArray, private val pPost3: IntArray,
    private val choOff: IntArray, private val choPost: IntArray
) {
    val size: Int get() = contacts.size

    fun searchByT9(rawDigits: String, limit: Int = 20): List<T9MatchResult> {
        val rawLen = rawDigits.length
        if (rawLen == 0 || contacts.isEmpty()) return emptyList()

        val queryBuf = CharArray(rawLen)
        var qLen = 0
        for (i in 0 until rawLen) {
            val ch = rawDigits[i]
            if (ch in '0'..'9') queryBuf[qLen++] = ch
        }
        if (qLen == 0) return emptyList()
        val query = if (qLen == rawLen) rawDigits else String(queryBuf, 0, qLen)

        val d0 = queryBuf[0].code - 48
        val bucketKey = when {
            qLen >= 3 -> d0 * 100 + (queryBuf[1].code - 48) * 10 + (queryBuf[2].code - 48)
            qLen == 2 -> d0 * 10 + (queryBuf[1].code - 48)
            else -> d0
        }

        val nPosts: IntArray; val nStart: Int; val nEnd: Int
        val pPosts: IntArray; val pStart: Int; val pEnd: Int
        when {
            qLen >= 3 -> {
                nPosts = nPost3; nStart = nOff3[bucketKey]; nEnd = nOff3[bucketKey + 1]
                pPosts = pPost3; pStart = pOff3[bucketKey]; pEnd = pOff3[bucketKey + 1]
            }
            qLen == 2 -> {
                nPosts = nPost2; nStart = nOff2[bucketKey]; nEnd = nOff2[bucketKey + 1]
                pPosts = pPost2; pStart = pOff2[bucketKey]; pEnd = pOff2[bucketKey + 1]
            }
            else -> {
                nPosts = nPost1; nStart = nOff1[bucketKey]; nEnd = nOff1[bucketKey + 1]
                pPosts = pPost1; pStart = pOff1[bucketKey]; pEnd = pOff1[bucketKey + 1]
            }
        }

        val maxK = limit.coerceAtLeast(1)
        val topIdx = IntArray(maxK)
        val topScore = IntArray(maxK)
        val topByNum = BooleanArray(maxK)
        val topMatchPos = IntArray(maxK)
        var count = 0

        // Phase 1: Scan tiny Name T9 posting list first!
        for (p in nStart until nEnd) {
            val cIdx = nPosts[p]
            val nameMatchIdx = t9Names[cIdx].indexOf(query)
            if (nameMatchIdx < 0) continue
            val c = contacts[cIdx]
            val score = if (nameMatchIdx == 0) 100 - c.name.length else 70 - nameMatchIdx

            if (count == maxK && !isBetter(score, c, topScore[count - 1], contacts[topIdx[count - 1]])) {
                continue
            }
            var insertAt = if (count < maxK) count++ else count - 1
            while (insertAt > 0 && isBetter(score, c, topScore[insertAt - 1], contacts[topIdx[insertAt - 1]])) {
                topIdx[insertAt] = topIdx[insertAt - 1]
                topScore[insertAt] = topScore[insertAt - 1]
                topByNum[insertAt] = topByNum[insertAt - 1]
                topMatchPos[insertAt] = topMatchPos[insertAt - 1]
                insertAt--
            }
            topIdx[insertAt] = cIdx
            topScore[insertAt] = score
            topByNum[insertAt] = false
            topMatchPos[insertAt] = nameMatchIdx
        }

        // Early Exit: Max possible phone score is 60. If Top-K is full with score > 60,
        // skip the entire phone posting list completely!
        if (!(count == maxK && topScore[maxK - 1] > 60)) {
            for (p in pStart until pEnd) {
                val cIdx = pPosts[p]
                val numMatchIdx = phoneDigits[cIdx].indexOf(query)
                if (numMatchIdx < 0) continue
                val score = if (numMatchIdx == 0) 60 else 40
                val c = contacts[cIdx]

                // Quick bound reject BEFORE checking name-duplicate
                if (count == maxK && !isBetter(score, c, topScore[count - 1], contacts[topIdx[count - 1]])) {
                    continue
                }
                // Avoid duplicate if already matched by name
                if (t9Names[cIdx].indexOf(query) >= 0) continue

                var insertAt = if (count < maxK) count++ else count - 1
                while (insertAt > 0 && isBetter(score, c, topScore[insertAt - 1], contacts[topIdx[insertAt - 1]])) {
                    topIdx[insertAt] = topIdx[insertAt - 1]
                    topScore[insertAt] = topScore[insertAt - 1]
                    topByNum[insertAt] = topByNum[insertAt - 1]
                    topMatchPos[insertAt] = topMatchPos[insertAt - 1]
                    insertAt--
                }
                topIdx[insertAt] = cIdx
                topScore[insertAt] = score
                topByNum[insertAt] = true
                topMatchPos[insertAt] = numMatchIdx
            }
        }

        if (count == 0) return emptyList()
        val out = ArrayList<T9MatchResult>(count)
        for (i in 0 until count) {
            val pos = topMatchPos[i]
            out.add(
                T9MatchResult(
                    contact = contacts[topIdx[i]],
                    matchedByNumber = topByNum[i],
                    matchedIndices = pos until (pos + qLen),
                    score = topScore[i]
                )
            )
        }
        return out
    }

    private fun isBetter(
        scoreA: Int,
        contactA: ContactItem,
        scoreB: Int,
        contactB: ContactItem
    ): Boolean {
        if (scoreA != scoreB) return scoreA > scoreB
        if (contactA.isFavorite != contactB.isFavorite) return contactA.isFavorite
        return contactA.name < contactB.name
    }

    fun filterContacts(query: String): List<ContactItem> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return sourceRef

        val lower = trimmed.lowercase()
        val queryDigits = MetroFastFormatter.digitsOnly(trimmed)
        val hasDigits = queryDigits.isNotEmpty()

        // Fast-path 1: Pure digits -> scan phone inverted posting list
        if (hasDigits && queryDigits.length == trimmed.length) {
            val d0 = queryDigits[0].code - 48
            val posts: IntArray; val start: Int; val end: Int
            when {
                queryDigits.length >= 3 -> {
                    val key = d0 * 100 + (queryDigits[1].code - 48) * 10 + (queryDigits[2].code - 48)
                    posts = pPost3; start = pOff3[key]; end = pOff3[key + 1]
                }
                queryDigits.length == 2 -> {
                    val key = d0 * 10 + (queryDigits[1].code - 48)
                    posts = pPost2; start = pOff2[key]; end = pOff2[key + 1]
                }
                else -> {
                    posts = pPost1; start = pOff1[d0]; end = pOff1[d0 + 1]
                }
            }
            val out = ArrayList<ContactItem>((end - start).coerceAtLeast(4))
            for (p in start until end) {
                val idx = posts[p]
                if (phoneDigits[idx].contains(queryDigits)) {
                    out.add(contacts[idx])
                }
            }
            return out
        }

        // Fast-path 2: Pure Hangul Choseong (e.g. "ㄱㅁㅅ") -> intersect via choPost[firstConsonant]!
        var isPureChoseong = true
        var rarestBucket = -1
        var rarestSize = Int.MAX_VALUE
        for (i in 0 until trimmed.length) {
            val jIdx = trimmed[i].code - 0x3131
            val b = if (jIdx in 0..29) MetroT9IndexEngine.JAMO_TO_CHO_BUCKET[jIdx] else -1
            if (b < 0) {
                isPureChoseong = false
                break
            }
            val sz = choOff[b + 1] - choOff[b]
            if (sz < rarestSize) {
                rarestSize = sz
                rarestBucket = b
            }
        }
        if (isPureChoseong && rarestBucket >= 0) {
            val start = choOff[rarestBucket]
            val end = choOff[rarestBucket + 1]
            val out = ArrayList<ContactItem>((end - start).coerceAtLeast(4))
            for (p in start until end) {
                val idx = choPost[p]
                if (trimmed.length == 1 || choseongs[idx].contains(trimmed)) {
                    out.add(contacts[idx])
                }
            }
            return out
        }

        // Fast-path 3: Hangul syllables (e.g. "김민") -> narrow using first syllable's choseong bucket!
        val c0 = trimmed[0].code
        if (!hasDigits && c0 in 0xAC00..0xD7A3) {
            val choBucket = (c0 - 0xAC00) / 588
            val start = choOff[choBucket]
            val end = choOff[choBucket + 1]
            val out = ArrayList<ContactItem>((end - start).coerceAtLeast(4))
            for (p in start until end) {
                val idx = choPost[p]
                if (namesLower[idx].contains(lower)) {
                    out.add(contacts[idx])
                }
            }
            return out
        }

        val out = ArrayList<ContactItem>(32)
        val n = contacts.size
        for (i in 0 until n) {
            if (namesLower[i].contains(lower) ||
                choseongs[i].contains(trimmed) ||
                (hasDigits && phoneDigits[i].contains(queryDigits))
            ) {
                out.add(contacts[i])
            }
        }
        return out
    }
}
