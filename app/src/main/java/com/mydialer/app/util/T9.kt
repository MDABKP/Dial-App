package com.mydialer.app.util

import com.mydialer.app.data.Contact

/**
 * T9 matching: the digits typed on the dial pad are compared with the letters printed under the keys,
 * so "6 2 7 8 6" finds "Masum" and "6 8" finds "Masum Vai" by initials. Numbers are matched too.
 */
object T9 {
    private const val MAP = "22233344455566677778889999" // a..z

    fun digitOf(c: Char): Char? {
        val l = c.lowercaseChar()
        return when {
            l in 'a'..'z' -> MAP[l - 'a']
            l in '0'..'9' -> l
            else -> null
        }
    }

    /** A number in a searchable form. index i of [form] corresponds to digit i + [offset] of the original. */
    class NumForm(val number: String, val form: String, val offset: Int, val minIdx: Int)

    class Indexed(
        val contact: Contact,
        val chars: IntArray, // position in the name of each letter/digit
        val digits: String, // T9 digit of each of those characters
        val wordStarts: IntArray, // where each word starts inside chars/digits
        val wordEnds: IntArray, // exclusive
        val forms: List<NumForm>,
    )

    class Hit(
        val contact: Contact,
        val score: Int,
        val nameChars: IntArray?, // name positions to highlight
        val number: String?, // number to show under the name
        val numberDigitIdx: IntArray?, // digit positions (of that number) to highlight
    )

    fun index(contacts: List<Contact>): List<Indexed> = contacts.map { build(it) }

    private fun build(c: Contact): Indexed {
        val idx = ArrayList<Int>()
        val dig = StringBuilder()
        val starts = ArrayList<Int>()
        val ends = ArrayList<Int>()
        var inWord = false
        c.name.forEachIndexed { i, ch ->
            val d = digitOf(ch)
            if (d != null) {
                if (!inWord) {
                    starts.add(idx.size)
                    inWord = true
                }
                idx.add(i)
                dig.append(d)
            } else if (inWord) {
                ends.add(idx.size)
                inWord = false
            }
        }
        if (inWord) ends.add(idx.size)

        val forms = ArrayList<NumForm>()
        for (n in c.numbers) {
            val d = PhoneUtils.digits(n)
            if (d.isEmpty()) continue
            forms.add(NumForm(n, d, 0, 0))
            // "+8801921171232" is also findable as "01921171232"
            val national = PhoneUtils.nationalDigits(n)
            if (national != null && national != d) {
                var common = 0
                while (common < national.length && common < d.length &&
                    national[national.length - 1 - common] == d[d.length - 1 - common]
                ) {
                    common++
                }
                if (common >= 6) {
                    forms.add(NumForm(n, national, d.length - national.length, national.length - common))
                }
            }
        }
        return Indexed(c, idx.toIntArray(), dig.toString(), starts.toIntArray(), ends.toIntArray(), forms)
    }

    fun search(index: List<Indexed>, query: String, limit: Int = 60): List<Hit> {
        val qd = PhoneUtils.digits(query)
        if (qd.isEmpty()) return emptyList()
        val nameSearch = query.all { it.isDigit() } // '+', '*' and '#' only make sense for numbers
        val n = qd.length
        val hits = ArrayList<Hit>()

        for (ix in index) {
            var nameScore = 0
            var nameChars: IntArray? = null
            if (nameSearch) {
                if (ix.digits.startsWith(qd)) {
                    nameScore = 100
                    nameChars = IntArray(n) { ix.chars[it] }
                } else {
                    for (w in 1 until ix.wordStarts.size) {
                        val s = ix.wordStarts[w]
                        if (s + n <= ix.wordEnds[w] && ix.digits.startsWith(qd, s)) {
                            nameScore = 80 - w
                            nameChars = IntArray(n) { ix.chars[s + it] }
                            break
                        }
                    }
                    if (nameScore == 0 && n >= 2 && ix.wordStarts.size >= n) {
                        var all = true
                        for (i in 0 until n) {
                            if (ix.digits[ix.wordStarts[i]] != qd[i]) {
                                all = false
                                break
                            }
                        }
                        if (all) {
                            nameScore = 60
                            nameChars = IntArray(n) { ix.chars[ix.wordStarts[it]] }
                        }
                    }
                }
            }

            var numScore = 0
            var numForm: NumForm? = null
            var numPos = 0
            for (nf in ix.forms) {
                val p = nf.form.indexOf(qd)
                if (p < 0) continue
                val sc = when {
                    p == 0 -> 90
                    n >= 3 && nf.form.endsWith(qd) -> 70
                    n >= 3 -> 50
                    else -> 0
                }
                if (sc > numScore) {
                    numScore = sc
                    numForm = nf
                    numPos = p
                }
            }

            val best = maxOf(nameScore, numScore)
            if (best == 0) continue

            val shownNumber = numForm?.number ?: ix.contact.numbers.firstOrNull()
            var digitIdx: IntArray? = null
            if (numForm != null) {
                val list = ArrayList<Int>()
                for (i in numPos until numPos + n) {
                    if (i >= numForm.minIdx) list.add(i + numForm.offset)
                }
                digitIdx = list.toIntArray()
            }
            hits.add(
                Hit(
                    contact = ix.contact,
                    score = best + if (ix.contact.starred) 3 else 0,
                    nameChars = nameChars,
                    number = shownNumber,
                    numberDigitIdx = digitIdx,
                ),
            )
        }
        hits.sortWith(compareByDescending<Hit> { it.score }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.contact.name })
        return if (hits.size > limit) hits.subList(0, limit).toList() else hits
    }
}
