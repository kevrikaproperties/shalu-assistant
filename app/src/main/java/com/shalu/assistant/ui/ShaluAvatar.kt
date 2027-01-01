package com.shalu.assistant.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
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

private fun shaluAvatarSlot(contextMood:String):String {
    val m=contextMood.lowercase()
    val slot=when {
        listOf("happy","joy","great","சந்தோஷ","மகிழ்").any{m.contains(it)} -> 1
        listOf("sad","கவலை","வருத்த","சோகம்").any{m.contains(it)} -> 8
        listOf("angry","கோப").any{m.contains(it)} -> 14
        listOf("tired","சோர்வு","களைப்பு").any{m.contains(it)} -> 21
        listOf("love","romantic","அன்பு").any{m.contains(it)} -> 27
        else -> 3
    }
    return "shalu_avatar_%02d.webp".format(slot)
}

/** Reads user-supplied avatar assets from app/src/main/assets; shows a gentle fallback until supplied. */
@Composable
fun ShaluAvatar(moodOrContext:String, modifier:Modifier=Modifier, description:String="SHALU avatar") {
    val context= LocalContext.current
    val fileName=remember(moodOrContext){shaluAvatarSlot(moodOrContext)}
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue=null,fileName) {
        value=withContext(Dispatchers.IO) {
            runCatching { context.assets.open(fileName).use { BitmapFactory.decodeStream(it) } }.getOrNull()
        }
    }
    if(bitmap!=null) {
        Image(bitmap!!.asImageBitmap(),contentDescription=description,modifier=modifier.clip(CircleShape))
    } else {
        Box(modifier.size(76.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),contentAlignment=Alignment.Center) {
            Text("💗",style=MaterialTheme.typography.headlineMedium)
        }
    }
}
