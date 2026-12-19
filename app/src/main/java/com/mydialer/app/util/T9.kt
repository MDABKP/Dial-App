package com.mydialer.app.util

import com.mydialer.app.data.Contact

/** A contact that matched what was typed on the dial pad. */
data class ContactMatch(
    val contact: Contact,
    /** Range of the name (inclusive) that matched the typed keys, for highlighting. */
    val nameRange: IntRange?,
    /** The number to show / call: the matching one, or the first. */
    val number: String,
)

/**
 * Classic phone-keypad (T9) matching: 2=ABC 3=DEF 4=GHI 5=JKL 6=MNO 7=PQRS 8=TUV 9=WXYZ.
 * Typing 6-2-7 finds "Masum" (M=6, A=2, S=7).
 */
object T9 {

    private fun digitFor(c: Char): Char? = when (c.lowercaseChar()) {
        in 'a'..'c' -> '2'
        in 'd'..'f' -> '3'
        in 'g'..'i' -> '4'
        in 'j'..'l' -> '5'
        in 'm'..'o' -> '6'
        in 'p'..'s' -> '7'
        in 't'..'v' -> '8'
        in 'w'..'z' -> '9'
        in '0'..'9' -> c
        else -> null
    }

    private class Compiled(val digits: String, val origIdx: IntArray, val wordStart: BooleanArray)

    private fun compile(name: String): Compiled {
        val sb = StringBuilder()
        val idx = ArrayList<Int>()
        val starts = ArrayList<Boolean>()
        var boundary = true
        name.forEachIndexed { i, ch ->
            if (ch.isLetterOrDigit()) {
                sb.append(digitFor(ch) ?: '?') // letters outside A-Z never match a key
                idx.add(i)
                starts.add(boundary)
                boundary = false
            } else {
                boundary = true
            }
        }
        return Compiled(sb.toString(), idx.toIntArray(), starts.toBooleanArray())
    }

    /** Range in [name] matching the typed [keys] (digits only), or null. */
    fun nameMatch(name: String, keys: String, anywhere: Boolean): IntRange? {
        if (keys.isEmpty() || keys.any { !it.isDigit() }) return null
        val c = compile(name)
        if (c.digits.length < keys.length) return null
        var from = 0
        while (true) {
            val i = c.digits.indexOf(keys, from)
            if (i < 0) return null
            if (anywhere || c.wordStart[i]) return c.origIdx[i]..c.origIdx[i + keys.length - 1]
            from = i + 1
        }
    }

    fun search(
        contacts: List<Contact>,
        typed: String,
        t9: Boolean,
        anywhere: Boolean,
        limit: Int = 60,
    ): List<ContactMatch> {
        if (typed.isEmpty()) return emptyList()
        val qd = PhoneUtils.digits(typed)
        val numericOnly = typed.all { it.isDigit() }
        val byName = ArrayList<ContactMatch>()
        val byNumber = ArrayList<ContactMatch>()
        for (c in contacts) {
            val range = if (t9 && numericOnly) nameMatch(c.name, typed, anywhere) else null
            val numHit = if (qd.isNotEmpty()) c.numbers.firstOrNull { PhoneUtils.digits(it).contains(qd) } else null
            when {
                range != null -> byName.add(ContactMatch(c, range, numHit ?: c.numbers.first()))
                numHit != null -> byNumber.add(ContactMatch(c, null, numHit))
            }
        }
        // Names that start with the typed keys first, then the rest (list is already alphabetical).
        val sortedNames = byName.sortedBy { if (it.nameRange!!.first == 0) 0 else 1 }
        return (sortedNames + byNumber).take(limit)
    }
}
