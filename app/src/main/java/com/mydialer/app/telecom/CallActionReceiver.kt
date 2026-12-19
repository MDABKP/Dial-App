package com.mydialer.app.telecom

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Handles the Decline / Hang up buttons of the call notifications. */
class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_DECLINE -> CallManager.rejectRinging()
            ACTION_HANGUP -> CallManager.hangupCurrent()
        }
    }

    companion object {
        const val ACTION_DECLINE = "com.mydialer.app.action.DECLINE"
        const val ACTION_HANGUP = "com.mydialer.app.action.HANGUP"
    }
}
