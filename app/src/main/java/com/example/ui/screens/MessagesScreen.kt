package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.PublicProfile
import com.example.data.model.UiState
import com.example.ui.components.AvatarBadge
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SmokedCharcoal
import com.example.ui.theme.SurfaceStroke
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.util.MediaUtils

@Composable
fun MessagesScreen(
    currentUserId: String,
    conversationsState: UiState<List<Conversation>>,
    profilesState: UiState<List<PublicProfile>>,
    activeConversation: Conversation?,
    messagesState: UiState<List<DirectMessage>>,
    onOpenConversation: (Conversation) -> Unit,
    onCloseConversation: () -> Unit,
    onStartConversationWithUser: (PublicProfile) -> Unit,
    onSendMessage: (Conversation, String, () -> Unit) -> Unit,
    onOpenSharedPost: (String) -> Unit
) {
    if (activeConversation != null) {
        BackHandler { onCloseConversation() }
        ChatDetailView(
            currentUserId = currentUserId,
            conversation = activeConversation,
            messagesState = messagesState,
            onBack = onCloseConversation,
            onSend = { text, clear -> onSendMessage(activeConversation, text, clear) },
            onOpenSharedPost = onOpenSharedPost
        )
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    var showNewChatSheet by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Pesan Pribadi",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Obrolan langsung real-time",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari percakapan...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyberCyan,
                    unfocusedBorderColor = SurfaceStroke,
                    focusedContainerColor = SmokedCharcoal,
                    unfocusedContainerColor = SmokedCharcoal
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            when (conversationsState) {
                UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ElectricCoral)
                    }
                }
                is UiState.Error -> {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = conversationsState.message,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                is UiState.Success -> {
                    val filtered = remember(conversationsState.data, searchQuery, currentUserId) {
                        if (searchQuery.isBlank()) conversationsState.data
                        else conversationsState.data.filter {
                            it.otherUserName(currentUserId).contains(searchQuery, ignoreCase = true) ||
                                it.otherUserHandle(currentUserId).contains(searchQuery, ignoreCase = true) ||
                                it.lastMessage.contains(searchQuery, ignoreCase = true)
                        }
                    }

                    if (filtered.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forum,
                                contentDescription = null,
                                tint = CyberCyan,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Belum ada pesan pribadi",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Ketuk tombol + di pojok kanan bawah untuk memulai obrolan baru dengan kreator lain.",
                                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary),
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 104.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { conv ->
                                val isUnread = currentUserId in conv.unreadBy
                                val otherName = conv.otherUserName(currentUserId)
                                val otherHandle = conv.otherUserHandle(currentUserId)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (isUnread) ElevatedSlate else SmokedCharcoal)
                                        .border(
                                            width = 1.dp,
                                            color = if (isUnread) ElectricCoral.copy(alpha = 0.55f) else SurfaceStroke,
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clickable { onOpenConversation(conv) }
                                        .padding(14.dp)
                                        .testTag("conversation_row_${conv.id}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AvatarBadge(
                                        displayName = otherName,
                                        avatarPreset = "cyan",
                                        size = 48.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = otherName,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = MediaUtils.formatRelativeTime(conv.updatedAt ?: conv.createdAt),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = if (isUnread) ElectricCoral else TextMuted
                                                )
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = conv.lastMessage.ifBlank { otherHandle },
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                color = if (isUnread) Color.White else TextSecondary,
                                                fontWeight = if (isUnread) FontWeight.Medium else FontWeight.Normal
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isUnread) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(ElectricCoral)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showNewChatSheet = true },
            containerColor = ElectricCoral,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 92.dp)
                .testTag("new_chat_fab")
        ) {
            Icon(Icons.Rounded.AddComment, contentDescription = "Pesan baru")
        }
    }

    if (showNewChatSheet) {
        NewChatBottomSheet(
            currentUserId = currentUserId,
            profilesState = profilesState,
            onDismiss = { showNewChatSheet = false },
            onSelectUser = { user ->
                showNewChatSheet = false
                onStartConversationWithUser(user)
            }
        )
    }
}

