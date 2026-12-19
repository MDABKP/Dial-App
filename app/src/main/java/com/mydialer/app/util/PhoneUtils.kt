package com.mydialer.app.util

import com.google.i18n.phonenumbers.NumberParseException
import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat

/**
 * Number helpers. "01921-171232" and "+880 1921-171232" normalise to the same E.164 key,
 * so call-log entries can be matched with contacts regardless of how they were stored.
 */
object PhoneUtils {
    private val util: PhoneNumberUtil by lazy { PhoneNumberUtil.getInstance() }

    /** ISO region used to interpret numbers without a country code. Set from the SIM at startup. */
    @Volatile
    var region: String = "BD"

    fun normalize(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return try {
            util.format(util.parse(raw, region), PhoneNumberFormat.E164)
        } catch (e: NumberParseException) {
            raw.filter { it.isDigit() || it == '+' }
        }
    }

    /** Same style the system dialer uses: international if stored with '+', national otherwise. */
    fun display(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return try {
            val parsed = util.parse(raw, region)
            if (!util.isValidNumber(parsed)) {
                raw
            } else {
                val format =
                    if (raw.trim().startsWith("+")) PhoneNumberFormat.INTERNATIONAL
                    else PhoneNumberFormat.NATIONAL
                util.format(parsed, format)
            }
        } catch (e: NumberParseException) {
            raw
        }
    }

    /** Digits of the national format ("01921171232" for "+8801921171232"), or null if not a valid number. */
    fun nationalDigits(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return try {
            val parsed = util.parse(raw, region)
            if (util.isValidNumber(parsed)) digits(util.format(parsed, PhoneNumberFormat.NATIONAL)) else null
        } catch (e: NumberParseException) {
            null
        }
    }

    fun digits(s: String): String = s.filter { it.isDigit() }
}
