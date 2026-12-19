package com.mydialer.app.telecom

import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.mydialer.app.data.AppSettings
import com.mydialer.app.ui.DialerTheme
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class InCallActivity : ComponentActivity() {

    private var proximityLock: PowerManager.WakeLock? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        handleIntent(intent)
        setContent {
            DialerTheme(forceDark = true) {
                InCallScreen(onFinish = { finish() })
            }
        }

        val pm = getSystemService(PowerManager::class.java)
        if (pm != null && pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
            proximityLock = pm.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "dialer:proximity")
                .apply { setReferenceCounted(false) }
        }
        // Screen off near the ear, but never while ringing or on speaker
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(CallManager.state, CallManager.audio) { calls, audio -> calls to audio }
                    .collect { (calls, audio) ->
                        val main = calls.firstOrNull()
                        val want = AppSettings.get(this@InCallActivity).proximity &&
                            main != null && !main.isRinging && !main.isEnding && !audio.speaker
                        setProximity(want)
                    }
            }
        }
    }

    private fun setProximity(on: Boolean) {
        val lock = proximityLock ?: return
        if (on) {
            if (!lock.isHeld) lock.acquire(4 * 60 * 60 * 1000L)
        } else if (lock.isHeld) {
            lock.release()
        }
    }

    override fun onStop() {
        setProximity(false)
        super.onStop()
    }

    override fun onDestroy() {
        setProximity(false)
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_ANSWER, false) == true) {
            intent.removeExtra(EXTRA_ANSWER)
            CallManager.answerRinging()
        }
    }

    companion object {
        const val EXTRA_ANSWER = "answer"
    }
}
