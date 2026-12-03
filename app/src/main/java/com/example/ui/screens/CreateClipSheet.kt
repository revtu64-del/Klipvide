package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.PresetThumbnail
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.SmokedCharcoal
import com.example.ui.theme.SurfaceStroke
import com.example.ui.theme.TextSecondary
import com.example.util.MediaUtils
import kotlinx.coroutines.launch

private data class StudioPreset(
    val id: String,
    val label: String
)

private val STUDIO_PRESETS = listOf(
    StudioPreset("neon_city", "Kota Neon"),
    StudioPreset("street_dance", "Tari Studio"),
    StudioPreset("latte_art", "Kopi Pagi"),
    StudioPreset("mountain_sunrise", "Sunrise Bromo"),
    StudioPreset("gradient_coral", "Vibe Coral"),
    StudioPreset("gradient_cyan", "Cyber Cyan")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateClipSheet(
    onDismiss: () -> Unit,
    onPublish: (
        caption: String,
        musicTitle: String,
        hashtags: List<String>,
        mediaPreset: String,
        mediaBase64: String?
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var caption by remember { mutableStateOf("") }
    var musicTitle by remember { mutableStateOf("Audio Asli - KlipVibe") }
    var tagsInput by remember { mutableStateOf("#klipvibe #fyp") }
    var selectedPreset by remember { mutableStateOf("neon_city") }
    var customBase64 by remember { mutableStateOf<String?>(null) }
    var isProcessingImage by remember { mutableStateOf(false) }
    var isPublishing by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isProcessingImage = true
            scope.launch {
                val encoded = MediaUtils.encodeUriToCompactBase64(context, uri)
                if (encoded != null) {
                    customBase64 = encoded
                    selectedPreset = "custom_photo"
                }
                isProcessingImage = false
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SmokedCharcoal,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Buat Klip Baru",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                }
            }

            // Visual preview + Photo Picker
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 86.dp, height = 128.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.5.dp, CyberCyan.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                ) {
                    val customBitmap = remember(customBase64) {
                        MediaUtils.decodeBase64ToBitmap(customBase64)
                    }
                    if (customBitmap != null) {
                        Image(
                            bitmap = customBitmap.asImageBitmap(),
                            contentDescription = "Pratinjau foto",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        PresetThumbnail(
                            mediaPreset = selectedPreset,
                            mediaBase64 = null,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (isProcessingImage) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = CyberCyan)
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Latar Visual Klip",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Pilih foto dari galeri atau gunakan latar studio sinematik.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("pick_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = CyberCyan
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pilih Foto Galeri", color = Color.White)
                    }
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(STUDIO_PRESETS, key = { it.id }) { preset ->
                    val isSelected = selectedPreset == preset.id && customBase64 == null
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                customBase64 = null
                                selectedPreset = preset.id
                            }
                            .padding(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 64.dp, height = 84.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) ElectricCoral else SurfaceStroke,
                                    shape = RoundedCornerShape(10.dp)
                                )
                        ) {
                            PresetThumbnail(
                                mediaPreset = preset.id,
                                mediaBase64 = null,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Terpilih",
                                    tint = ElectricCoral,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (isSelected) Color.White else TextSecondary
                            )
                        )
                    }
                }
            }

            OutlinedTextField(
                value = caption,
                onValueChange = { if (it.length <= 300) caption = it },
                label = { Text("Caption klip") },
                placeholder = { Text("Ceritakan momenmu hari ini...") },
                minLines = 3,
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricCoral,
                    unfocusedBorderColor = SurfaceStroke,
                    focusedContainerColor = ElevatedSlate,
                    unfocusedContainerColor = ElevatedSlate
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_caption_input")
            )

            OutlinedTextField(
                value = musicTitle,
                onValueChange = { if (it.length <= 80) musicTitle = it },
                label = { Text("Musik / Audio") },
                leadingIcon = { Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = CyberCyan) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyberCyan,
                    unfocusedBorderColor = SurfaceStroke,
                    focusedContainerColor = ElevatedSlate,
                    unfocusedContainerColor = ElevatedSlate
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = tagsInput,
                onValueChange = { tagsInput = it },
                label = { Text("Tagar (pisahkan dengan spasi)") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricCoral,
                    unfocusedBorderColor = SurfaceStroke,
                    focusedContainerColor = ElevatedSlate,
                    unfocusedContainerColor = ElevatedSlate
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val tags = tagsInput.split(" ", ",")
                        .map { it.trim().removePrefix("#") }
                        .filter { it.isNotEmpty() }
                        .take(8)
                    isPublishing = true
                    onPublish(caption, musicTitle, tags, selectedPreset, customBase64)
                },
                enabled = caption.isNotBlank() && !isProcessingImage && !isPublishing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCoral,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("publish_clip_button")
            ) {
                if (isPublishing) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White)
                } else {
                    Text(
                        text = "Posting Sekarang",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}
