package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.CryptoUtils
import com.example.data.model.BlockedUser
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.SystemConfig
import com.example.data.model.UiState
import com.example.data.model.UserContact
import com.example.data.model.UserDirectoryEntry
import com.example.data.model.UserPrivateAccount
import com.example.data.model.UserSession
import com.google.firebase.messaging.FirebaseMessaging
import com.example.data.repository.BlueAiRepository
import com.example.data.repository.MessagingRepository
import com.example.data.repository.SocialAndAdminRepository
import com.example.data.repository.UserAccountRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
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
class MainChatViewModel(
    private val userRepo: UserAccountRepository,
    private val msgRepo: MessagingRepository,
    private val socialRepo: SocialAndAdminRepository,
    private val aiRepo: BlueAiRepository,
    val currentUserId: String
) : ViewModel() {

    private val _selectedConversationId = MutableStateFlow<String?>(null)
    val selectedConversationId: StateFlow<String?> = _selectedConversationId.asStateFlow()

    private val _actionStatus = MutableStateFlow<String?>(null)
    val actionStatus: StateFlow<String?> = _actionStatus.asStateFlow()

    private val _translations = MutableStateFlow<Map<String, String>>(emptyMap())
    val translations: StateFlow<Map<String, String>> = _translations.asStateFlow()

    private val _translatingMessageId = MutableStateFlow<String?>(null)
    val translatingMessageId: StateFlow<String?> = _translatingMessageId.asStateFlow()

    private val _aiHelperState = MutableStateFlow<UiState<String>>(UiState.Success(""))
    val aiHelperState: StateFlow<UiState<String>> = _aiHelperState.asStateFlow()

    private val _writingAssistText = MutableStateFlow<String?>(null)
    val writingAssistText: StateFlow<String?> = _writingAssistText.asStateFlow()

    private val _summaryState = MutableStateFlow<UiState<String>?>(null)
    val summaryState: StateFlow<UiState<String>?> = _summaryState.asStateFlow()

    val myProfile: StateFlow<UserDirectoryEntry?> = userRepo.observeMyProfile(currentUserId)
        .catch { err ->
            if (isPureCancellation(err)) throw err
            Log.w(TAG, "Profile observe error", err)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val privateAccount: StateFlow<UserPrivateAccount?> = userRepo.observePrivateAccount(currentUserId)
        .catch { err ->
            if (isPureCancellation(err)) throw err
            Log.w(TAG, "Private account observe error", err)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val directoryUsers: StateFlow<UiState<List<UserDirectoryEntry>>> = userRepo.observeSearchableUsers(currentUserId)
        .map<List<UserDirectoryEntry>, UiState<List<UserDirectoryEntry>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreError(err) ?: throw err
            emit(UiState.Error(root.message ?: "Unable to load directory"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val conversations: StateFlow<UiState<List<Conversation>>> = msgRepo.observeConversations(currentUserId)
        .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreError(err) ?: throw err
            emit(UiState.Error(root.message ?: "Unable to load conversations"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = _selectedConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                msgRepo.observeMessages(convId, currentUserId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { err ->
                        val root = unwrapFirestoreError(err) ?: throw err
                        emit(UiState.Error(root.message ?: "Unable to load messages"))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val sessions: StateFlow<List<UserSession>> = userRepo.observeSessions(currentUserId)
        .catch { err -> if (isPureCancellation(err)) throw err }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val blockedUsers: StateFlow<List<BlockedUser>> = userRepo.observeBlockedUsers(currentUserId)
        .catch { err -> if (isPureCancellation(err)) throw err }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val contacts: StateFlow<List<UserContact>> = userRepo.observeContacts(currentUserId)
        .catch { err -> if (isPureCancellation(err)) throw err }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val systemConfig: StateFlow<SystemConfig?> = socialRepo.observeSystemConfig()
        .catch { err -> if (isPureCancellation(err)) throw err }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    fun bootstrapUser(context: Context) {
        val user = Firebase.auth.currentUser ?: return
        viewModelScope.launch {
            userRepo.ensureUserBootstrapped(context, user)
            runCatching {
                FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                    if (!token.isNullOrBlank()) {
                        viewModelScope.launch { userRepo.saveFcmToken(token) }
                    }
                }
            }
        }
    }

    fun syncLinkedCredentials() {
        val user = Firebase.auth.currentUser ?: return
        viewModelScope.launch {
            userRepo.syncAuthCredentialsToProfile(user)
        }
    }

    fun selectConversation(conversationId: String?) {
        _selectedConversationId.value = conversationId
        _summaryState.value = null
    }

    fun clearStatus() {
        _actionStatus.value = null
    }

    fun clearWritingAssist() {
        _writingAssistText.value = null
    }

    fun clearSummary() {
        _summaryState.value = null
    }

    fun createConversation(
        title: String,
        type: String,
        memberUids: List<String>,
        encrypted: Boolean = true,
        disappearingHours: Long = 0L,
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            msgRepo.createConversation(title, type, memberUids, encrypted, disappearingHours)
                .onSuccess { id ->
                    _selectedConversationId.value = id
                    onCreated(id)
                }
                .onFailure { _actionStatus.value = it.localizedMessage ?: "Failed to create chat" }
        }
    }

    fun sendMessage(
        conversation: Conversation,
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
    ) {
        val senderName = myProfile.value?.displayName ?: Firebase.auth.currentUser?.displayName ?: "Blue User"
        viewModelScope.launch {
            msgRepo.sendMessage(
                conversation = conversation,
                senderName = senderName,
                text = text,
                messageType = messageType,
                mediaData = mediaData,
                mediaName = mediaName,
                latitude = latitude,
                longitude = longitude,
                replyToId = replyToId,
                replyToPreview = replyToPreview,
                forwarded = forwarded,
                scheduledForMs = scheduledForMs
            ).onFailure { _actionStatus.value = it.localizedMessage ?: "Failed to send message" }
        }
    }

    fun editMessage(conversationId: String, messageId: String, newText: String) {
        viewModelScope.launch {
            msgRepo.editMessage(conversationId, messageId, newText)
                .onFailure { _actionStatus.value = it.localizedMessage ?: "Failed to edit message" }
        }
    }

    fun deleteMessage(conversationId: String, messageId: String) {
        viewModelScope.launch {
            msgRepo.deleteMessage(conversationId, messageId)
                .onFailure { _actionStatus.value = it.localizedMessage ?: "Failed to delete message" }
        }
    }

    fun reactToMessage(conversationId: String, message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            msgRepo.addReaction(conversationId, message, emoji)
        }
    }

    fun markMessageRead(conversationId: String, message: ChatMessage) {
        if (currentUserId in message.readByUids) return
        viewModelScope.launch {
            msgRepo.markMessageRead(conversationId, message)
        }
    }

    fun pinMessage(conversationId: String, messageId: String) {
        viewModelScope.launch {
            msgRepo.pinMessage(conversationId, messageId)
                .onSuccess { _actionStatus.value = "Message pinned" }
                .onFailure { _actionStatus.value = it.localizedMessage ?: "Pin failed" }
        }
    }

    fun setTyping(conversation: Conversation, typing: Boolean) {
        viewModelScope.launch {
            msgRepo.updateTypingStatus(conversation, typing)
        }
    }

    fun updateConversationSettings(
        conversationId: String,
        wallpaperTheme: String,
        disappearingHours: Long,
        encrypted: Boolean
    ) {
        viewModelScope.launch {
            msgRepo.updateConversationAppearance(conversationId, wallpaperTheme, disappearingHours, encrypted)
                .onSuccess { _actionStatus.value = "Chat settings updated" }
                .onFailure { _actionStatus.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun forwardMessage(targetConversation: Conversation, message: ChatMessage) {
        sendMessage(
            conversation = targetConversation,
            text = message.text,
            messageType = message.messageType,
            mediaData = message.mediaData.ifBlank { null },
            mediaName = message.mediaName.ifBlank { null },
            latitude = message.latitude,
            longitude = message.longitude,
            forwarded = true
        )
        _actionStatus.value = "Forwarded to ${targetConversation.title}"
    }

    fun translateMessage(messageId: String, text: String, targetLanguage: String) {
        viewModelScope.launch {
            _translatingMessageId.value = messageId
            try {
                aiRepo.translateMessage(text, targetLanguage)
                    .onSuccess { translated ->
                        _translations.value = _translations.value + (messageId to "[$targetLanguage] $translated")
                    }
                    .onFailure { err ->
                        _actionStatus.value = err.localizedMessage ?: "Translation failed"
                    }
            } catch (e: TimeoutCancellationException) {
                _actionStatus.value = "Translation timed out. Please retry."
            } catch (e: CancellationException) {
                throw e
            } finally {
                _translatingMessageId.value = null
            }
        }
    }

    fun assistWriting(draft: String, instruction: String) {
        viewModelScope.launch {
            _aiHelperState.value = UiState.Loading
            try {
                aiRepo.assistWriting(draft, instruction)
                    .onSuccess { result ->
                        _writingAssistText.value = result
                        _aiHelperState.value = UiState.Success(result)
                    }
                    .onFailure { err ->
                        val msg = err.localizedMessage ?: "AI writing assist failed"
                        _aiHelperState.value = UiState.Error(msg)
                        _actionStatus.value = msg
                    }
            } catch (e: TimeoutCancellationException) {
                _aiHelperState.value = UiState.Error("AI writing assist timed out.")
                _actionStatus.value = "AI writing assist timed out."
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun summarizeConversation(title: String, messages: List<ChatMessage>) {
        viewModelScope.launch {
            _summaryState.value = UiState.Loading
            try {
                val lines = messages.filter { !it.deleted }.map { "${it.senderName}: ${it.text}" }
                if (lines.isEmpty()) {
                    _summaryState.value = UiState.Error("No messages to summarize yet.")
                    return@launch
                }
                aiRepo.summarizeConversation(title, lines)
                    .onSuccess { _summaryState.value = UiState.Success(it) }
                    .onFailure { _summaryState.value = UiState.Error(it.localizedMessage ?: "Summary failed") }
            } catch (e: TimeoutCancellationException) {
                _summaryState.value = UiState.Error("Summary timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarData: String?,
        online: Boolean,
        lastSeenVisibility: String,
        searchable: Boolean
    ) {
        viewModelScope.launch {
            userRepo.updateProfile(displayName, username, bio, avatarData, online, lastSeenVisibility, searchable)
                .onSuccess { _actionStatus.value = "Profile saved" }
                .onFailure { _actionStatus.value = it.localizedMessage ?: "Profile update failed" }
        }
    }

    fun updatePrivacy(
        phone: String?,
        twoFactorEnabled: Boolean,
        pinHash: String?,
        disappearingDefaultHours: Long,
        readReceiptsEnabled: Boolean,
        lastSeenEnabled: Boolean
    ) {
        viewModelScope.launch {
            userRepo.updatePrivateSettings(phone, twoFactorEnabled, pinHash, disappearingDefaultHours, readReceiptsEnabled, lastSeenEnabled)
                .onSuccess { _actionStatus.value = "Privacy & security updated" }
                .onFailure { _actionStatus.value = it.localizedMessage ?: "Privacy update failed" }
        }
    }

    fun revokeSession(sessionId: String) {
        viewModelScope.launch {
            userRepo.revokeSession(sessionId)
                .onSuccess { _actionStatus.value = "Device session removed" }
                .onFailure { _actionStatus.value = it.localizedMessage ?: "Failed to remove session" }
        }
    }

    fun blockUser(targetUid: String, reason: String) {
        viewModelScope.launch {
            userRepo.blockUser(targetUid, reason)
                .onSuccess { _actionStatus.value = "User blocked" }
                .onFailure { _actionStatus.value = it.localizedMessage ?: "Block failed" }
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch {
            userRepo.unblockUser(targetUid)
                .onSuccess { _actionStatus.value = "User unblocked" }
                .onFailure { _actionStatus.value = it.localizedMessage ?: "Unblock failed" }
        }
    }

    fun addContact(contactUid: String, displayName: String, phoneNumber: String? = null) {
        viewModelScope.launch {
            userRepo.addContact(contactUid, displayName, phoneNumber)
                .onSuccess { _actionStatus.value = "$displayName added to contacts" }
                .onFailure { _actionStatus.value = it.localizedMessage ?: "Failed to add contact" }
        }
    }

    fun removeContact(contactUid: String) {
        viewModelScope.launch {
            userRepo.removeContact(contactUid)
                .onSuccess { _actionStatus.value = "Contact removed" }
                .onFailure { _actionStatus.value = it.localizedMessage ?: "Failed to remove contact" }
        }
    }

    fun setOfflineBeforeSignOut() {
        viewModelScope.launch {
            userRepo.setOnlineStatus(false)
        }
    }

    suspend fun exportEncryptedBackup(passphrase: String): Result<String> {
        return msgRepo.exportAllChatsJson(currentUserId).mapCatching { plainJson ->
            CryptoUtils.encryptBackup(plainJson, passphrase)
        }
    }

    fun restoreEncryptedBackup(cipherBlob: String, passphrase: String) {
        val name = myProfile.value?.displayName ?: "Blue User"
        viewModelScope.launch {
            try {
                val json = CryptoUtils.decryptBackup(cipherBlob.trim(), passphrase)
                msgRepo.restoreBackupJson(currentUserId, name, json)
                    .onSuccess { count -> _actionStatus.value = "Restored $count encrypted chat(s)" }
                    .onFailure { _actionStatus.value = it.localizedMessage ?: "Restore failed" }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _actionStatus.value = e.localizedMessage ?: "Invalid passphrase or backup file"
            }
        }
    }

    private fun isPureCancellation(error: Throwable): Boolean {
        val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        return fe == null && error is CancellationException
    }

    private fun unwrapFirestoreError(error: Throwable): Throwable? {
        val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (fe == null && error is CancellationException) return null
        return fe ?: error
    }

    private companion object {
        const val TAG = "MainChatVM"
    }
}
