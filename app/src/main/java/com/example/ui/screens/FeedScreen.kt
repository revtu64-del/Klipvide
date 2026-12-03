package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Post
import com.example.data.model.PostComment
import com.example.data.model.PublicProfile
import com.example.data.model.UiState
import com.example.ui.components.AvatarBadge
import com.example.ui.components.ClipVisualStage
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SmokedCharcoal
import com.example.ui.theme.SurfaceStroke
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.util.MediaUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FeedScreen(
    currentUserId: String,
    feedState: UiState<List<Post>>,
    likedPostIds: Set<String>,
    followingIds: Set<String>,
    commentsState: UiState<List<PostComment>>,
    discoverableProfiles: List<PublicProfile>,
    focusedPostId: String?,
    onClearFocusedPost: () -> Unit,
    onToggleLike: (Post, Boolean) -> Unit,
    onToggleFollow: (targetId: String, targetName: String, isFollowing: Boolean) -> Unit,
    onOpenComments: (Post) -> Unit,
    onDismissComments: () -> Unit,
    onSubmitComment: (Post, String, () -> Unit) -> Unit,
    onSharePostToUser: (Post, PublicProfile) -> Unit,
    onDeletePost: (String) -> Unit,
    onOpenCreateClip: () -> Unit
) {
    var selectedFeedTab by remember { mutableIntStateOf(1) } // 0 = Mengikuti, 1 = Untukmu
    var activeCommentPost by remember { mutableStateOf<Post?>(null) }
    var activeSharePost by remember { mutableStateOf<Post?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        when (feedState) {
            UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ElectricCoral)
                }
            }
            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Gagal memuat feed",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = feedState.message,
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary),
                        textAlign = TextAlign.Center
                    )
                }
            }
            is UiState.Success -> {
                val allPosts = feedState.data
                val visiblePosts = remember(allPosts, selectedFeedTab, followingIds) {
                    if (selectedFeedTab == 0) {
                        allPosts.filter { it.authorId in followingIds || it.authorId == currentUserId }
                    } else {
                        allPosts
                    }
                }

                if (visiblePosts.isEmpty()) {
                    EmptyFeedState(
                        isFollowingTab = selectedFeedTab == 0,
                        onSwitchToForYou = { selectedFeedTab = 1 },
                        onOpenCreateClip = onOpenCreateClip
                    )
                } else {
                    val pagerState = rememberPagerState(pageCount = { visiblePosts.size })

                    LaunchedEffect(focusedPostId, visiblePosts) {
                        if (!focusedPostId.isNullOrBlank()) {
                            val idx = visiblePosts.indexOfFirst { it.id == focusedPostId }
                            if (idx >= 0) {
                                pagerState.scrollToPage(idx)
                                onClearFocusedPost()
                            }
                        }
                    }

                    VerticalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("feed_vertical_pager"),
                        key = { index -> visiblePosts[index].id }
                    ) { pageIndex ->
                        val post = visiblePosts[pageIndex]
                        val isLiked = post.id in likedPostIds
                        val isFollowing = post.authorId in followingIds
                        val isCurrentPage = pagerState.currentPage == pageIndex

                        FeedClipPage(
                            post = post,
                            currentUserId = currentUserId,
                            isCurrentPage = isCurrentPage,
                            isLiked = isLiked,
                            isFollowing = isFollowing,
                            onToggleLike = { onToggleLike(post, isLiked) },
                            onDoubleTapLike = {
                                if (!isLiked) onToggleLike(post, false)
                            },
                            onToggleFollow = {
                                onToggleFollow(post.authorId, post.authorName, isFollowing)
                            },
                            onCommentClick = {
                                activeCommentPost = post
                                onOpenComments(post)
                            },
                            onShareClick = { activeSharePost = post },
                            onDeleteClick = { onDeletePost(post.id) }
                        )
                    }
                }
            }
        }

        // Top floating TikTok-style tab switcher ("Mengikuti" | "Untukmu")
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FeedTopTab(
                label = "Mengikuti",
                selected = selectedFeedTab == 0,
                onClick = { selectedFeedTab = 0 },
                modifier = Modifier.testTag("tab_following")
            )
            Box(
                modifier = Modifier
                    .size(width = 1.dp, height = 14.dp)
                    .background(Color.White.copy(alpha = 0.25f))
            )
            FeedTopTab(
                label = "Untukmu",
                selected = selectedFeedTab == 1,
                onClick = { selectedFeedTab = 1 },
                modifier = Modifier.testTag("tab_for_you")
            )
        }
    }

    activeCommentPost?.let { post ->
        CommentsBottomSheet(
            post = post,
            commentsState = commentsState,
            onDismiss = {
                activeCommentPost = null
                onDismissComments()
            },
            onSendComment = { text, clearInput ->
                onSubmitComment(post, text, clearInput)
            }
        )
    }

    activeSharePost?.let { post ->
        ShareToDmBottomSheet(
            post = post,
            currentUserId = currentUserId,
            profiles = discoverableProfiles,
            onDismiss = { activeSharePost = null },
            onSelectRecipient = { recipient ->
                activeSharePost = null
                onSharePostToUser(post, recipient)
            }
        )
    }
}

