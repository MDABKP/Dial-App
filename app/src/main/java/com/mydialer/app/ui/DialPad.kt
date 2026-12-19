package com.mydialer.app.ui

import android.media.AudioManager
import android.media.ToneGenerator
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Voicemail
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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

private class Key(val digit: String, val letters: String)

private val keyRows = listOf(
    listOf(Key("1", ""), Key("2", "ABC"), Key("3", "DEF")),
    listOf(Key("4", "GHI"), Key("5", "JKL"), Key("6", "MNO")),
    listOf(Key("7", "PQRS"), Key("8", "TUV"), Key("9", "WXYZ")),
    listOf(Key("*", ","), Key("0", "+"), Key("#", ";")),
)

private fun toneFor(digit: String): Int = when (digit) {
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
    else -> ToneGenerator.TONE_DTMF_P
}

/**
 * The bottom dial pad panel: rounded top, drag handle, pill keys, and a bottom row with
 * hide / call / backspace. [bottomSpace] is the room kept free for the floating tab pill.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialPanel(
    number: String,
    simBadge: String?,
    showLetters: Boolean,
    keyTone: Boolean,
    haptic: Boolean,
    onNumberChange: (String) -> Unit,
    onCall: () -> Unit,
    onCallOtherSim: (() -> Unit)?,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val tone = remember { runCatching { ToneGenerator(AudioManager.STREAM_DTMF, 70) }.getOrNull() }
    DisposableEffect(Unit) { onDispose { tone?.release() } }

    fun feedback(digit: String?) {
        if (haptic) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (keyTone && digit != null) tone?.startTone(toneFor(digit), 120)
    }

    val keyColor = MaterialTheme.colorScheme.surfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
        color = Color.Transparent,
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.background),
                    ),
                )
                .padding(horizontal = 27.dp)
                .animateContentSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Drag handle: tap or drag down to hide
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { _, dy -> if (dy > 8f) onHide() }
                    }
                    .clickable(onClick = onHide),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)),
                )
            }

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
                    color = onSurface,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                keyRows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        row.forEach { key ->
                            PadButton(
                                color = keyColor,
                                onClick = {
                                    feedback(key.digit)
                                    onNumberChange(number + key.digit)
                                },
                                onLongClick = if (key.digit == "0") {
                                    {
                                        feedback(null)
                                        onNumberChange("$number+")
                                    }
                                } else {
                                    null
                                },
                            ) {
                                KeyLabel(key, showLetters)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    PadButton(color = keyColor, onClick = onHide) {
                        Icon(Icons.Filled.Dialpad, contentDescription = "Hide dial pad", tint = onSurface)
                    }
                    PadButton(
                        color = CallGreen,
                        onClick = {
                            feedback(null)
                            onCall()
                        },
                        onLongClick = onCallOtherSim,
                    ) {
                        Icon(
                            Icons.Filled.Call,
                            contentDescription = "Call",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp),
                        )
                        if (simBadge != null) {
                            Text(
                                simBadge,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.offset(x = 18.dp, y = (-14).dp),
                            )
                        }
                    }
                    PadButton(
                        color = keyColor,
                        onClick = {
                            feedback(null)
                            onNumberChange(number.dropLast(1))
                        },
                        onLongClick = { onNumberChange("") },
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Delete", tint = onSurface)
                    }
                }
            }

            // Room for the floating Calls / Contacts pill that overlaps the panel
            Spacer(Modifier.navigationBarsPadding().height(80.dp))
        }
    }
}

@Composable
private fun KeyLabel(key: Key, showLetters: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (key.digit == "*") {
            // The asterisk glyph sits high in the font; enlarge and nudge it so it looks centred like the digits.
            Text(
                "*",
                fontSize = 44.sp,
                fontWeight = FontWeight.Light,
                lineHeight = 32.sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.offset(y = 7.dp),
            )
        } else {
            Text(
                key.digit,
                fontSize = 32.sp,
                fontWeight = FontWeight.Light,
                lineHeight = 32.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (key.digit == "1") {
            Icon(
                Icons.Filled.Voicemail,
                contentDescription = "Voicemail",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
            )
        } else if (showLetters && key.letters.isNotEmpty()) {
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowScope.PadButton(
    color: Color,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            .weight(1f)
            .height(55.dp)
            .clip(CircleShape)
            .background(color)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center,
        content = content,
    )
}
