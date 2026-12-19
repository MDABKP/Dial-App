package com.mydialer.app.ui

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val avatarCache = LruCache<String, ImageBitmap>(200)

private val avatarColors = listOf(
    Color(0xFF3F51B5), Color(0xFF009688), Color(0xFFE91E63), Color(0xFFFF9800),
    Color(0xFF795548), Color(0xFF607D8B), Color(0xFF8E24AA), Color(0xFF43A047),
)

@Composable
fun Avatar(name: String, photoUri: String?, size: Dp = 44.dp) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(
        initialValue = photoUri?.let { avatarCache.get(it) },
        photoUri,
    ) {
        if (photoUri == null) {
            value = null
            return@produceState
        }
        val cached = avatarCache.get(photoUri)
        if (cached != null) {
            value = cached
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(photoUri))?.use {
                    BitmapFactory.decodeStream(it)?.asImageBitmap()
                }
            }.getOrNull()
        }?.also { avatarCache.put(photoUri, it) }
    }

    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(CircleShape),
        )
    } else {
        val initial = name.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "#"
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(avatarColors[(name.hashCode() and Int.MAX_VALUE) % avatarColors.size]),
            contentAlignment = Alignment.Center,
        ) {
            Text(initial, color = Color.White, fontSize = (size.value * 0.42f).sp)
        }
    }
}