@Composable
private fun FeedTopTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.65f)
            )
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(28.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(if (selected) Color.White else Color.Transparent)
        )
    }
}

@Composable
private fun FeedClipPage(
    post: Post,
    currentUserId: String,
    isCurrentPage: Boolean,
    isLiked: Boolean,
    isFollowing: Boolean,
    onToggleLike: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onToggleFollow: () -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    var isPlaying by remember(post.id) { mutableStateOf(true) }
    var showHeartBurst by remember { mutableStateOf(false) }
    var clipProgress by remember(post.id) { mutableFloatStateOf(0f) }
    val heartScale = remember { Animatable(0.4f) }
    val scope = rememberCoroutineScope()

    // Simulated smooth 12-second clip loop playback progress bar when active & playing
    LaunchedEffect(isCurrentPage, isPlaying, post.id) {
        while (isCurrentPage && isPlaying) {
            delay(50L)
            clipProgress = (clipProgress + 0.0042f) % 1f
        }
    }

    val discTransition = rememberInfiniteTransition(label = "vinyl")
    val discRotation by discTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "discRotation"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(post.id) {
                detectTapGestures(
                    onTap = { isPlaying = !isPlaying },
                    onDoubleTap = {
                        onDoubleTapLike()
                        showHeartBurst = true
                        scope.launch {
                            heartScale.snapTo(0.4f)
                            heartScale.animateTo(1.3f, spring(dampingRatio = 0.45f))
                            delay(420L)
                            showHeartBurst = false
                        }
                    }
                )
            }
    ) {
        ClipVisualStage(
            mediaPreset = post.mediaPreset,
            mediaBase64 = post.mediaBase64,
            isPlaying = isCurrentPage && isPlaying
        )

        // Pause indicator in center
        AnimatedVisibility(
            visible = !isPlaying,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Lanjutkan klip",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(44.dp)
                )
            }
        }

        // Double-tap heart burst
        AnimatedVisibility(
            visible = showHeartBurst,
            enter = fadeIn() + scaleIn(initialScale = 0.5f),
            exit = fadeOut() + scaleOut(targetScale = 1.4f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = ElectricCoral,
                modifier = Modifier.size(104.dp)
            )
        }

        // Bottom-left creator & caption metadata
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.78f)
                .padding(start = 16.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = post.authorHandle.ifBlank { "@${post.authorName}" },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                )
                if (post.authorId != currentUserId) {
                    Surface(
                        color = if (isFollowing) Color.White.copy(alpha = 0.16f) else ElectricCoral,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable(onClick = onToggleFollow)
                    ) {
                        Text(
                            text = if (isFollowing) "Mengikuti" else "Ikuti",
                            style = MaterialTheme.typography.labelSmall.copy(color = Color.White),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Text(
                text = post.caption,
                style = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (post.hashtags.isNotEmpty()) {
                Text(
                    text = post.hashtags.joinToString(" ") { "#$it" },
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = CyberCyan,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = post.musicTitle,
                    style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.9f)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Right-side TikTok action rail
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(contentAlignment = Alignment.BottomCenter) {
                AvatarBadge(
                    displayName = post.authorName,
                    avatarPreset = post.authorAvatarPreset,
                    photoUrl = post.authorPhotoUrl,
                    size = 48.dp,
                    borderColor = Color.White
                )
                if (post.authorId != currentUserId) {
                    Box(
                        modifier = Modifier
                            .offset(y = 8.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (isFollowing) CyberCyan else ElectricCoral)
                            .clickable(onClick = onToggleFollow),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFollowing) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = if (isFollowing) "Sudah mengikuti" else "Ikuti kreator",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Like button
            FeedActionButton(
                icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                tint = if (isLiked) ElectricCoral else Color.White,
                count = MediaUtils.formatCompactCount(post.likesCount),
                contentDesc = "Suka klip",
                onClick = onToggleLike,
                modifier = Modifier.testTag("like_button_${post.id}")
            )

            // Comment button
            FeedActionButton(
                icon = Icons.Rounded.ChatBubble,
                tint = Color.White,
                count = MediaUtils.formatCompactCount(post.commentsCount),
                contentDesc = "Buka komentar",
                onClick = onCommentClick,
                modifier = Modifier.testTag("comment_button_${post.id}")
            )

            // Share to DM button
            FeedActionButton(
                icon = Icons.AutoMirrored.Rounded.Reply,
                tint = Color.White,
                count = MediaUtils.formatCompactCount(post.sharesCount),
                contentDesc = "Kirim lewat pesan pribadi",
                onClick = onShareClick,
                modifier = Modifier.testTag("share_button_${post.id}")
            )

            if (post.authorId == currentUserId) {
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Hapus klip",
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Spinning vinyl music disc
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .rotate(if (isCurrentPage && isPlaying) discRotation else 0f)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFF34344A), Color(0xFF101018))
                        )
                    )
                    .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                AvatarBadge(
                    displayName = post.authorName,
                    avatarPreset = post.authorAvatarPreset,
                    photoUrl = post.authorPhotoUrl,
                    size = 20.dp
                )
            }
        }

        // Ultra-thin animated playback progress bar at bottom edge
        LinearProgressIndicator(
            progress = { clipProgress },
            color = ElectricCoral,
            trackColor = Color.White.copy(alpha = 0.18f),
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(2.5.dp)
        )
    }
}

