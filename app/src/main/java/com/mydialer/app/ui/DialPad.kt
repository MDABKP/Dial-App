package com.mydialer.app.ui

import android.media.AudioManager
import android.media.ToneGenerator
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Voicemail
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mydialer.app.data.AppSettings

private data class PadKeyDef(val digit: String, val letters: String)

private val keyRows = listOf(
    listOf(PadKeyDef("1", ""), PadKeyDef("2", "ABC"), PadKeyDef("3", "DEF")),
    listOf(PadKeyDef("4", "GHI"), PadKeyDef("5", "JKL"), PadKeyDef("6", "MNO")),
    listOf(PadKeyDef("7", "PQRS"), PadKeyDef("8", "TUV"), PadKeyDef("9", "WXYZ")),
    listOf(PadKeyDef("*", ","), PadKeyDef("0", "+"), PadKeyDef("#", ";")),
)

private val KeyHeight = 55.dp

private fun dtmfTone(digit: String): Int? = when (digit) {
    "0" -> ToneGenerator.TONE_DTMF_0
    "1" -> ToneGenerator.TONE_DTMF_1
    "2" -> ToneGenerator.TONE_DTMF_2
    "3" -> ToneGenerator.TONE_DTMF_3
    "4" -> ToneGenerator.TONE_DTMF_4
    "5" -> ToneGenerator.TONE_DTMF_5
    "6" -> ToneGenerator.TONE_DTMF_6
    "7" -> ToneGenerator.TONE_DTMF_7
    "8" -> ToneGenerator.TONE_DTMF_8
    "9" -> ToneGenerator.TONE_DTMF_9
    "*" -> ToneGenerator.TONE_DTMF_S
    "#" -> ToneGenerator.TONE_DTMF_P
    else -> null
}

/**
 * The always-open dial pad panel. Drag the handle down (or press the keypad button) to hide it.
 * Long-press: 0 = "+", 1 = voicemail, 2-9 = speed dial.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialPad(
    number: String,
    simBadge: String?,
    onNumberChange: (String) -> Unit,
    onCall: () -> Unit,
    onHide: () -> Unit,
    onSpeedDial: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val tone = remember { runCatching { ToneGenerator(AudioManager.STREAM_DTMF, 80) }.getOrNull() }
    DisposableEffect(Unit) { onDispose { tone?.release() } }

    fun feedback(digit: String) {
        if (AppSettings.hapticKeys) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (AppSettings.keyTones) dtmfTone(digit)?.let { runCatching { tone?.startTone(it, 120) } }
    }

    val panelShape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(panelShape)
            .background(
                Brush.verticalGradient(
                    listOf(DialColors.panelTop, MaterialTheme.colorScheme.background),
                ),
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Drag handle: swipe down to hide the pad.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .pointerInput(Unit) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = { if (total > 30f) onHide() },
                        onDragCancel = {},
                        onVerticalDrag = { _, dy -> total += dy },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(width = 40.dp, height = 4.dp).clip(CircleShape).background(DialColors.handle),
            )
        }

        // Typed number (only takes space while something is typed).
        if (number.isNotEmpty()) {
            Text(
                text = number,
                fontSize = when {
                    number.length > 16 -> 22.sp
                    number.length > 12 -> 28.sp
                    else -> 36.sp
                },
                fontWeight = FontWeight.Light,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 27.dp, end = 27.dp, top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            keyRows.forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    row.forEach { key ->
                        PadKey(
                            key = key,
                            modifier = Modifier.weight(1f),
                            onTap = {
                                feedback(key.digit)
                                onNumberChange(number + key.digit)
                            },
                            onHold = when (key.digit) {
                                "0" -> {
                                    { feedback("0"); onNumberChange("$number+") }
                                }
                                "*", "#" -> null
                                else -> {
                                    { feedback(key.digit); onSpeedDial(key.digit) }
                                }
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(KeyHeight)
                        .clip(CircleShape)
                        .background(DialColors.key)
                        .combinedClickable(onClick = onHide),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Dialpad, contentDescription = "Hide dial pad", modifier = Modifier.size(26.dp))
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(KeyHeight)
                        .clip(CircleShape)
                        .background(CallGreen)
                        .combinedClickable(onClick = onCall),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(width = 40.dp, height = 36.dp)) {
                        Icon(
                            Icons.Filled.Call,
                            contentDescription = "Call",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp).align(Alignment.BottomStart),
                        )
                        if (simBadge != null) {
                            Text(
                                simBadge,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.TopEnd),
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(KeyHeight)
                        .clip(CircleShape)
                        .background(DialColors.key)
                        .combinedClickable(
                            onClick = { onNumberChange(number.dropLast(1)) },
                            onLongClick = { onNumberChange("") },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Delete")
                }
            }
        }
        Box(Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PadKey(
    key: PadKeyDef,
    modifier: Modifier,
    onTap: () -> Unit,
    onHold: (() -> Unit)?,
) {
    Box(
        modifier = modifier
            .height(KeyHeight)
            .clip(CircleShape)
            .background(DialColors.key)
            .combinedClickable(onClick = onTap, onLongClick = onHold),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (key.digit == "*") {
                // The asterisk glyph sits high in the font; enlarge and nudge it so it looks centred like the digits.
                Text(
                    "*",
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Light,
                    lineHeight = 32.sp,
                    modifier = Modifier.offset(y = 7.dp),
                )
            } else {
                Text(key.digit, fontSize = 32.sp, fontWeight = FontWeight.Light, lineHeight = 32.sp)
            }
            if (key.digit == "1") {
                Icon(
                    Icons.Filled.Voicemail,
                    contentDescription = "Voicemail",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
            } else if (key.letters.isNotEmpty()) {
                Text(
                    key.letters,
                    fontSize = 11.sp,
                    lineHeight = 12.sp,
                    letterSpacing = 0.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
