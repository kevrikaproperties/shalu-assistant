package com.shalu.assistant.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.shalu.assistant.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class ShaluGesture(val firstSlot: Int) {
    WAVE(1), THINKING(6), LISTENING(11), CARE_HUG(16), HAPPY_CELEBRATE(21), SLEEPY_IDLE(26)
}

/** Stable 30-slot mapping: five visual variations are reserved for each of six gestures. */
private fun shaluAvatarSlot(contextMood: String): String {
    val m = contextMood.lowercase()
    val gesture = when {
        listOf("wave", "hello", "vanakkam", "வணக்கம்", "ஹாய்").any(m::contains) -> ShaluGesture.WAVE
        listOf("think", "thinking", "confused", "யோசனை", "சிந்தி").any(m::contains) -> ShaluGesture.THINKING
        listOf("listen", "listening", "pesu", "கேட்கிறேன்", "கேளு").any(m::contains) -> ShaluGesture.LISTENING
        listOf("care", "hug", "comfort", "sad", "கவலை", "வருத்த", "அன்பு").any(m::contains) -> ShaluGesture.CARE_HUG
        listOf("happy", "joy", "great", "celebrate", "சந்தோஷ", "மகிழ்").any(m::contains) -> ShaluGesture.HAPPY_CELEBRATE
        listOf("sleep", "sleepy", "idle", "tired", "சோர்வு", "தூக்கம்").any(m::contains) -> ShaluGesture.SLEEPY_IDLE
        else -> ShaluGesture.SLEEPY_IDLE
    }
    val variation = (m.hashCode().and(Int.MAX_VALUE) % 5)
    return "shalu_avatar_%02d.webp".format(gesture.firstSlot + variation)
}

/** Loads a supplied avatar asset; the fallback keeps the UI usable until the 30 artwork files are added. */
@Composable
fun ShaluAvatar(moodOrContext: String, modifier: Modifier = Modifier, description: String = "SHALU avatar") {
    val context = LocalContext.current
    val fileName = remember(moodOrContext) { shaluAvatarSlot(moodOrContext) }
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, fileName) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.assets.open(fileName).use { BitmapFactory.decodeStream(it) } }.getOrNull()
        }
    }
    val loadedBitmap = bitmap
    if (loadedBitmap != null) {
        Image(loadedBitmap.asImageBitmap(), contentDescription = description, modifier = modifier.clip(CircleShape))
    } else {
        Box(
            modifier.clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.shalu_avatar_fallback),
                contentDescription = description,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        }
    }
}
