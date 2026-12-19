package com.mydialer.app.telecom

import android.telecom.Call
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mydialer.app.R
import com.mydialer.app.data.AppSettings
import com.mydialer.app.ui.Avatar
import com.mydialer.app.ui.CallGreen
import com.mydialer.app.ui.CallRed
import com.mydialer.app.util.PhoneUtils
import kotlinx.coroutines.delay

@Composable
fun InCallScreen(onFinish: () -> Unit) {
    val calls by CallManager.state.collectAsState()
    val audio by CallManager.audio.collectAsState()
    var keypad by remember { mutableStateOf(false) }
    var showReplies by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // Close once the last call is gone (short grace period so "Call ended" is visible).
    LaunchedEffect(calls.isEmpty()) {
        if (calls.isEmpty()) {
            delay(400)
            if (CallManager.state.value.isEmpty()) onFinish()
        }
    }

    val background = Brush.verticalGradient(listOf(Color(0xFF3B1D0B), Color(0xFF0B1A38)))

    Box(Modifier.fillMaxSize().background(background).systemBarsPadding()) {
        val main = calls.firstOrNull() ?: return@Box
        val other = calls.getOrNull(1)
        val title = main.name
            ?: PhoneUtils.display(main.number).ifBlank { stringResource(R.string.private_number) }

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (other != null) OtherCallBanner(other)

            Spacer(Modifier.height(40.dp))
            Avatar(name = title, photoUri = main.photoUri, size = 96.dp)
            Spacer(Modifier.height(16.dp))
            Text(
                title,
                color = Color.White,
                fontSize = 34.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (main.name != null) {
                Text(PhoneUtils.display(main.number), color = Color(0xFFCCCCCC), fontSize = 16.sp)
            }
            Spacer(Modifier.height(8.dp))
            StatusText(main)

            Spacer(Modifier.weight(1f))

            if (main.isRinging) {
                RingingControls(
                    onDecline = { CallManager.reject(main.call) },
                    onAnswer = { CallManager.answer(main.call) },
                    onSms = { showReplies = true },
                )
                if (showReplies) {
                    QuickReplyDialog(
                        replies = remember { AppSettings.get(context).quickReplyList() },
                        onPick = { text ->
                            showReplies = false
                            CallManager.rejectWithMessage(main.call, text)
                        },
                        onDismiss = { showReplies = false },
                    )
                }
            } else {
                if (keypad) {
                    DtmfPad { CallManager.dtmf(main.call, it) }
                    Spacer(Modifier.height(16.dp))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    RoundControl(
                        icon = if (audio.muted) Icons.Filled.MicOff else Icons.Filled.Mic,
                        label = "Mute",
                        selected = audio.muted,
                        onClick = { CallManager.toggleMute() },
                    )
                    RoundControl(
                        icon = Icons.Filled.Dialpad,
                        label = "Keypad",
                        selected = keypad,
                        onClick = { keypad = !keypad },
                    )
                    RoundControl(
                        icon = Icons.Filled.VolumeUp,
                        label = "Speaker",
                        selected = audio.speaker,
                        onClick = { CallManager.setSpeaker(!audio.speaker) },
                    )
                    RoundControl(
                        icon = if (main.isHolding) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        label = if (main.isHolding) "Resume" else "Hold",
                        selected = main.isHolding,
                        enabled = main.isActive || main.isHolding,
                        onClick = { CallManager.toggleHold(main.call) },
                    )
                }
                Spacer(Modifier.height(28.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(64.dp)
                        .clip(RoundedCornerShape(32.dp))
                        .background(CallRed)
                        .clickable { CallManager.hangup(main.call) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.CallEnd, contentDescription = "End call", tint = Color.White, modifier = Modifier.size(30.dp))
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatusText(ui: CallManager.CallUi) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(ui.state) {
        while (ui.isActive) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val text = when (ui.state) {
        Call.STATE_RINGING -> "Incoming call"
        Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_NEW -> "Calling…"
        Call.STATE_SELECT_PHONE_ACCOUNT -> "Choosing SIM…"
        Call.STATE_ACTIVE -> {
            val secs = if (ui.connectTimeMillis > 0) ((now - ui.connectTimeMillis) / 1000).coerceAtLeast(0) else 0
            "%02d:%02d".format(secs / 60, secs % 60)
        }
        Call.STATE_HOLDING -> "On hold"
        else -> "Call ended"
    }
    Text(text, color = Color(0xFFE0E0E0), fontSize = 18.sp)
}

@Composable
private fun OtherCallBanner(other: CallManager.CallUi) {
    val label = other.name ?: PhoneUtils.display(other.number).ifBlank { "Unknown" }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x33FFFFFF))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (other.isHolding) "On hold: $label" else label,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (other.isHolding) {
            Text(
                "Swap",
                color = CallGreen,
                fontSize = 16.sp,
                modifier = Modifier.clickable { CallManager.swap() }.padding(8.dp),
            )
        }
    }
}

@Composable
private fun RingingControls(onDecline: () -> Unit, onAnswer: () -> Unit, onSms: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            BigRoundButton(CallRed, Icons.Filled.CallEnd, "Decline", onDecline)
            BigRoundButton(CallGreen, Icons.Filled.Call, "Answer", onAnswer)
        }
        Spacer(Modifier.height(24.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0x33FFFFFF))
                .clickable(onClick = onSms)
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text("SMS reply", color = Color.White, fontSize = 15.sp)
        }
    }
}

/** Pick a ready-made text (or write one) to send while declining the call. */
@Composable
private fun QuickReplyDialog(replies: List<String>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var custom by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Decline with a message") },
        text = {
            Column {
                replies.forEach { reply ->
                    Text(
                        reply,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(reply) }
                            .padding(vertical = 12.dp),
                    )
                }
                OutlinedTextField(
                    value = custom,
                    onValueChange = { custom = it },
                    placeholder = { Text("Write your own") },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(custom.trim()) }, enabled = custom.isNotBlank()) { Text("Send") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun BigRoundButton(color: Color, icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(76.dp).clip(CircleShape).background(color).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = desc, tint = Color.White, modifier = Modifier.size(34.dp))
    }
}

@Composable
private fun RoundControl(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(if (selected) Color.White else Color(0x33FFFFFF))
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = when {
                    !enabled -> Color(0x66FFFFFF)
                    selected -> Color.Black
                    else -> Color.White
                },
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = Color(0xFFDDDDDD), fontSize = 12.sp)
    }
}

@Composable
private fun DtmfPad(onKey: (Char) -> Unit) {
    val rows = listOf("123", "456", "789", "*0#")
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                row.forEach { ch ->
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(Color(0x33FFFFFF))
                            .clickable { onKey(ch) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(ch.toString(), color = Color.White, fontSize = 24.sp)
                    }
                }
            }
        }
    }
}
