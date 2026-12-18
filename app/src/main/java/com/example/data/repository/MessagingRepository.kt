package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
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
import org.json.JSONArray
import org.json.JSONObject

class MessagingRepository(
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

    fun observeConversations(uid: String): Flow<List<Conversation>> = flow {
        val path = "conversations"
        emitAll(
            db.collection("conversations")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeMessages(conversationId: String, uid: String): Flow<List<ChatMessage>> = flow {
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    val now = System.currentTimeMillis()
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { msg ->
                            val notExpired = msg.expiresAtMs == null || msg.expiresAtMs > now
                            val isVisibleSchedule = msg.scheduledForMs == null || msg.scheduledForMs <= now || msg.senderId == uid
                            notExpired && isVisibleSchedule
                        }
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createConversation(
        title: String,
        type: String,
        memberUids: List<String>,
        encrypted: Boolean = true,
        disappearingHours: Long = 0L,
        wallpaperTheme: String = "MIDNIGHT_NAVY"
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("conversations").document()
        return try {
            requireUserId()
            val cleanMembers = (listOf(uid) + memberUids).distinct().take(50)
            val payload = mapOf(
                "title" to title.trim().ifBlank { "Blue Chat" }.take(80),
                "type" to if (type in listOf("DIRECT", "GROUP", "PRIVATE")) type else "DIRECT",
                "memberUids" to cleanMembers,
                "adminUids" to listOf(uid),
                "createdBy" to uid,
                "lastMessageText" to "Conversation started",
                "lastMessageType" to "TEXT",
                "lastMessageSenderId" to uid,
                "disappearingHours" to disappearingHours.coerceIn(0L, 720L),
                "encrypted" to encrypted,
                "wallpaperTheme" to wallpaperTheme,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversation: Conversation,
        senderName: String,
        text: String,
        messageType: String = "TEXT",
        mediaData: String? = null,
        mediaName: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        replyToId: String? = null,
        replyToPreview: String? = null,
        forwarded: Boolean = false,
        scheduledForMs: Long? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val msgRef = db.collection("conversations").document(conversation.id).collection("messages").document()
        return try {
            requireUserId()
            val expiresAtMs = if (conversation.disappearingHours > 0L) {
                System.currentTimeMillis() + conversation.disappearingHours * 3_600_000L
            } else null

            val cleanText = text.trim().take(4000)
            val msgPayload = mapOf(
                "senderId" to uid,
                "senderName" to senderName.trim().ifBlank { "Blue User" }.take(60),
                "memberUids" to conversation.memberUids.take(50),
                "text" to cleanText,
                "messageType" to messageType,
                "mediaData" to mediaData?.take(340_000),
                "mediaName" to mediaName?.take(120),
                "latitude" to latitude,
                "longitude" to longitude,
                "replyToId" to replyToId?.take(128),
                "replyToPreview" to replyToPreview?.take(200),
                "forwarded" to forwarded,
                "edited" to false,
                "deleted" to false,
                "reactions" to emptyMap<String, Long>(),
                "readByUids" to listOf(uid),
                "scheduledForMs" to scheduledForMs,
                "expiresAtMs" to expiresAtMs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            msgRef.set(msgPayload).await()

            val preview = when (messageType) {
                "VOICE" -> "🎤 Voice note"
                "IMAGE" -> "🖼️ Photo"
                "DOCUMENT" -> "📄 ${mediaName ?: "Document"}"
                "LOCATION" -> "📍 Live location"
                "STICKER" -> cleanText.ifBlank { "✨ Sticker" }
                else -> cleanText
            }.take(500)

            db.collection("conversations").document(conversation.id).update(
                mapOf(
                    "lastMessageText" to preview,
                    "lastMessageType" to messageType,
                    "lastMessageSenderId" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun editMessage(conversationId: String, messageId: String, newText: String): Result<Unit> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "text" to newText.trim().take(4000),
                    "edited" to true,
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

    suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "text" to "This message was deleted",
                    "deleted" to true,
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

    suspend fun addReaction(conversationId: String, message: ChatMessage, emoji: String): Result<Unit> {
        val path = "conversations/$conversationId/messages/${message.id}"
        return try {
            requireUserId()
            val updated = message.reactions.toMutableMap()
            updated[emoji] = (updated[emoji] ?: 0L) + 1L
            db.document(path).update(
                mapOf(
                    "reactions" to updated,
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

    suspend fun markMessageRead(conversationId: String, message: ChatMessage): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (uid in message.readByUids) return Result.success(Unit)
        val path = "conversations/$conversationId/messages/${message.id}"
        return try {
            val updated = (message.readByUids + uid).distinct().take(50)
            db.document(path).update(
                mapOf(
                    "readByUids" to updated,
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

    suspend fun pinMessage(conversationId: String, messageId: String): Result<Unit> {
        val path = "conversations/$conversationId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "pinnedMessageId" to messageId,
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

    suspend fun updateTypingStatus(conversation: Conversation, isTyping: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val current = conversation.typingUids
        val next = if (isTyping) (current + uid).distinct().take(50) else current.filterNot { it == uid }
        if (next == current) return Result.success(Unit)
        val path = "conversations/${conversation.id}"
        return try {
            db.document(path).update(
                mapOf(
                    "typingUids" to next,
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

    suspend fun updateConversationAppearance(
        conversationId: String,
        wallpaperTheme: String,
        disappearingHours: Long,
        encrypted: Boolean
    ): Result<Unit> {
        val path = "conversations/$conversationId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "wallpaperTheme" to wallpaperTheme,
                    "disappearingHours" to disappearingHours.coerceIn(0L, 720L),
                    "encrypted" to encrypted,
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

    suspend fun exportAllChatsJson(uid: String): Result<String> {
        return try {
            requireUserId()
            val convSnap = db.collection("conversations").whereArrayContains("memberUids", uid).get().await()
            val convs = convSnap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val root = JSONObject()
            val convArray = JSONArray()
            for (conv in convs) {
                val msgSnap = db.collection("conversations").document(conv.id).collection("messages")
                    .whereArrayContains("memberUids", uid).get().await()
                val msgs = msgSnap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val msgArr = JSONArray()
                msgs.sortedBy { it.createdAt ?: Timestamp(0, 0) }.forEach { m ->
                    msgArr.put(
                        JSONObject().apply {
                            put("senderName", m.senderName)
                            put("text", m.text)
                            put("messageType", m.messageType)
                        }
                    )
                }
                convArray.put(
                    JSONObject().apply {
                        put("title", conv.title)
                        put("type", conv.type)
                        put("messages", msgArr)
                    }
                )
            }
            root.put("version", 1)
            root.put("exportedBy", uid)
            root.put("conversations", convArray)
            Result.success(root.toString())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "conversations")
            Result.failure(e)
        }
    }

    suspend fun restoreBackupJson(uid: String, displayName: String, jsonString: String): Result<Int> {
        return try {
            requireUserId()
            val root = JSONObject(jsonString)
            val convArr = root.optJSONArray("conversations") ?: JSONArray()
            var restoredCount = 0
            for (i in 0 until convArr.length()) {
                val convObj = convArr.getJSONObject(i)
                val title = convObj.optString("title", "Restored Chat") + " (Restored)"
                val type = convObj.optString("type", "PRIVATE")
                val convId = createConversation(title = title.take(80), type = type, memberUids = listOf(uid)).getOrThrow()
                val msgs = convObj.optJSONArray("messages") ?: JSONArray()
                val convRef = db.collection("conversations").document(convId)
                for (j in 0 until minOf(msgs.length(), 40)) {
                    val mObj = msgs.getJSONObject(j)
                    val msgText = mObj.optString("text", "")
                    val senderName = mObj.optString("senderName", displayName)
                    val msgRef = convRef.collection("messages").document()
                    msgRef.set(
                        mapOf(
                            "senderId" to uid,
                            "senderName" to senderName.take(60),
                            "memberUids" to listOf(uid),
                            "text" to msgText.take(4000),
                            "messageType" to "TEXT",
                            "forwarded" to false,
                            "edited" to false,
                            "deleted" to false,
                            "readByUids" to listOf(uid),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                restoredCount++
            }
            Result.success(restoredCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "conversations")
            Result.failure(e)
        }
    }
}
