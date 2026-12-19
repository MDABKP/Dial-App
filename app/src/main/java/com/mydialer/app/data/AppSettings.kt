package com.mydialer.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf
import com.mydialer.app.BuildConfig
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** App preferences. Every property is Compose state, so the UI updates the moment a value changes. */
class AppSettings private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    // Dial pad
    var dialpadOnLaunch: Boolean by boolPref("dialpad_on_launch", true)
    var t9: Boolean by boolPref("t9", true)
    var keyTone: Boolean by boolPref("key_tone", true)
    var haptic: Boolean by boolPref("haptic", true)
    var showLetters: Boolean by boolPref("show_letters", true)

    // Calls
    var tapToCall: Boolean by boolPref("tap_to_call", true)
    var groupCalls: Boolean by boolPref("group_calls", true)

    /** "last" = last used SIM, "1", "2", or "ask". */
    var simMode: String by stringPref("sim_mode", "last")
    var lastSim: Int by intPref("last_sim", 0)

    // During a call
    var proximity: Boolean by boolPref("proximity", true)

    /** Messages offered by "SMS reply" on an incoming call, one per line. */
    var quickReplies: String by stringPref(
        "quick_replies",
        "Can't talk right now. I'll call you back.\n" +
            "I'm in a meeting. Will call you later.\n" +
            "I'm driving. Will call you later.\n" +
            "Please text me.",
    )

    // Updates (GitHub Releases)
    var autoUpdate: Boolean by boolPref("auto_update", true)
    var lastUpdateCheck: Long by longPref("last_update_check", 0L)
    var updateRepo: String by stringPref("update_repo", BuildConfig.UPDATE_REPO)
    var updateToken: String by stringPref("update_token", "")
    var skippedVersion: String by stringPref("skipped_version", "")

    // Look
    var theme: Int by intPref("theme", THEME_SYSTEM)

    fun quickReplyList(): List<String> = quickReplies.lines().map { it.trim() }.filter { it.isNotEmpty() }

    private fun boolPref(key: String, default: Boolean) = object : ReadWriteProperty<Any?, Boolean> {
        private val state = mutableStateOf(prefs.getBoolean(key, default))
        override fun getValue(thisRef: Any?, property: KProperty<*>): Boolean = state.value
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) {
            state.value = value
            prefs.edit().putBoolean(key, value).apply()
        }
    }

    private fun intPref(key: String, default: Int) = object : ReadWriteProperty<Any?, Int> {
        private val state = mutableStateOf(prefs.getInt(key, default))
        override fun getValue(thisRef: Any?, property: KProperty<*>): Int = state.value
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) {
            state.value = value
            prefs.edit().putInt(key, value).apply()
        }
    }

    private fun longPref(key: String, default: Long) = object : ReadWriteProperty<Any?, Long> {
        private val state = mutableStateOf(prefs.getLong(key, default))
        override fun getValue(thisRef: Any?, property: KProperty<*>): Long = state.value
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Long) {
            state.value = value
            prefs.edit().putLong(key, value).apply()
        }
    }

    private fun stringPref(key: String, default: String) = object : ReadWriteProperty<Any?, String> {
        private val state = mutableStateOf(prefs.getString(key, default) ?: default)
        override fun getValue(thisRef: Any?, property: KProperty<*>): String = state.value
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: String) {
            state.value = value
            prefs.edit().putString(key, value).apply()
        }
    }

    companion object {
        const val THEME_SYSTEM = 0
        const val THEME_DARK = 1
        const val THEME_LIGHT = 2

        @Volatile
        private var instance: AppSettings? = null

        fun get(context: Context): AppSettings =
            instance ?: synchronized(this) {
                instance ?: AppSettings(context.applicationContext).also { instance = it }
            }
    }
}