@Composable
private fun FeedActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    count: String,
    contentDesc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = tint,
            modifier = Modifier.size(32.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = count,
            style = MaterialTheme.typography.labelSmall.copy(
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}

@Composable
private fun EmptyFeedState(
    isFollowingTab: Boolean,
    onSwitchToForYou: () -> Unit,
    onOpenCreateClip: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.VideoLibrary,
            contentDescription = null,
            tint = CyberCyan,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = if (isFollowingTab) "Belum ada klip dari yang diikuti" else "Feed masih kosong",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isFollowingTab) "Jelajahi tab Untukmu dan ikuti kreator favoritmu." else "Jadilah yang pertama mempublikasikan klip baru!",
            style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = if (isFollowingTab) onSwitchToForYou else onOpenCreateClip,
            colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral)
        ) {
            Text(if (isFollowingTab) "Buka Untukmu" else "Buat Klip")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommentsBottomSheet(
    post: Post,
    commentsState: UiState<List<PostComment>>,
    onDismiss: () -> Unit,
    onSendComment: (String, () -> Unit) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var commentText by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SmokedCharcoal,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 360.dp, max = 540.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Komentar (${post.commentsCount})",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup komentar")
                }
            }

            HorizontalDivider(color = SurfaceStroke)

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (commentsState) {
                    UiState.Loading -> {
                        CircularProgressIndicator(
                            color = ElectricCoral,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    is UiState.Error -> {
                        Text(
                            text = commentsState.message,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    is UiState.Success -> {
                        if (commentsState.data.isEmpty()) {
                            Text(
                                text = "Belum ada komentar. Mulai percakapan pertama!",
                                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary),
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(commentsState.data, key = { it.id }) { comment ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        AvatarBadge(
                                            displayName = comment.authorName,
                                            avatarPreset = "cyan",
                                            size = 34.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = comment.authorName,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        color = TextSecondary,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                )
                                                Text(
                                                    text = MediaUtils.formatRelativeTime(comment.createdAt),
                                                    style = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = comment.text,
                                                style = MaterialTheme.typography.bodyMedium.copy(color = Color.White)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) {
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { if (it.length <= 300) commentText = it },
                    placeholder = { Text("Tulis komentar...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCoral,
                        unfocusedBorderColor = SurfaceStroke,
                        focusedContainerColor = ElevatedSlate,
                        unfocusedContainerColor = ElevatedSlate
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("comment_input")
                )
                IconButton(
                    onClick = {
                        val trimmed = commentText.trim()
                        if (trimmed.isNotEmpty()) {
                            onSendComment(trimmed) { commentText = "" }
                        }
                    },
                    enabled = commentText.isNotBlank(),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (commentText.isNotBlank()) ElectricCoral else ElevatedSlate)
                        .testTag("send_comment_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Kirim komentar",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareToDmBottomSheet(
    post: Post,
    currentUserId: String,
    profiles: List<PublicProfile>,
    onDismiss: () -> Unit,
    onSelectRecipient: (PublicProfile) -> Unit
) {
    val others = remember(profiles, currentUserId) {
        profiles.filter { it.userId != currentUserId }
    }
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
                text = "Bagikan Klip ke Pesan Pribadi",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            if (others.isEmpty()) {
                Text(
                    text = "Belum ada pengguna lain yang terdaftar untuk menerima DM. Undang teman masuk dengan akun Google mereka di KlipVibe!",
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(others, key = { it.userId }) { user ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ElevatedSlate)
                                .clickable { onSelectRecipient(user) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarBadge(
                                displayName = user.displayName,
                                avatarPreset = user.avatarPreset,
                                photoUrl = user.photoUrl,
                                size = 42.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.displayName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "@${user.username}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                                )
                            }
                            Surface(
                                color = ElectricCoral,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "Kirim",
                                    style = MaterialTheme.typography.labelMedium.copy(color = Color.White),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
