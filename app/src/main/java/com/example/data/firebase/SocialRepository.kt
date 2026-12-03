package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.Follow
import com.example.data.model.NotificationKind
import com.example.data.model.Post
import com.example.data.model.PostComment
import com.example.data.model.PostLike
import com.example.data.model.PublicProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class SocialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    private fun <T> observeQuery(
        path: String,
        queryFlow: () -> Flow<T>
    ): Flow<T> = flow {
        val uid = requireUserId()
        emitAll(
            queryFlow().catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
        )
    }

    fun observePublicFeed(): Flow<List<Post>> = observeQuery("posts") {
        db.collection("posts")
            .whereEqualTo("visibility", "public")
            .limit(50)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
    }

    fun observeLikedPostIds(userId: String): Flow<Set<String>> = observeQuery("post_likes") {
        db.collection("post_likes")
            .whereEqualTo("likerId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(PostLike::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { it.postId }
                    .toSet()
            }
    }

    fun observeFollowingIds(userId: String): Flow<Set<String>> = observeQuery("follows") {
        db.collection("follows")
            .whereEqualTo("followerId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Follow::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { it.targetId }
                    .toSet()
            }
    }

    fun observeFollowerIds(userId: String): Flow<Set<String>> = observeQuery("follows") {
        db.collection("follows")
            .whereEqualTo("targetId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Follow::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { it.followerId }
                    .toSet()
            }
    }

    fun observeComments(postId: String): Flow<List<PostComment>> = observeQuery("posts/$postId/comments") {
        db.collection("posts")
            .document(postId)
            .collection("comments")
            .whereEqualTo("postId", postId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
    }

    fun observeDiscoverableProfiles(): Flow<List<PublicProfile>> = observeQuery("public_profiles") {
        db.collection("public_profiles")
            .whereEqualTo("discoverable", true)
            .limit(50)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.displayName.lowercase(Locale.getDefault()) }
            }
    }

    fun observeMyProfile(userId: String): Flow<PublicProfile?> = observeQuery("public_profiles/$userId") {
        db.collection("public_profiles")
            .document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
    }

    fun observeConversations(userId: String): Flow<List<Conversation>> = observeQuery("conversations") {
        db.collection("conversations")
            .whereArrayContains("participantIds", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
    }

    fun observeMessages(conversationId: String, userId: String): Flow<List<DirectMessage>> =
        observeQuery("conversations/$conversationId/messages") {
            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .whereArrayContains("participantIds", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DirectMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
        }

    fun observeNotifications(userId: String): Flow<List<AppNotification>> = observeQuery("notifications") {
        db.collection("notifications")
            .whereEqualTo("recipientId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
    }

    suspend fun ensureUserSetup(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        return try {
            val publicRef = db.collection("public_profiles").document(uid)
            val publicSnap = publicRef.get().await()
            val displayName = (user.displayName?.trim()?.take(50)).orEmpty().ifBlank { "Kreator KlipVibe" }
            val rawHandle = (user.email?.substringBefore("@") ?: displayName)
                .lowercase(Locale.US)
                .replace(Regex("[^a-z0-9_.]"), "")
                .take(24)
                .ifBlank { "kreator${uid.take(6).lowercase(Locale.US)}" }
            val username = if (rawHandle.length < 2) "kv_$rawHandle" else rawHandle

            if (!publicSnap.exists()) {
                val profilePayload = buildMap<String, Any> {
                    put("userId", uid)
                    put("username", username)
                    put("displayName", displayName)
                    put("bio", "Berbagi klip kreatif dan terhubung di KlipVibe ✨")
                    put("avatarPreset", "coral")
                    user.photoUrl?.toString()?.take(500)?.takeIf { it.isNotBlank() }?.let {
                        put("photoUrl", it)
                    }
                    put("discoverable", true)
                    put("followersCount", 0L)
                    put("followingCount", 0L)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                publicRef.set(profilePayload).await()
            }

            val privateRef = db.collection("users").document(uid)
            val privateSnap = privateRef.get().await()
            if (!privateSnap.exists()) {
                val privatePayload = buildMap<String, Any> {
                    put("userId", uid)
                    user.email?.take(120)?.takeIf { it.isNotBlank() }?.let { put("email", it) }
                    put("displayName", displayName)
                    put("pushAlertsEnabled", true)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                privateRef.set(privatePayload).await()
            }

            // Seed starter clips if the public feed has no posts yet
            val existingFeed = db.collection("posts")
                .whereEqualTo("visibility", "public")
                .limit(1)
                .get()
                .await()
            if (existingFeed.isEmpty) {
                seedStarterClips(uid, displayName, "@$username", user.photoUrl?.toString())
                createNotificationInternal(
                    recipientId = uid,
                    senderId = uid,
                    senderName = "KlipVibe",
                    senderHandle = "@klipvibe",
                    type = NotificationKind.WELCOME,
                    previewText = "Selamat datang! Geser ke atas untuk menonton klip, atau mulai obrolan di tab Pesan."
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "public_profiles/$uid")
            Result.failure(e)
        }
    }

    private suspend fun seedStarterClips(
        authorId: String,
        authorName: String,
        authorHandle: String,
        authorPhotoUrl: String?
    ) {
        val starters = listOf(
            StarterSeed(
                caption = "Suasana malam neon di sudut kota setelah hujan turun. Vibe-nya dapet banget! 🌧️✨",
                musicTitle = "Neon Midnight Drive - Synthwave",
                hashtags = listOf("malamkota", "cinematic", "klipvibe"),
                mediaPreset = "neon_city"
            ),
            StarterSeed(
                caption = "Latihan koreo baru malam ini! Siapa yang mau ikut tantangan duet? 🔥🕺",
                musicTitle = "Cyber Beat Drop 128 BPM - Audio Asli",
                hashtags = listOf("dance", "fyp", "koreografi"),
                mediaPreset = "street_dance"
            ),
            StarterSeed(
                caption = "Ritual pagi: menuang latte art hangat sebelum mulai berkarya ☕️🌞",
                musicTitle = "Kopi Pagi Lo-Fi - Acoustic Mix",
                hashtags = listOf("kopipagi", "latteart", "aesthetic"),
                mediaPreset = "latte_art"
            ),
            StarterSeed(
                caption = "Matahari terbit di atas lautan awan Bromo. Indonesia memang seindah ini! 🌋🌅",
                musicTitle = "Cakrawala Nusantara - Ambient",
                hashtags = listOf("bromo", "travel", "nusantara"),
                mediaPreset = "mountain_sunrise"
            )
        )

        val batch = db.batch()
        starters.forEach { seed ->
            val ref = db.collection("posts").document()
            val payload = buildMap<String, Any> {
                put("authorId", authorId)
                put("authorName", authorName.take(50))
                put("authorHandle", authorHandle.take(32))
                put("authorAvatarPreset", "coral")
                authorPhotoUrl?.take(500)?.takeIf { it.isNotBlank() }?.let {
                    put("authorPhotoUrl", it)
                }
                put("caption", seed.caption)
                put("musicTitle", seed.musicTitle)
                put("hashtags", seed.hashtags)
                put("mediaPreset", seed.mediaPreset)
                put("visibility", "public")
                put("likesCount", 0L)
                put("commentsCount", 0L)
                put("sharesCount", 0L)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            batch.set(ref, payload)
        }
        batch.commit().await()
    }

    suspend fun createPost(
        myProfile: PublicProfile?,
        caption: String,
        musicTitle: String,
        hashtags: List<String>,
        mediaPreset: String,
        mediaBase64: String?
    ): Result<Unit> {
        var docPath = "posts"
        return try {
            val uid = requireUserId()
            val cleanCaption = caption.trim().take(300)
            require(cleanCaption.isNotEmpty()) { "Caption tidak boleh kosong." }
            val cleanMusic = musicTitle.trim().take(80).ifBlank { "Audio Asli - ${myProfile?.displayName ?: "Kreator"}" }
            val cleanTags = hashtags.map { it.trim().removePrefix("#").take(32) }
                .filter { it.isNotEmpty() }
                .take(8)
            val cleanPreset = mediaPreset.trim().take(50).ifBlank { "neon_city" }
            val safeBase64 = mediaBase64?.takeIf { it.length <= 350_000 }

            val authorName = (myProfile?.displayName ?: auth.currentUser?.displayName ?: "Kreator").take(50)
            val rawHandle = (myProfile?.username ?: "kreator").removePrefix("@").take(30)
            val authorHandle = "@$rawHandle".take(32)

            val docRef = db.collection("posts").document()
            docPath = docRef.path
            val payload = buildMap<String, Any> {
                put("authorId", uid)
                put("authorName", authorName)
                put("authorHandle", authorHandle)
                put("authorAvatarPreset", myProfile?.avatarPreset ?: "coral")
                myProfile?.photoUrl?.take(500)?.takeIf { it.isNotBlank() }?.let {
                    put("authorPhotoUrl", it)
                }
                put("caption", cleanCaption)
                put("musicTitle", cleanMusic)
                put("hashtags", cleanTags)
                put("mediaPreset", cleanPreset)
                safeBase64?.let { put("mediaBase64", it) }
                put("visibility", "public")
                put("likesCount", 0L)
                put("commentsCount", 0L)
                put("sharesCount", 0L)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        val docPath = "posts/$postId"
        return try {
            requireUserId()
            require(postId.isNotBlank()) { "ID klip tidak valid." }
            db.collection("posts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(
        post: Post,
        isCurrentlyLiked: Boolean,
        myProfile: PublicProfile?
    ): Result<Unit> {
        val docPath = "posts/${post.id}"
        return try {
            val uid = requireUserId()
            val likeDocId = "${uid}_${post.id}"
            val likeRef = db.collection("post_likes").document(likeDocId)
            val postRef = db.collection("posts").document(post.id)
            val batch = db.batch()

            if (isCurrentlyLiked) {
                batch.delete(likeRef)
                if (post.likesCount > 0L) {
                    batch.update(
                        postRef,
                        mapOf(
                            "likesCount" to FieldValue.increment(-1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            } else {
                batch.set(
                    likeRef,
                    mapOf(
                        "likerId" to uid,
                        "postId" to post.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    postRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()

            if (!isCurrentlyLiked && post.authorId != uid) {
                createNotificationInternal(
                    recipientId = post.authorId,
                    senderId = uid,
                    senderName = (myProfile?.displayName ?: auth.currentUser?.displayName ?: "Pengguna").take(50),
                    senderHandle = "@${(myProfile?.username ?: "pengguna").take(30)}",
                    type = NotificationKind.LIKE,
                    postId = post.id,
                    previewText = post.caption.take(120)
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addComment(
        post: Post,
        text: String,
        myProfile: PublicProfile?
    ): Result<Unit> {
        val docPath = "posts/${post.id}/comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(300)
            require(cleanText.isNotEmpty()) { "Komentar tidak boleh kosong." }
            val senderName = (myProfile?.displayName ?: auth.currentUser?.displayName ?: "Pengguna").take(50)
            val senderHandle = "@${(myProfile?.username ?: "pengguna").removePrefix("@").take(30)}".take(32)

            val commentRef = db.collection("posts").document(post.id).collection("comments").document()
            val postRef = db.collection("posts").document(post.id)

            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "postId" to post.id,
                    "authorId" to uid,
                    "authorName" to senderName,
                    "authorHandle" to senderHandle,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                postRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            if (post.authorId != uid) {
                createNotificationInternal(
                    recipientId = post.authorId,
                    senderId = uid,
                    senderName = senderName,
                    senderHandle = senderHandle,
                    type = NotificationKind.COMMENT,
                    postId = post.id,
                    previewText = cleanText.take(160)
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(
        targetId: String,
        targetName: String,
        isCurrentlyFollowing: Boolean,
        myProfile: PublicProfile?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum masuk"))
        if (uid == targetId) return Result.success(Unit)
        val followId = "${uid}_${targetId}"
        val docPath = "follows/$followId"
        return try {
            val followRef = db.collection("follows").document(followId)
            val myName = (myProfile?.displayName ?: auth.currentUser?.displayName ?: "Pengguna").take(50)
            if (isCurrentlyFollowing) {
                followRef.delete().await()
            } else {
                followRef.set(
                    mapOf(
                        "followerId" to uid,
                        "targetId" to targetId,
                        "followerName" to myName,
                        "targetName" to targetName.take(50).ifBlank { "Kreator" },
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                createNotificationInternal(
                    recipientId = targetId,
                    senderId = uid,
                    senderName = myName,
                    senderHandle = "@${(myProfile?.username ?: "pengguna").removePrefix("@").take(30)}",
                    type = NotificationKind.FOLLOW,
                    previewText = "$myName mulai mengikuti Anda"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun getOrCreateConversation(
        myProfile: PublicProfile?,
        otherProfile: PublicProfile
    ): Result<Conversation> {
        var docPath = "conversations"
        return try {
            val uid = requireUserId()
            require(uid != otherProfile.userId) { "Tidak dapat membuat obrolan dengan diri sendiri." }
            val convId = if (uid < otherProfile.userId) "${uid}_${otherProfile.userId}" else "${otherProfile.userId}_$uid"
            docPath = "conversations/$convId"
            val convRef = db.collection("conversations").document(convId)
            val existing = convRef.get().await()
            if (existing.exists()) {
                val conv = existing.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: error("Gagal memuat percakapan.")
                return Result.success(conv)
            }

            val myName = (myProfile?.displayName ?: auth.currentUser?.displayName ?: "Pengguna").take(50)
            val myHandle = "@${(myProfile?.username ?: "pengguna").removePrefix("@").take(30)}".take(32)
            val otherName = otherProfile.displayName.take(50).ifBlank { "Kreator" }
            val otherHandle = "@${otherProfile.username.removePrefix("@").take(30)}".take(32)

            val p1Id: String
            val p1Name: String
            val p1Handle: String
            val p2Id: String
            val p2Name: String
            val p2Handle: String
            if (uid < otherProfile.userId) {
                p1Id = uid
                p1Name = myName
                p1Handle = myHandle
                p2Id = otherProfile.userId
                p2Name = otherName
                p2Handle = otherHandle
            } else {
                p1Id = otherProfile.userId
                p1Name = otherName
                p1Handle = otherHandle
                p2Id = uid
                p2Name = myName
                p2Handle = myHandle
            }

            val payload = mapOf(
                "participantIds" to listOf(p1Id, p2Id),
                "participant1Id" to p1Id,
                "participant1Name" to p1Name,
                "participant1Handle" to p1Handle,
                "participant2Id" to p2Id,
                "participant2Name" to p2Name,
                "participant2Handle" to p2Handle,
                "lastMessage" to "",
                "lastSenderId" to "",
                "unreadBy" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            convRef.set(payload).await()
            val created = convRef.get().await()
                .toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: Conversation(
                    id = convId,
                    participantIds = listOf(p1Id, p2Id),
                    participant1Id = p1Id,
                    participant1Name = p1Name,
                    participant1Handle = p1Handle,
                    participant2Id = p2Id,
                    participant2Name = p2Name,
                    participant2Handle = p2Handle
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversation: Conversation,
        text: String,
        myProfile: PublicProfile?,
        sharedPost: Post? = null
    ): Result<Unit> {
        val docPath = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(1000)
            require(cleanText.isNotEmpty()) { "Pesan tidak boleh kosong." }
            val myName = (myProfile?.displayName ?: auth.currentUser?.displayName ?: "Pengguna").take(50)
            val myHandle = "@${(myProfile?.username ?: "pengguna").removePrefix("@").take(30)}".take(32)
            val recipientId = conversation.otherUserId(uid)

            val convRef = db.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document()

            val msgPayload = buildMap<String, Any> {
                put("conversationId", conversation.id)
                put("senderId", uid)
                put("senderName", myName)
                put("participantIds", conversation.participantIds)
                put("text", cleanText)
                sharedPost?.let { post ->
                    put("sharedPostId", post.id.take(128))
                    put("sharedPostCaption", post.caption.take(120))
                }
                put("createdAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                convRef,
                mapOf(
                    "lastMessage" to cleanText.take(300),
                    "lastSenderId" to uid,
                    "unreadBy" to listOf(recipientId),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (sharedPost != null) {
                val postRef = db.collection("posts").document(sharedPost.id)
                batch.update(
                    postRef,
                    mapOf(
                        "sharesCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()

            createNotificationInternal(
                recipientId = recipientId,
                senderId = uid,
                senderName = myName,
                senderHandle = myHandle,
                type = NotificationKind.MESSAGE,
                conversationId = conversation.id,
                postId = sharedPost?.id,
                previewText = cleanText.take(160)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(conversationId: String): Result<Unit> {
        val docPath = "conversations/$conversationId"
        return try {
            val uid = requireUserId()
            db.collection("conversations").document(conversationId)
                .update(
                    mapOf(
                        "unreadBy" to FieldValue.arrayRemove(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val docPath = "notifications/$notificationId"
        return try {
            requireUserId()
            db.collection("notifications").document(notificationId)
                .update(mapOf("read" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(unreadIds: List<String>): Result<Unit> {
        if (unreadIds.isEmpty()) return Result.success(Unit)
        return try {
            requireUserId()
            val batch = db.batch()
            unreadIds.take(100).forEach { id ->
                batch.update(db.collection("notifications").document(id), mapOf("read" to true))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications")
            Result.failure(e)
        }
    }

    suspend fun sendTestRealtimeNotification(myProfile: PublicProfile?): Result<Unit> {
        return try {
            val uid = requireUserId()
            val name = (myProfile?.displayName ?: auth.currentUser?.displayName ?: "KlipVibe").take(50)
            val handle = "@${(myProfile?.username ?: "klipvibe").removePrefix("@").take(30)}"
            createNotificationInternal(
                recipientId = uid,
                senderId = uid,
                senderName = name,
                senderHandle = handle,
                type = NotificationKind.LIKE,
                previewText = "Notifikasi real-time terhubung langsung dengan Firestore ⚡"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "notifications")
            Result.failure(e)
        }
    }

    suspend fun updateMyProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarPreset: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum masuk"))
        val docPath = "public_profiles/$uid"
        return try {
            val cleanDisplay = displayName.trim().take(50)
            require(cleanDisplay.isNotEmpty()) { "Nama tampilan tidak boleh kosong." }
            val cleanUsername = username.trim().removePrefix("@")
                .lowercase(Locale.US)
                .replace(Regex("[^a-z0-9_.]"), "")
                .take(30)
            require(cleanUsername.length >= 2) { "Username minimal 2 karakter." }
            val cleanBio = bio.trim().take(160)
            val cleanPreset = avatarPreset.trim().take(40).ifBlank { "coral" }

            db.collection("public_profiles").document(uid)
                .update(
                    mapOf(
                        "displayName" to cleanDisplay,
                        "username" to cleanUsername,
                        "bio" to cleanBio,
                        "avatarPreset" to cleanPreset,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun createNotificationInternal(
        recipientId: String,
        senderId: String,
        senderName: String,
        senderHandle: String,
        type: NotificationKind,
        postId: String? = null,
        conversationId: String? = null,
        previewText: String
    ) {
        val docRef = db.collection("notifications").document()
        val payload = buildMap<String, Any> {
            put("recipientId", recipientId.take(128))
            put("senderId", senderId.take(128))
            put("senderName", senderName.take(50).ifBlank { "KlipVibe" })
            put("senderHandle", senderHandle.take(32).ifBlank { "@klipvibe" })
            put("type", type.wireValue)
            postId?.takeIf { it.isNotBlank() }?.let { put("postId", it.take(128)) }
            conversationId?.takeIf { it.isNotBlank() }?.let { put("conversationId", it.take(128)) }
            put("previewText", previewText.take(200))
            put("read", false)
            put("createdAt", FieldValue.serverTimestamp())
        }
        docRef.set(payload).await()
    }

    private data class StarterSeed(
        val caption: String,
        val musicTitle: String,
        val hashtags: List<String>,
        val mediaPreset: String
    )
}
