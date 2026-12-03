package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.SocialRepository
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.authStateFlow
import com.example.data.model.AppNotification
import com.example.data.model.Conversation
import com.example.data.model.NotificationKind
import com.example.data.model.UiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreateClipSheet
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.KlipVibeTheme
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SmokedCharcoal
import com.example.ui.theme.SurfaceStroke
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.SocialViewModel
import com.example.util.NotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

enum class MainTab {
    FEED,
    MESSAGES,
    NOTIFICATIONS,
    PROFILE
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationHelper.ensureChannel(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.parseColor("#0A0A10"))
        )
        setContent {
            KlipVibeTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            KlipVibeMainScaffold(currentUserId = user.uid)
        }
    }
}

@Composable
fun KlipVibeMainScaffold(currentUserId: String) {
    val context = LocalContext.current
    val viewModel: SocialViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SocialViewModel(SocialRepository(db), currentUserId)
            }
        }
    )

    val feedState by viewModel.feedState.collectAsStateWithLifecycle()
    val likedPostIds by viewModel.likedPostIds.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val followerIds by viewModel.followerIds.collectAsStateWithLifecycle()
    val profilesState by viewModel.profilesState.collectAsStateWithLifecycle()
    val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val commentsState by viewModel.commentsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val liveBanner by viewModel.liveBanner.collectAsStateWithLifecycle()
    val systemNotificationEvent by viewModel.systemNotificationEvent.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(MainTab.FEED) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var activeConversation by remember { mutableStateOf<Conversation?>(null) }
    var focusedPostId by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Keep activeConversation metadata synced with live snapshots
    LaunchedEffect(conversationsState, activeConversation?.id) {
        val currentId = activeConversation?.id ?: return@LaunchedEffect
        val list = (conversationsState as? UiState.Success)?.data ?: return@LaunchedEffect
        list.firstOrNull { it.id == currentId }?.let { updated ->
            activeConversation = updated
        }
    }

    LaunchedEffect(actionError) {
        val err = actionError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(err)
        viewModel.clearError()
    }

    LaunchedEffect(liveBanner?.id) {
        if (liveBanner != null) {
            delay(4200L)
            viewModel.dismissBanner()
        }
    }

    LaunchedEffect(systemNotificationEvent?.id) {
        val event = systemNotificationEvent ?: return@LaunchedEffect
        NotificationHelper.showSystemNotification(context, event)
        viewModel.consumeSystemNotificationEvent()
    }

    if (currentTab != MainTab.FEED && activeConversation == null) {
        BackHandler { currentTab = MainTab.FEED }
    }

    val unreadNotificationsCount = remember(notificationsState) {
        (notificationsState as? UiState.Success)?.data?.count { !it.read } ?: 0
    }
    val unreadMessagesCount = remember(conversationsState, currentUserId) {
        (conversationsState as? UiState.Success)?.data?.count { currentUserId in it.unreadBy } ?: 0
    }
    val discoverableProfiles = remember(profilesState) {
        (profilesState as? UiState.Success)?.data ?: emptyList()
    }
    val allPosts = remember(feedState) {
        (feedState as? UiState.Success)?.data ?: emptyList()
    }
    val myPosts = remember(allPosts, currentUserId) {
        allPosts.filter { it.authorId == currentUserId }
    }

    val handleNotificationTap: (AppNotification) -> Unit = { notif ->
        viewModel.markNotificationRead(notif.id)
        when (notif.kind()) {
            NotificationKind.MESSAGE -> {
                val convList = (conversationsState as? UiState.Success)?.data.orEmpty()
                val match = convList.firstOrNull { it.id == notif.conversationId }
                if (match != null) {
                    activeConversation = match
                    viewModel.selectConversation(match.id)
                }
                currentTab = MainTab.MESSAGES
            }
            NotificationKind.LIKE, NotificationKind.COMMENT -> {
                if (!notif.postId.isNullOrBlank()) {
                    focusedPostId = notif.postId
                }
                activeConversation = null
                currentTab = MainTab.FEED
            }
            NotificationKind.FOLLOW, NotificationKind.WELCOME -> {
                activeConversation = null
                currentTab = MainTab.PROFILE
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        val useNavigationRail = maxWidth >= 720.dp

        Scaffold(
            containerColor = ObsidianVoid,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useNavigationRail && activeConversation == null) {
                    KlipVibeBottomBar(
                        currentTab = currentTab,
                        unreadMessagesCount = unreadMessagesCount,
                        unreadNotificationsCount = unreadNotificationsCount,
                        onSelectTab = { tab ->
                            activeConversation = null
                            viewModel.selectConversation(null)
                            currentTab = tab
                        },
                        onCreateClick = { showCreateSheet = true }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    KlipVibeNavRail(
                        currentTab = currentTab,
                        unreadMessagesCount = unreadMessagesCount,
                        unreadNotificationsCount = unreadNotificationsCount,
                        onSelectTab = { tab ->
                            activeConversation = null
                            viewModel.selectConversation(null)
                            currentTab = tab
                        },
                        onCreateClick = { showCreateSheet = true }
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentTab) {
                        MainTab.FEED -> {
                            FeedScreen(
                                currentUserId = currentUserId,
                                feedState = feedState,
                                likedPostIds = likedPostIds,
                                followingIds = followingIds,
                                commentsState = commentsState,
                                discoverableProfiles = discoverableProfiles,
                                focusedPostId = focusedPostId,
                                onClearFocusedPost = { focusedPostId = null },
                                onToggleLike = { post, liked -> viewModel.toggleLike(post, liked) },
                                onToggleFollow = { targetId, targetName, isFollowing ->
                                    viewModel.toggleFollow(targetId, targetName, isFollowing)
                                },
                                onOpenComments = { post -> viewModel.selectCommentPost(post.id) },
                                onDismissComments = { viewModel.selectCommentPost(null) },
                                onSubmitComment = { post, text, clear ->
                                    viewModel.addComment(post, text, clear)
                                },
                                onSharePostToUser = { post, recipient ->
                                    viewModel.openConversationWith(recipient) { conv ->
                                        viewModel.sendMessage(
                                            conversation = conv,
                                            text = "Lihat klip ini: ${post.caption.take(80)}",
                                            sharedPost = post
                                        ) {
                                            activeConversation = conv
                                            currentTab = MainTab.MESSAGES
                                        }
                                    }
                                },
                                onDeletePost = { postId -> viewModel.deletePost(postId) },
                                onOpenCreateClip = { showCreateSheet = true }
                            )
                        }
                        MainTab.MESSAGES -> {
                            MessagesScreen(
                                currentUserId = currentUserId,
                                conversationsState = conversationsState,
                                profilesState = profilesState,
                                activeConversation = activeConversation,
                                messagesState = messagesState,
                                onOpenConversation = { conv ->
                                    activeConversation = conv
                                    viewModel.selectConversation(conv.id)
                                },
                                onCloseConversation = {
                                    activeConversation = null
                                    viewModel.selectConversation(null)
                                },
                                onStartConversationWithUser = { user ->
                                    viewModel.openConversationWith(user) { conv ->
                                        activeConversation = conv
                                    }
                                },
                                onSendMessage = { conv, text, clear ->
                                    viewModel.sendMessage(conv, text, onSent = clear)
                                },
                                onOpenSharedPost = { postId ->
                                    activeConversation = null
                                    viewModel.selectConversation(null)
                                    focusedPostId = postId
                                    currentTab = MainTab.FEED
                                }
                            )
                        }
                        MainTab.NOTIFICATIONS -> {
                            NotificationsScreen(
                                notificationsState = notificationsState,
                                onNotificationClick = handleNotificationTap,
                                onMarkAllRead = { list -> viewModel.markAllNotificationsRead(list) },
                                onTestLiveNotification = { viewModel.triggerTestRealtimeNotification() }
                            )
                        }
                        MainTab.PROFILE -> {
                            ProfileScreen(
                                currentUserId = currentUserId,
                                profile = myProfile,
                                myPosts = myPosts,
                                followingCount = followingIds.size,
                                followerCount = followerIds.size,
                                onUpdateProfile = { name, user, bio, preset, done ->
                                    viewModel.updateProfile(name, user, bio, preset, done)
                                },
                                onDeletePost = { postId -> viewModel.deletePost(postId) },
                                onOpenPostInFeed = { post ->
                                    focusedPostId = post.id
                                    currentTab = MainTab.FEED
                                }
                            )
                        }
                    }

                    // Live floating real-time notification banner
                    androidx.compose.animation.AnimatedVisibility(
                        visible = liveBanner != null,
                        enter = slideInVertically { -it } + fadeIn(),
                        exit = slideOutVertically { -it } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        liveBanner?.let { banner ->
                            LiveNotificationBanner(
                                notification = banner,
                                onClick = {
                                    viewModel.dismissBanner()
                                    handleNotificationTap(banner)
                                },
                                onDismiss = { viewModel.dismissBanner() }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        CreateClipSheet(
            onDismiss = { showCreateSheet = false },
            onPublish = { caption, music, tags, preset, base64 ->
                viewModel.createPost(caption, music, tags, preset, base64) {
                    showCreateSheet = false
                    currentTab = MainTab.FEED
                }
            }
        )
    }
}

@Composable
private fun LiveNotificationBanner(
    notification: AppNotification,
    onClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = ElevatedSlate,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, EmeraldLive.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("live_notification_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = EmeraldLive,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = notification.senderName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = notification.previewText,
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Tutup notifikasi",
                    tint = TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun KlipVibeBottomBar(
    currentTab: MainTab,
    unreadMessagesCount: Int,
    unreadNotificationsCount: Int,
    onSelectTab: (MainTab) -> Unit,
    onCreateClick: () -> Unit
) {
    NavigationBar(
        containerColor = SmokedCharcoal,
        contentColor = Color.White,
        tonalElevation = 0.dp
    ) {
        NavigationBarItem(
            selected = currentTab == MainTab.FEED,
            onClick = { onSelectTab(MainTab.FEED) },
            icon = {
                Icon(
                    imageVector = if (currentTab == MainTab.FEED) Icons.Rounded.Home else Icons.Outlined.Home,
                    contentDescription = "Beranda"
                )
            },
            label = { Text("Beranda", maxLines = 1) },
            colors = navBarColors(),
            modifier = Modifier.testTag("nav_feed")
        )

        NavigationBarItem(
            selected = currentTab == MainTab.MESSAGES,
            onClick = { onSelectTab(MainTab.MESSAGES) },
            icon = {
                BadgedBox(
                    badge = {
                        if (unreadMessagesCount > 0) {
                            Badge(containerColor = ElectricCoral) {
                                Text(unreadMessagesCount.coerceAtMost(99).toString())
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = if (currentTab == MainTab.MESSAGES) Icons.Rounded.Forum else Icons.Outlined.Forum,
                        contentDescription = "Pesan"
                    )
                }
            },
            label = { Text("Pesan", maxLines = 1) },
            colors = navBarColors(),
            modifier = Modifier.testTag("nav_messages")
        )

        // Center TikTok-inspired dual-accent Create button
        NavigationBarItem(
            selected = false,
            onClick = onCreateClick,
            icon = {
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Brush.horizontalGradient(listOf(CyberCyan, ElectricCoral)))
                        .padding(2.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Buat klip baru",
                        tint = ObsidianVoid,
                        modifier = Modifier.size(22.dp)
                    )
                }
            },
            label = { Text("Buat", maxLines = 1) },
            colors = navBarColors(),
            modifier = Modifier.testTag("nav_create")
        )

        NavigationBarItem(
            selected = currentTab == MainTab.NOTIFICATIONS,
            onClick = { onSelectTab(MainTab.NOTIFICATIONS) },
            icon = {
                BadgedBox(
                    badge = {
                        if (unreadNotificationsCount > 0) {
                            Badge(containerColor = ElectricCoral) {
                                Text(unreadNotificationsCount.coerceAtMost(99).toString())
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = if (currentTab == MainTab.NOTIFICATIONS) {
                            Icons.Rounded.Notifications
                        } else {
                            Icons.Outlined.Notifications
                        },
                        contentDescription = "Notifikasi"
                    )
                }
            },
            label = { Text("Notif", maxLines = 1) },
            colors = navBarColors(),
            modifier = Modifier.testTag("nav_notifications")
        )

        NavigationBarItem(
            selected = currentTab == MainTab.PROFILE,
            onClick = { onSelectTab(MainTab.PROFILE) },
            icon = {
                Icon(
                    imageVector = if (currentTab == MainTab.PROFILE) Icons.Rounded.Person else Icons.Outlined.Person,
                    contentDescription = "Profil"
                )
            },
            label = { Text("Profil", maxLines = 1) },
            colors = navBarColors(),
            modifier = Modifier.testTag("nav_profile")
        )
    }
}

@Composable
private fun KlipVibeNavRail(
    currentTab: MainTab,
    unreadMessagesCount: Int,
    unreadNotificationsCount: Int,
    onSelectTab: (MainTab) -> Unit,
    onCreateClick: () -> Unit
) {
    NavigationRail(
        containerColor = SmokedCharcoal,
        contentColor = Color.White
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        NavigationRailItem(
            selected = currentTab == MainTab.FEED,
            onClick = { onSelectTab(MainTab.FEED) },
            icon = { Icon(Icons.Rounded.Home, contentDescription = "Beranda") },
            label = { Text("Beranda") },
            colors = navRailColors()
        )
        NavigationRailItem(
            selected = currentTab == MainTab.MESSAGES,
            onClick = { onSelectTab(MainTab.MESSAGES) },
            icon = {
                BadgedBox(
                    badge = {
                        if (unreadMessagesCount > 0) {
                            Badge(containerColor = ElectricCoral) { Text(unreadMessagesCount.toString()) }
                        }
                    }
                ) {
                    Icon(Icons.Rounded.Forum, contentDescription = "Pesan")
                }
            },
            label = { Text("Pesan") },
            colors = navRailColors()
        )
        NavigationRailItem(
            selected = false,
            onClick = onCreateClick,
            icon = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.horizontalGradient(listOf(CyberCyan, ElectricCoral))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Buat", tint = Color.White)
                }
            },
            label = { Text("Buat") },
            colors = navRailColors()
        )
        NavigationRailItem(
            selected = currentTab == MainTab.NOTIFICATIONS,
            onClick = { onSelectTab(MainTab.NOTIFICATIONS) },
            icon = {
                BadgedBox(
                    badge = {
                        if (unreadNotificationsCount > 0) {
                            Badge(containerColor = ElectricCoral) { Text(unreadNotificationsCount.toString()) }
                        }
                    }
                ) {
                    Icon(Icons.Rounded.Notifications, contentDescription = "Notifikasi")
                }
            },
            label = { Text("Notif") },
            colors = navRailColors()
        )
        NavigationRailItem(
            selected = currentTab == MainTab.PROFILE,
            onClick = { onSelectTab(MainTab.PROFILE) },
            icon = { Icon(Icons.Rounded.Person, contentDescription = "Profil") },
            label = { Text("Profil") },
            colors = navRailColors()
        )
    }
}

@Composable
private fun navBarColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = Color.White,
    selectedTextColor = Color.White,
    unselectedIconColor = TextMuted,
    unselectedTextColor = TextMuted,
    indicatorColor = ElectricCoral.copy(alpha = 0.22f)
)

@Composable
private fun navRailColors() = NavigationRailItemDefaults.colors(
    selectedIconColor = Color.White,
    selectedTextColor = Color.White,
    unselectedIconColor = TextMuted,
    unselectedTextColor = TextMuted,
    indicatorColor = ElectricCoral.copy(alpha = 0.22f)
)
