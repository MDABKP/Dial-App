package com.mydialer.app.telecom

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import com.mydialer.app.data.CallerInfo
import com.mydialer.app.data.ContactsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.Executors

/**
 * Holds the live telecom calls and exposes them to the UI as a StateFlow.
 * All mutation happens on the main thread (InCallService callbacks are delivered there).
 */
@Suppress("DEPRECATION")
object CallManager {

    data class CallUi(
        val call: Call,
        val number: String,
        val name: String?,
        val photoUri: String?,
        val state: Int,
        val connectTimeMillis: Long,
    ) {
        val isRinging: Boolean get() = state == Call.STATE_RINGING
        val isActive: Boolean get() = state == Call.STATE_ACTIVE
        val isHolding: Boolean get() = state == Call.STATE_HOLDING
        val isEnding: Boolean
            get() = state == Call.STATE_DISCONNECTING || state == Call.STATE_DISCONNECTED
    }

    data class AudioUi(val muted: Boolean = false, val speaker: Boolean = false)

    val state = MutableStateFlow<List<CallUi>>(emptyList())
    val audio = MutableStateFlow(AudioUi())

    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val calls = mutableListOf<Call>()
    private val callers = HashMap<Call, CallerInfo>()
    private var service: InCallService? = null

    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            if (state == Call.STATE_SELECT_PHONE_ACCOUNT) autoSelectAccount(call)
            publish()
        }

        override fun onDetailsChanged(call: Call, details: Call.Details?) = publish()
    }

    // ---- service lifecycle ------------------------------------------------------------------

    fun attach(s: InCallService) {
        service = s
        s.callAudioState?.let { onAudio(it) }
    }

    fun detach(s: InCallService) {
        if (service === s) service = null
    }

    fun onAudio(s: CallAudioState) {
        audio.value = AudioUi(muted = s.isMuted, speaker = s.route == CallAudioState.ROUTE_SPEAKER)
    }

    fun onCallAdded(context: Context, call: Call) {
        calls.add(call)
        call.registerCallback(callback)
        val number = numberOf(call)
        io.execute {
            val info = ContactsRepository.lookup(context, number)
            main.post {
                if (info != null && call in calls) {
                    callers[call] = info
                    publish()
                }
            }
        }
        if (call.state == Call.STATE_SELECT_PHONE_ACCOUNT) autoSelectAccount(call)
        publish()
        // Incoming calls surface through the full-screen notification; everything else opens directly.
        if (call.state != Call.STATE_RINGING) openCallScreen(context)
    }

    fun onCallRemoved(call: Call) {
        call.unregisterCallback(callback)
        calls.remove(call)
        callers.remove(call)
        publish()
    }

    // ---- actions ----------------------------------------------------------------------------

    fun answer(call: Call) = call.answer(VideoProfile.STATE_AUDIO_ONLY)

    fun reject(call: Call) = call.reject(false, null)

    /** Rejects the call and lets the system send [text] to the caller by SMS. */
    fun rejectWithMessage(call: Call, text: String) = call.reject(true, text)

    fun hangup(call: Call) {
        if (call.state == Call.STATE_RINGING) reject(call) else call.disconnect()
    }

    fun rejectRinging() {
        calls.firstOrNull { it.state == Call.STATE_RINGING }?.let { reject(it) }
    }

    fun answerRinging() {
        calls.firstOrNull { it.state == Call.STATE_RINGING }?.let { answer(it) }
    }

    fun hangupCurrent() {
        val target = calls.firstOrNull { it.state != Call.STATE_RINGING } ?: calls.firstOrNull()
        target?.let { hangup(it) }
    }

    fun toggleHold(call: Call) {
        if (call.state == Call.STATE_HOLDING) call.unhold() else call.hold()
    }

    /** Put the active call on hold and resume the held one. */
    fun swap() {
        val active = calls.firstOrNull { it.state == Call.STATE_ACTIVE }
        val held = calls.firstOrNull { it.state == Call.STATE_HOLDING }
        active?.hold()
        held?.unhold()
    }

    fun toggleMute() {
        service?.setMuted(!audio.value.muted)
    }

    fun setSpeaker(on: Boolean) {
        service?.setAudioRoute(
            if (on) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_WIRED_OR_EARPIECE,
        )
    }

    fun dtmf(call: Call, digit: Char) {
        call.playDtmfTone(digit)
        main.postDelayed({ call.stopDtmfTone() }, 150)
    }

    // ---- internals --------------------------------------------------------------------------

    private fun numberOf(call: Call): String =
        call.details?.handle?.schemeSpecificPart.orEmpty()

    private fun priority(state: Int): Int = when (state) {
        Call.STATE_RINGING -> 0
        Call.STATE_ACTIVE, Call.STATE_DIALING, Call.STATE_CONNECTING,
        Call.STATE_SELECT_PHONE_ACCOUNT, Call.STATE_NEW -> 1
        Call.STATE_HOLDING -> 2
        else -> 3
    }

    private fun publish() {
        val list = calls.map { c ->
            val info = callers[c]
            val details = c.details
            CallUi(
                call = c,
                number = numberOf(c),
                name = info?.name ?: details?.callerDisplayName?.takeIf { it.isNotBlank() },
                photoUri = info?.photoUri,
                state = c.state,
                connectTimeMillis = details?.connectTimeMillis ?: 0L,
            )
        }.sortedBy { priority(it.state) }
        state.value = list
        service?.let { CallNotifier.update(it, list) }
    }

    private fun openCallScreen(context: Context) {
        context.startActivity(
            Intent(context, InCallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** Fallback if telecom asks us to pick a SIM (we normally pick before placing the call). */
    private fun autoSelectAccount(call: Call) {
        val s = service ?: return
        val handle = try {
            s.getSystemService(TelecomManager::class.java)?.callCapablePhoneAccounts?.firstOrNull()
        } catch (e: SecurityException) {
            null
        }
        if (handle != null) call.phoneAccountSelected(handle, false) else call.disconnect()
    }
}
