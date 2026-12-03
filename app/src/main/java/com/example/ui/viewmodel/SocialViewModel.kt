package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.SocialRepository
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.model.AppNotification
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.Post
import com.example.data.model.PostComment
import com.example.data.model.PublicProfile
import com.example.data.model.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SocialViewModel(
    private val repository: SocialRepository,
    val currentUserId: String
) : ViewModel() {

    private val _isSettingUp = MutableStateFlow(true)
    val isSettingUp: StateFlow<Boolean> = _isSettingUp.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _liveBanner = MutableStateFlow<AppNotification?>(null)
    val liveBanner: StateFlow<AppNotification?> = _liveBanner.asStateFlow()

    private val _systemNotificationEvent = MutableStateFlow<AppNotification?>(null)
    val systemNotificationEvent: StateFlow<AppNotification?> = _systemNotificationEvent.asStateFlow()

    private var seenNotificationIds: Set<String>? = null

    init {
        viewModelScope.launch {
            val user = Firebase.auth.currentUser
            if (user != null && user.uid == currentUserId) {
                repository.ensureUserSetup(user)
                    .onFailure { _actionError.value = it.localizedMessage }
            }
            _isSettingUp.value = false
        }
    }

    val myProfile: StateFlow<PublicProfile?> = repository.observeMyProfile(currentUserId)
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing profile", root)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val feedState: StateFlow<UiState<List<Post>>> = repository.observePublicFeed()
        .map<List<Post>, UiState<List<Post>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing feed", root)
            emit(UiState.Error(root.localizedMessage ?: "Gagal memuat feed"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val likedPostIds: StateFlow<Set<String>> = repository.observeLikedPostIds(currentUserId)
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing likes", root)
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val followingIds: StateFlow<Set<String>> = repository.observeFollowingIds(currentUserId)
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing following", root)
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val followerIds: StateFlow<Set<String>> = repository.observeFollowerIds(currentUserId)
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing followers", root)
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val profilesState: StateFlow<UiState<List<PublicProfile>>> = repository.observeDiscoverableProfiles()
        .map<List<PublicProfile>, UiState<List<PublicProfile>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing profiles", root)
            emit(UiState.Error(root.localizedMessage ?: "Gagal memuat daftar kreator"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        repository.observeConversations(currentUserId)
            .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                Log.w(TAG, "Error observing conversations", root)
                emit(UiState.Error(root.localizedMessage ?: "Gagal memuat pesan"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId)
            .map<List<AppNotification>, UiState<List<AppNotification>>> { list ->
                val previousSeen = seenNotificationIds
                val currentIds = list.map { it.id }.toSet()
                if (previousSeen == null) {
                    seenNotificationIds = currentIds
                } else {
                    val newestUnread = list.firstOrNull { !it.read && it.id !in previousSeen }
                    if (newestUnread != null) {
                        _liveBanner.value = newestUnread
                        _systemNotificationEvent.value = newestUnread
                    }
                    seenNotificationIds = currentIds
                }
                UiState.Success(list)
            }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                Log.w(TAG, "Error observing notifications", root)
                emit(UiState.Error(root.localizedMessage ?: "Gagal memuat notifikasi"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val selectedCommentPostId = MutableStateFlow<String?>(null)
    val commentsState: StateFlow<UiState<List<PostComment>>> = selectedCommentPostId
        .flatMapLatest { postId ->
            if (postId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeComments(postId)
                    .map<List<PostComment>, UiState<List<PostComment>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = unwrapFirestoreError(error)
                        Log.w(TAG, "Error observing comments", root)
                        emit(UiState.Error(root.localizedMessage ?: "Gagal memuat komentar"))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val selectedConversationId = MutableStateFlow<String?>(null)
    val messagesState: StateFlow<UiState<List<DirectMessage>>> = selectedConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(convId, currentUserId)
                    .map<List<DirectMessage>, UiState<List<DirectMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = unwrapFirestoreError(error)
                        Log.w(TAG, "Error observing messages", root)
                        emit(UiState.Error(root.localizedMessage ?: "Gagal memuat pesan"))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    fun selectCommentPost(postId: String?) {
        selectedCommentPostId.value = postId
    }

    fun selectConversation(conversationId: String?) {
        selectedConversationId.value = conversationId
        if (!conversationId.isNullOrBlank()) {
            viewModelScope.launch {
                repository.markConversationRead(conversationId)
            }
        }
    }

    fun toggleLike(post: Post, isCurrentlyLiked: Boolean) {
        viewModelScope.launch {
            repository.toggleLike(post, isCurrentlyLiked, myProfile.value)
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun addComment(post: Post, text: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.addComment(post, text, myProfile.value)
                .onSuccess { onSuccess() }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun toggleFollow(targetId: String, targetName: String, isCurrentlyFollowing: Boolean) {
        viewModelScope.launch {
            repository.toggleFollow(targetId, targetName, isCurrentlyFollowing, myProfile.value)
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun createPost(
        caption: String,
        musicTitle: String,
        hashtags: List<String>,
        mediaPreset: String,
        mediaBase64: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            repository.createPost(
                myProfile = myProfile.value,
                caption = caption,
                musicTitle = musicTitle,
                hashtags = hashtags,
                mediaPreset = mediaPreset,
                mediaBase64 = mediaBase64
            ).onSuccess {
                onSuccess()
            }.onFailure {
                _actionError.value = it.localizedMessage ?: "Gagal mempublikasikan klip"
            }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            repository.deletePost(postId)
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun openConversationWith(otherProfile: PublicProfile, onOpened: (Conversation) -> Unit) {
        viewModelScope.launch {
            repository.getOrCreateConversation(myProfile.value, otherProfile)
                .onSuccess { conv ->
                    selectedConversationId.value = conv.id
                    repository.markConversationRead(conv.id)
                    onOpened(conv)
                }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun sendMessage(
        conversation: Conversation,
        text: String,
        sharedPost: Post? = null,
        onSent: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.sendMessage(conversation, text, myProfile.value, sharedPost)
                .onSuccess { onSent() }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun markAllNotificationsRead(notifications: List<AppNotification>) {
        val unreadIds = notifications.filter { !it.read }.map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            repository.markAllNotificationsRead(unreadIds)
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun triggerTestRealtimeNotification() {
        viewModelScope.launch {
            repository.sendTestRealtimeNotification(myProfile.value)
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarPreset: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            repository.updateMyProfile(displayName, username, bio, avatarPreset)
                .onSuccess { onSuccess() }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun dismissBanner() {
        _liveBanner.value = null
    }

    fun consumeSystemNotificationEvent() {
        _systemNotificationEvent.value = null
    }

    fun clearError() {
        _actionError.value = null
    }

    private companion object {
        const val TAG = "SocialViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