@Composable
private fun ChatDetailView(
    currentUserId: String,
    conversation: Conversation,
    messagesState: UiState<List<DirectMessage>>,
    onBack: () -> Unit,
    onSend: (String, () -> Unit) -> Unit,
    onOpenSharedPost: (String) -> Unit
) {
    var messageInput by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val otherName = conversation.otherUserName(currentUserId)
    val otherHandle = conversation.otherUserHandle(currentUserId)

    LaunchedEffect(messagesState) {
        if (messagesState is UiState.Success && messagesState.data.isNotEmpty()) {
            listState.animateScrollToItem(messagesState.data.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Chat top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SmokedCharcoal)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("chat_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            AvatarBadge(displayName = otherName, avatarPreset = "cyan", size = 40.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = otherName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = otherHandle,
                    style = MaterialTheme.typography.bodySmall.copy(color = CyberCyan)
                )
            }
        }

        HorizontalDivider(color = SurfaceStroke)

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                UiState.Loading -> {
                    CircularProgressIndicator(
                        color = ElectricCoral,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                is UiState.Error -> {
                    Text(
                        text = messagesState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center).padding(24.dp)
                    )
                }
                is UiState.Success -> {
                    if (messagesState.data.isEmpty()) {
                        Text(
                            text = "Kirim pesan pertama ke $otherName 👋",
                            style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(messagesState.data, key = { it.id }) { msg ->
                                val isMine = msg.senderId == currentUserId
                                MessageBubble(
                                    message = msg,
                                    isMine = isMine,
                                    onOpenSharedPost = onOpenSharedPost
                                )
                            }
                        }
                    }
                }
            }
        }

        // Input row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SmokedCharcoal)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = messageInput,
                onValueChange = { if (it.length <= 1000) messageInput = it },
                placeholder = { Text("Tulis pesan pribadi...") },
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricCoral,
                    unfocusedBorderColor = SurfaceStroke,
                    focusedContainerColor = ElevatedSlate,
                    unfocusedContainerColor = ElevatedSlate
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_message_input")
            )
            IconButton(
                onClick = {
                    val trimmed = messageInput.trim()
                    if (trimmed.isNotEmpty()) {
                        onSend(trimmed) { messageInput = "" }
                    }
                },
                enabled = messageInput.isNotBlank(),
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (messageInput.isNotBlank()) ElectricCoral else ElevatedSlate)
                    .testTag("chat_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Kirim pesan",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: DirectMessage,
    isMine: Boolean,
    onOpenSharedPost: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 290.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isMine) 18.dp else 4.dp,
                        bottomEnd = if (isMine) 4.dp else 18.dp
                    )
                )
                .background(
                    if (isMine) {
                        Brush.linearGradient(listOf(ElectricCoral, Color(0xFFD91E5A)))
                    } else {
                        Brush.linearGradient(listOf(ElevatedSlate, SmokedCharcoal))
                    }
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!message.sharedPostId.isNullOrBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.clickable { onOpenSharedPost(message.sharedPostId) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayCircleOutline,
                                contentDescription = null,
                                tint = CyberCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = message.sharedPostCaption?.ifBlank { "Lihat klip dibagikan" } ?: "Lihat klip",
                                style = MaterialTheme.typography.labelMedium.copy(color = Color.White),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium.copy(color = Color.White)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = MediaUtils.formatRelativeTime(message.createdAt),
            style = MaterialTheme.typography.labelSmall.copy(color = TextMuted),
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewChatBottomSheet(
    currentUserId: String,
    profilesState: UiState<List<PublicProfile>>,
    onDismiss: () -> Unit,
    onSelectUser: (PublicProfile) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SmokedCharcoal,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Mulai Pesan Baru",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            when (profilesState) {
                UiState.Loading -> CircularProgressIndicator(color = ElectricCoral)
                is UiState.Error -> Text(profilesState.message, color = MaterialTheme.colorScheme.error)
                is UiState.Success -> {
                    val others = profilesState.data.filter { it.userId != currentUserId }
                    if (others.isEmpty()) {
                        Surface(
                            color = ElevatedSlate,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Belum ada kreator lain yang masuk ke aplikasi ini. Saat teman Anda masuk dengan akun Google mereka, mereka akan otomatis muncul di sini untuk diajak mengobrol!",
                                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary),
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(others, key = { it.userId }) { profile ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(ElevatedSlate)
                                        .clickable { onSelectUser(profile) }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AvatarBadge(
                                        displayName = profile.displayName,
                                        avatarPreset = profile.avatarPreset,
                                        photoUrl = profile.photoUrl,
                                        size = 44.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(profile.displayName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "@${profile.username}",
                                            style = MaterialTheme.typography.bodySmall.copy(color = CyberCyan)
                                        )
                                    }
                                    Text(
                                        text = "Chat",
                                        style = MaterialTheme.typography.labelLarge.copy(color = ElectricCoral)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
