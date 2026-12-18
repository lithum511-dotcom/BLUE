package com.example.data.repository

import android.content.Context
import android.os.Build
import android.provider.Settings
import com.example.R
import com.example.core.OperationType
import com.example.core.SriLankaPhoneUtils
import com.example.core.handleFirestoreError
import com.example.data.model.BlockedUser
import com.example.data.model.UserContact
import com.example.data.model.UserDirectoryEntry
import com.example.data.model.UserPrivateAccount
import com.example.data.model.UserSession
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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

class UserAccountRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    suspend fun ensureUserBootstrapped(context: Context, user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        return try {
            val dirRef = db.collection("user_directory").document(uid)
            val dirSnap = dirRef.get().await()
            val normalizedAuthPhone = user.phoneNumber?.let { SriLankaPhoneUtils.normalizePhone(it) ?: it.trim() }
            if (!dirSnap.exists()) {
                val phoneSuffix = normalizedAuthPhone?.filter { it.isDigit() }?.takeLast(4)
                val rawName = user.displayName?.trim().orEmpty()
                    .ifBlank {
                        user.email?.substringBefore("@")?.trim().orEmpty()
                    }
                    .ifBlank {
                        if (!phoneSuffix.isNullOrBlank()) "Blue $phoneSuffix" else "Blue ${uid.take(4)}"
                    }
                    .take(60)
                val baseHandle = (user.email?.substringBefore("@")
                    ?: normalizedAuthPhone?.filter { it.isDigit() }?.let { "bc_$it" }
                    ?: rawName)
                    .lowercase()
                    .replace(Regex("[^a-z0-9_]+"), "_")
                    .trim('_')
                    .ifBlank { "user_${uid.take(6)}" }
                    .take(32)
                val dirPayload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "username" to if (baseHandle.length < 2) "${baseHandle}_bc" else baseHandle,
                    "displayName" to rawName,
                    "bio" to "Connecting on Blue Chat",
                    "online" to true,
                    "lastSeenMs" to System.currentTimeMillis(),
                    "lastSeenVisibility" to "EVERYONE",
                    "searchable" to true,
                    "suspended" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!normalizedAuthPhone.isNullOrBlank()) {
                    dirPayload["phoneHash"] = SriLankaPhoneUtils.hashPhone(normalizedAuthPhone)
                }
                dirRef.set(dirPayload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "online" to true,
                    "lastSeenMs" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!normalizedAuthPhone.isNullOrBlank()) {
                    updates["phoneHash"] = SriLankaPhoneUtils.hashPhone(normalizedAuthPhone)
                }
                dirRef.update(updates).await()
            }

            val privRef = db.collection("users").document(uid).collection("private").document("account")
            if (!privRef.get().await().exists()) {
                val privPayload = mapOf(
                    "userId" to uid,
                    "email" to user.email,
                    "phone" to normalizedAuthPhone,
                    "twoFactorEnabled" to false,
                    "disappearingDefaultHours" to 0L,
                    "readReceiptsEnabled" to true,
                    "lastSeenEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                privRef.set(privPayload).await()
            } else {
                syncAuthCredentialsToProfile(user)
            }

            val deviceId = try {
                Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
                    ?.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                    ?.take(64)
                    ?.ifBlank { "primary_android" } ?: "primary_android"
            } catch (_: Exception) {
                "primary_android"
            }
            val sessionRef = db.collection("users").document(uid).collection("sessions").document(deviceId)
            val deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(80).ifBlank { "Android Device" }
            if (!sessionRef.get().await().exists()) {
                sessionRef.set(
                    mapOf(
                        "userId" to uid,
                        "deviceName" to deviceLabel,
                        "platform" to "Android ${Build.VERSION.RELEASE}",
                        "appVersion" to "1.0.0",
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                sessionRef.update(
                    mapOf(
                        "active" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "user_directory/$uid")
            Result.failure(e)
        }
    }

    suspend fun syncAuthCredentialsToProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        return try {
            val privUpdates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!user.email.isNullOrBlank()) {
                privUpdates["email"] = user.email!!
            }
            val normalizedPhone = user.phoneNumber?.let { SriLankaPhoneUtils.normalizePhone(it) ?: it.trim() }
            if (!normalizedPhone.isNullOrBlank()) {
                privUpdates["phone"] = normalizedPhone
                db.collection("user_directory").document(uid).update(
                    mapOf(
                        "phoneHash" to SriLankaPhoneUtils.hashPhone(normalizedPhone),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            if (privUpdates.size > 1) {
                db.collection("users").document(uid).collection("private").document("account")
                    .update(privUpdates)
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/private/account")
            Result.failure(e)
        }
    }

    fun observeMyProfile(uid: String): Flow<UserDirectoryEntry?> = flow {
        val path = "user_directory/$uid"
        emitAll(
            db.collection("user_directory").document(uid)
                .snapshots()
                .map { it.toObject(UserDirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observePrivateAccount(uid: String): Flow<UserPrivateAccount?> = flow {
        val path = "users/$uid/private/account"
        emitAll(
            db.collection("users").document(uid).collection("private").document("account")
                .snapshots()
                .map { it.toObject(UserPrivateAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeSearchableUsers(uid: String): Flow<List<UserDirectoryEntry>> = flow {
        val path = "user_directory"
        emitAll(
            db.collection("user_directory")
                .whereEqualTo("searchable", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserDirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeSessions(uid: String): Flow<List<UserSession>> = flow {
        val path = "users/$uid/sessions"
        emitAll(
            db.collection("users").document(uid).collection("sessions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeBlockedUsers(uid: String): Flow<List<BlockedUser>> = flow {
        val path = "users/$uid/blocked"
        emitAll(
            db.collection("users").document(uid).collection("blocked")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BlockedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeContacts(uid: String): Flow<List<UserContact>> = flow {
        val path = "users/$uid/contacts"
        emitAll(
            db.collection("users").document(uid).collection("contacts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserContact::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun addContact(contactUid: String, displayName: String, phoneNumber: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/contacts/$contactUid"
        return try {
            requireUserId()
            val payload = mapOf(
                "userId" to uid,
                "contactUid" to contactUid,
                "displayName" to displayName.trim().ifBlank { "Blue Contact" }.take(80),
                "phoneNumber" to phoneNumber?.trim()?.take(30),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("users").document(uid).collection("contacts").document(contactUid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeContact(contactUid: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/contacts/$contactUid"
        return try {
            requireUserId()
            db.collection("users").document(uid).collection("contacts").document(contactUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarData: String?,
        online: Boolean,
        lastSeenVisibility: String,
        searchable: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "user_directory/$uid"
        return try {
            requireUserId()
            val cleanName = displayName.trim().take(60)
            val cleanUser = username.trim().lowercase().replace(Regex("[^a-z0-9_]+"), "_").take(40)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty." }
            require(cleanUser.length >= 2) { "Username must be at least 2 characters." }
            val payload = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "username" to cleanUser,
                "bio" to bio.trim().take(240),
                "online" to online,
                "lastSeenMs" to System.currentTimeMillis(),
                "lastSeenVisibility" to lastSeenVisibility,
                "searchable" to searchable,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!avatarData.isNullOrBlank()) {
                payload["avatarData"] = avatarData.take(195_000)
            }
            db.collection("user_directory").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setOnlineStatus(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("user_directory").document(uid)
                .update(
                    mapOf(
                        "online" to online,
                        "lastSeenMs" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "user_directory/$uid")
            Result.failure(e)
        }
    }

    suspend fun saveFcmToken(token: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "users/$uid/private/account"
        return try {
            db.collection("users").document(uid).collection("private").document("account")
                .update(
                    mapOf(
                        "fcmToken" to token.take(390),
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

    suspend fun updatePrivateSettings(
        phone: String?,
        twoFactorEnabled: Boolean,
        pinHash: String?,
        disappearingDefaultHours: Long,
        readReceiptsEnabled: Boolean,
        lastSeenEnabled: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/private/account"
        return try {
            requireUserId()
            val payload = mutableMapOf<String, Any>(
                "twoFactorEnabled" to twoFactorEnabled,
                "disappearingDefaultHours" to disappearingDefaultHours.coerceIn(0L, 720L),
                "readReceiptsEnabled" to readReceiptsEnabled,
                "lastSeenEnabled" to lastSeenEnabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val normalized = phone?.let { SriLankaPhoneUtils.normalizePhone(it) }
            if (!normalized.isNullOrBlank()) {
                payload["phone"] = normalized.take(30)
                db.collection("user_directory").document(uid).update(
                    mapOf(
                        "phoneHash" to SriLankaPhoneUtils.hashPhone(normalized),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (!phone.isNullOrBlank()) {
                payload["phone"] = phone.trim().take(30)
            }
            if (!pinHash.isNullOrBlank()) payload["pinHash"] = pinHash.take(128)
            db.collection("users").document(uid).collection("private").document("account")
                .update(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeSession(sessionId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/sessions/$sessionId"
        return try {
            requireUserId()
            db.collection("users").document(uid).collection("sessions").document(sessionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun blockUser(targetUid: String, reason: String = "Blocked by user"): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/blocked/$targetUid"
        return try {
            requireUserId()
            db.collection("users").document(uid).collection("blocked").document(targetUid).set(
                mapOf(
                    "userId" to uid,
                    "blockedUid" to targetUid,
                    "reason" to reason.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetUid: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/blocked/$targetUid"
        return try {
            requireUserId()
            db.collection("users").document(uid).collection("blocked").document(targetUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun checkIsAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (user.email == "lithum511@gmail.com" && user.isEmailVerified) return true
        return try {
            db.collection("admins").document(user.uid).get().await().exists()
        } catch (_: Exception) {
            false
        }
    }
}
