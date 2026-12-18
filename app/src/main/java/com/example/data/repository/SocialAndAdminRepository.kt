package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.CallRecord
import com.example.data.model.Channel
import com.example.data.model.ChannelPost
import com.example.data.model.IceCandidateRecord
import com.example.data.model.ModerationReport
import com.example.data.model.StoryUpdate
import com.example.data.model.SystemConfig
import com.example.data.model.UserDirectoryEntry
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SocialAndAdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Google Sign-In required.")

    // --- 24-Hour Stories ---
    fun observeActiveStories(uid: String): Flow<List<StoryUpdate>> = flow {
        val path = "stories"
        val publicFlow = db.collection("stories")
            .whereEqualTo("visibility", "PUBLIC")
            .snapshots()
        val myFlow = db.collection("stories")
            .whereEqualTo("userId", uid)
            .snapshots()
        val contactsFlow = db.collection("stories")
            .whereArrayContains("allowedUids", uid)
            .snapshots()

        emitAll(
            kotlinx.coroutines.flow.combine(publicFlow, myFlow, contactsFlow) { pub, mine, contacts ->
                val now = System.currentTimeMillis()
                (pub.toObjects(StoryUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) +
                    mine.toObjects(StoryUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) +
                    contacts.toObjects(StoryUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
                    .distinctBy { it.id }
                    .filter { it.expiresAtMs > now }
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }.catch { error ->
                val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                throw error
            }
        )
    }

    suspend fun createStory(
        authorName: String,
        authorAvatar: String?,
        text: String,
        mediaData: String?,
        mediaType: String,
        gradientIndex: Long,
        visibility: String = "PUBLIC",
        allowedUids: List<String> = emptyList()
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("stories").document()
        return try {
            requireUserId()
            val safeVis = if (visibility in listOf("PUBLIC", "CONTACTS", "PRIVATE")) visibility else "PUBLIC"
            val payload = mapOf(
                "userId" to uid,
                "authorName" to authorName.trim().ifBlank { "Blue User" }.take(60),
                "authorAvatar" to authorAvatar?.take(195_000),
                "text" to text.trim().take(400),
                "mediaData" to mediaData?.take(340_000),
                "mediaType" to if (mediaType in listOf("TEXT", "IMAGE", "VIDEO")) mediaType else "TEXT",
                "gradientIndex" to gradientIndex.coerceIn(0L, 10L),
                "viewedByUids" to listOf(uid),
                "allowedUids" to (listOf(uid) + allowedUids).distinct().take(200),
                "expiresAtMs" to (System.currentTimeMillis() + 86_400_000L),
                "visibility" to safeVis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markStoryViewed(story: StoryUpdate): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (uid in story.viewedByUids) return Result.success(Unit)
        val path = "stories/${story.id}"
        return try {
            val next = (story.viewedByUids + uid).distinct().take(200)
            db.document(path).update(
                mapOf("viewedByUids" to next, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Channels & Communities ---
    fun observeChannels(uid: String): Flow<List<Channel>> = flow {
        val path = "channels"
        emitAll(
            db.collection("channels")
                .whereEqualTo("searchable", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Channel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.subscriberCount }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeChannelPosts(channelId: String, uid: String): Flow<List<ChannelPost>> = flow {
        val path = "channels/$channelId/posts"
        emitAll(
            db.collection("channels").document(channelId).collection("posts")
                .whereEqualTo("published", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChannelPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createChannel(name: String, description: String, category: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("channels").document()
        return try {
            requireUserId()
            docRef.set(
                mapOf(
                    "name" to name.trim().take(60),
                    "description" to description.trim().take(300),
                    "ownerId" to uid,
                    "subscriberUids" to listOf(uid),
                    "verified" to false,
                    "category" to category.trim().ifBlank { "Community" }.take(40),
                    "lastPostText" to "Channel created",
                    "subscriberCount" to 1L,
                    "searchable" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleChannelSubscribe(channel: Channel): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "channels/${channel.id}"
        return try {
            requireUserId()
            val joined = uid in channel.subscriberUids
            val nextList = if (joined) channel.subscriberUids.filterNot { it == uid } else (channel.subscriberUids + uid).distinct().take(500)
            val nextCount = nextList.size.toLong()
            db.document(path).update(
                mapOf(
                    "subscriberUids" to nextList,
                    "subscriberCount" to nextCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun publishChannelPost(channelId: String, authorName: String, text: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val postRef = db.collection("channels").document(channelId).collection("posts").document()
        return try {
            requireUserId()
            val cleanText = text.trim().take(2000)
            postRef.set(
                mapOf(
                    "authorId" to uid,
                    "authorName" to authorName.trim().ifBlank { "Owner" }.take(60),
                    "channelId" to channelId,
                    "text" to cleanText,
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("channels").document(channelId).update(
                mapOf(
                    "lastPostText" to cleanText.take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, postRef.path)
            Result.failure(e)
        }
    }

    // --- Calls ---
    fun observeCalls(uid: String): Flow<List<CallRecord>> = flow {
        val path = "calls"
        emitAll(
            db.collection("calls")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeCall(callId: String, uid: String): Flow<CallRecord?> = flow {
        val path = "calls/$callId"
        emitAll(
            db.collection("calls").document(callId)
                .snapshots()
                .map { it.toObject(CallRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeIceCandidates(callId: String, uid: String): Flow<List<IceCandidateRecord>> = flow {
        val path = "calls/$callId/candidates"
        emitAll(
            db.collection("calls").document(callId).collection("candidates")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(IceCandidateRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun startCallRecord(
        callerName: String,
        calleeName: String,
        participantUids: List<String>,
        callType: String,
        initialStatus: String = "RINGING",
        offerSdp: String? = null
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("calls").document()
        return try {
            requireUserId()
            val allParticipants = (listOf(uid) + participantUids).distinct().take(20)
            val otherUid = allParticipants.firstOrNull { it != uid }
            val payload = mapOf(
                "callerUid" to uid,
                "callerName" to callerName.trim().ifBlank { "Blue User" }.take(60),
                "calleeUid" to otherUid,
                "calleeName" to calleeName.trim().ifBlank { "Contact" }.take(60),
                "participantUids" to allParticipants,
                "callType" to if (callType in listOf("VOICE", "VIDEO", "GROUP_VIDEO")) callType else "VOICE",
                "status" to if (otherUid == null) "ACTIVE" else initialStatus,
                "offerSdp" to offerSdp?.take(24_000),
                "durationSec" to 0L,
                "encrypted" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateOfferSdp(callId: String, offerSdp: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "offerSdp" to offerSdp.take(24_000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun answerCallRecord(callId: String, answerSdp: String? = null): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            val payload = mutableMapOf<String, Any>(
                "status" to "ACTIVE",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!answerSdp.isNullOrBlank()) {
                payload["answerSdp"] = answerSdp.take(24_000)
            }
            db.document(path).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addIceCandidate(
        callId: String,
        participantUids: List<String>,
        sdpMid: String,
        sdpMLineIndex: Int,
        sdpCandidate: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = db.collection("calls").document(callId).collection("candidates").document()
        return try {
            ref.set(
                mapOf(
                    "senderUid" to uid,
                    "participantUids" to participantUids.distinct().take(20),
                    "sdpMid" to sdpMid.take(64),
                    "sdpMLineIndex" to sdpMLineIndex,
                    "sdpCandidate" to sdpCandidate.take(3900),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun finishCallRecord(callId: String, durationSec: Long, terminalStatus: String = "ENDED"): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            val safeStatus = if (terminalStatus in listOf("ENDED", "MISSED", "REJECTED")) terminalStatus else "ENDED"
            db.document(path).update(
                mapOf(
                    "status" to safeStatus,
                    "durationSec" to durationSec.coerceIn(0L, 86_400L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCallRecord(callId: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Moderation & Admin ---
    suspend fun submitReport(targetUid: String, conversationId: String?, reason: String, details: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("reports").document()
        return try {
            requireUserId()
            val payload = mapOf(
                "reporterUid" to uid,
                "targetUid" to targetUid,
                "conversationId" to conversationId?.take(128),
                "reason" to reason.trim().take(80),
                "details" to details.trim().take(500),
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeReports(uid: String, isAdmin: Boolean): Flow<List<ModerationReport>> = flow {
        val path = "reports"
        val query = if (isAdmin) {
            db.collection("reports")
        } else {
            db.collection("reports").whereEqualTo("reporterUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ModerationReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun resolveReport(reportId: String, newStatus: String): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAllUsersForAdmin(uid: String): Flow<List<UserDirectoryEntry>> = flow {
        emitAll(
            db.collection("user_directory").snapshots()
                .map { it.toObjects(UserDirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, "user_directory")
                    throw error
                }
        )
    }

    suspend fun setUserSuspended(targetUid: String, suspended: Boolean): Result<Unit> {
        val path = "user_directory/$targetUid"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "suspended" to suspended,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeSystemConfig(): Flow<SystemConfig?> = flow {
        emitAll(
            db.collection("system_config").document("global")
                .snapshots()
                .map { it.toObject(SystemConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    handleFirestoreError(fe ?: error, OperationType.GET, "system_config/global")
                    throw error
                }
        )
    }

    suspend fun saveSystemConfig(
        banner: String,
        aiEnabled: Boolean,
        maxDisappearingHours: Long,
        registrationOpen: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = db.collection("system_config").document("global")
        return try {
            requireUserId()
            val exists = ref.get().await().exists()
            if (!exists) {
                ref.set(
                    mapOf(
                        "maintenanceBanner" to banner.trim().take(240),
                        "aiAssistantEnabled" to aiEnabled,
                        "maxDisappearingHours" to maxDisappearingHours.coerceIn(0L, 720L),
                        "registrationOpen" to registrationOpen,
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "maintenanceBanner" to banner.trim().take(240),
                        "aiAssistantEnabled" to aiEnabled,
                        "maxDisappearingHours" to maxDisappearingHours.coerceIn(0L, 720L),
                        "registrationOpen" to registrationOpen,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }
}
