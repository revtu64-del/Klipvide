package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.WarmAmber
import com.example.util.MediaUtils

@Composable
fun AvatarBadge(
    displayName: String,
    avatarPreset: String,
    photoUrl: String? = null,
    size: Dp = 44.dp,
    borderColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val gradientColors = remember(avatarPreset) {
        when (avatarPreset) {
            "cyan" -> listOf(CyberCyan, NeonViolet)
            "violet" -> listOf(NeonViolet, ElectricCoral)
            "amber" -> listOf(WarmAmber, ElectricCoral)
            "emerald" -> listOf(EmeraldLive, CyberCyan)
            else -> listOf(ElectricCoral, NeonViolet)
        }
    }
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "K"

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(gradientColors))
            .then(
                if (borderColor != null) Modifier.border(2.dp, borderColor, CircleShape)
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        )
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = "Foto profil $displayName",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        }
    }
}

@Composable
fun ClipVisualStage(
    mediaPreset: String,
    mediaBase64: String?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val customBitmap = remember(mediaBase64) {
        MediaUtils.decodeBase64ToBitmap(mediaBase64)
    }

    val drawableRes = remember(mediaPreset) {
        when (mediaPreset) {
            "neon_city" -> R.drawable.img_clip_neon_city
            "street_dance" -> R.drawable.img_clip_street_dance
            "latte_art" -> R.drawable.img_clip_latte_art
            "mountain_sunrise" -> R.drawable.img_clip_mountain_sunrise
            else -> null
        }
    }

    val transition = rememberInfiniteTransition(label = "ken_burns")
    val zoom by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isPlaying) 1.09f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "zoom"
    )

    Box(modifier = modifier.fillMaxSize()) {
        when {
            customBitmap != null -> {
                Image(
                    bitmap = customBitmap.asImageBitmap(),
                    contentDescription = "Klip visual pengguna",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(if (isPlaying) zoom else 1.0f)
                )
            }
            drawableRes != null -> {
                Image(
                    painter = painterResource(id = drawableRes),
                    contentDescription = "Klip visual $mediaPreset",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(if (isPlaying) zoom else 1.0f)
                )
            }
            else -> {
                val gradient = when (mediaPreset) {
                    "gradient_cyan" -> listOf(Color(0xFF021B2D), Color(0xFF005F73), CyberCyan.copy(alpha = 0.65f))
                    "gradient_violet" -> listOf(Color(0xFF140A29), NeonViolet, ElectricCoral.copy(alpha = 0.7f))
                    else -> listOf(Color(0xFF1A0913), ElectricCoral.copy(alpha = 0.8f), WarmAmber.copy(alpha = 0.5f))
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(gradient))
                        .scale(if (isPlaying) zoom else 1.0f)
                )
            }
        }

        // Top and bottom cinema gradient scrims for crisp legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.55f),
                        0.22f to Color.Transparent,
                        0.60f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.88f)
                    )
                )
        )
    }
}

@Composable
fun PresetThumbnail(
    mediaPreset: String,
    mediaBase64: String?,
    modifier: Modifier = Modifier
) {
    val customBitmap = remember(mediaBase64) { MediaUtils.decodeBase64ToBitmap(mediaBase64) }
    val drawableRes = when (mediaPreset) {
        "neon_city" -> R.drawable.img_clip_neon_city
        "street_dance" -> R.drawable.img_clip_street_dance
        "latte_art" -> R.drawable.img_clip_latte_art
        "mountain_sunrise" -> R.drawable.img_clip_mountain_sunrise
        else -> null
    }
    Box(modifier = modifier) {
        when {
            customBitmap != null -> Image(
                bitmap = customBitmap.asImageBitmap(),
                contentDescription = "Thumbnail klip",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            drawableRes != null -> Image(
                painter = painterResource(id = drawableRes),
                contentDescription = "Thumbnail klip",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            else -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(ElectricCoral, NeonViolet)))
                    .padding(8.dp)
            )
        }
    }
}
