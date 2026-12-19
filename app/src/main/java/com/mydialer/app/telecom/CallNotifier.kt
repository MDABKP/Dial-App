package com.mydialer.app.telecom

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import com.mydialer.app.R
import com.mydialer.app.util.PhoneUtils

/** Incoming-call (full-screen / heads-up) and ongoing-call notifications. */
@SuppressLint("MissingPermission")
object CallNotifier {
    private const val CH_INCOMING = "incoming_calls"
    private const val CH_ONGOING = "ongoing_call"
    private const val ID = 1001

    private fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        // The system plays the ringtone and vibrates itself (IN_CALL_SERVICE_RINGING=false),
        // so the channel is silent.
        nm.createNotificationChannel(
            NotificationChannel(
                CH_INCOMING,
                context.getString(R.string.channel_incoming),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CH_ONGOING,
                context.getString(R.string.channel_ongoing),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
    }

    private fun openUi(context: Context, answer: Boolean = false): PendingIntent {
        val intent = Intent(context, InCallActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(InCallActivity.EXTRA_ANSWER, answer)
        return PendingIntent.getActivity(
            context,
            if (answer) 1 else 0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun broadcast(context: Context, action: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            code,
            Intent(context, CallActionReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    fun update(context: Context, calls: List<CallManager.CallUi>) {
        val nm = NotificationManagerCompat.from(context)
        val primary = calls.firstOrNull()
        if (primary == null) {
            nm.cancel(ID)
            return
        }
        ensureChannels(context)

        val title = primary.name
            ?: PhoneUtils.display(primary.number).ifBlank { context.getString(R.string.private_number) }

        val notification = if (primary.isRinging) {
            val person = Person.Builder().setName(title).setImportant(true).build()
            NotificationCompat.Builder(context, CH_INCOMING)
                .setSmallIcon(R.drawable.ic_stat_call)
                .setContentText(PhoneUtils.display(primary.number))
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(openUi(context))
                .setFullScreenIntent(openUi(context), true)
                .setStyle(
                    NotificationCompat.CallStyle.forIncomingCall(
                        person,
                        broadcast(context, CallActionReceiver.ACTION_DECLINE, 2),
                        openUi(context, answer = true),
                    ),
                )
                .build()
        } else {
            val active = primary.isActive && primary.connectTimeMillis > 0
            NotificationCompat.Builder(context, CH_ONGOING)
                .setSmallIcon(R.drawable.ic_stat_call)
                .setContentTitle(title)
                .setContentText(if (primary.isHolding) "On hold" else if (active) "Ongoing call" else "Calling…")
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setUsesChronometer(active)
                .setShowWhen(active)
                .setWhen(if (active) primary.connectTimeMillis else System.currentTimeMillis())
                .setContentIntent(openUi(context))
                .addAction(
                    R.drawable.ic_stat_call,
                    context.getString(R.string.hang_up),
                    broadcast(context, CallActionReceiver.ACTION_HANGUP, 3),
                )
                .build()
        }
        nm.notify(ID, notification)
    }
}
