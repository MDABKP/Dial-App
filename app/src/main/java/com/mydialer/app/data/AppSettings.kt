package com.mydialer.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class SpeedDial(val name: String, val number: String)

/** App preferences. Backed by SharedPreferences, exposed as Compose state so the UI reacts instantly. */
object AppSettings {
    const val THEME_SYSTEM = 0
    const val THEME_DARK = 1
    const val THEME_LIGHT = 2

    const val SIM_SYSTEM = "system"
    const val SIM_ASK = "ask"

    private var prefs: SharedPreferences? = null

    var t9Enabled by mutableStateOf(true); private set
    var t9Anywhere by mutableStateOf(false); private set
    var hapticKeys by mutableStateOf(true); private set
    var keyTones by mutableStateOf(false); private set
    var confirmCall by mutableStateOf(false); private set
    var groupCalls by mutableStateOf(true); private set
    var showSimBadge by mutableStateOf(true); private set
    var simPref by mutableStateOf(SIM_SYSTEM); private set
    var contactSortLast by mutableStateOf(false); private set
    var themeMode by mutableStateOf(THEME_SYSTEM); private set

    /** key "2".."9" -> contact. */
    val speedDial = mutableStateMapOf<String, SpeedDial>()

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs = p
        t9Enabled = p.getBoolean("t9Enabled", true)
        t9Anywhere = p.getBoolean("t9Anywhere", false)
        hapticKeys = p.getBoolean("hapticKeys", true)
        keyTones = p.getBoolean("keyTones", false)
        confirmCall = p.getBoolean("confirmCall", false)
        groupCalls = p.getBoolean("groupCalls", true)
        showSimBadge = p.getBoolean("showSimBadge", true)
        simPref = p.getString("simPref", SIM_SYSTEM) ?: SIM_SYSTEM
        contactSortLast = p.getBoolean("contactSortLast", false)
        themeMode = p.getInt("themeMode", THEME_SYSTEM)
        for (k in 2..9) {
            val number = p.getString("speed_${k}_number", null)
            if (!number.isNullOrBlank()) {
                speedDial[k.toString()] = SpeedDial(p.getString("speed_${k}_name", null) ?: number, number)
            }
        }
    }

    private fun putBool(key: String, value: Boolean) {
        prefs?.edit()?.putBoolean(key, value)?.apply()
    }

    fun setT9Enabled(v: Boolean) { t9Enabled = v; putBool("t9Enabled", v) }
    fun setT9Anywhere(v: Boolean) { t9Anywhere = v; putBool("t9Anywhere", v) }
    fun setHapticKeys(v: Boolean) { hapticKeys = v; putBool("hapticKeys", v) }
    fun setKeyTones(v: Boolean) { keyTones = v; putBool("keyTones", v) }
    fun setConfirmCall(v: Boolean) { confirmCall = v; putBool("confirmCall", v) }
    fun setGroupCalls(v: Boolean) { groupCalls = v; putBool("groupCalls", v) }
    fun setShowSimBadge(v: Boolean) { showSimBadge = v; putBool("showSimBadge", v) }
    fun setContactSortLast(v: Boolean) { contactSortLast = v; putBool("contactSortLast", v) }

    fun setSimPref(v: String) {
        simPref = v
        prefs?.edit()?.putString("simPref", v)?.apply()
    }

    fun setThemeMode(v: Int) {
        themeMode = v
        prefs?.edit()?.putInt("themeMode", v)?.apply()
    }

    fun setSpeedDial(key: String, name: String, number: String) {
        speedDial[key] = SpeedDial(name, number)
        prefs?.edit()
            ?.putString("speed_${key}_name", name)
            ?.putString("speed_${key}_number", number)
            ?.apply()
    }

    fun clearSpeedDial(key: String) {
        speedDial.remove(key)
        prefs?.edit()?.remove("speed_${key}_name")?.remove("speed_${key}_number")?.apply()
    }
}
