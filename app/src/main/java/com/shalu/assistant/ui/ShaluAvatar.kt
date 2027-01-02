package com.shalu.assistant.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import com.shalu.assistant.R

@Composable
fun ShaluAvatar(moodOrContext: String, modifier: Modifier = Modifier, description: String = "SHALU portrait") {
    Box(modifier.clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
        Image(painter = painterResource(R.drawable.shalu_avatar_main), contentDescription = description,
            modifier = Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
    }
}
