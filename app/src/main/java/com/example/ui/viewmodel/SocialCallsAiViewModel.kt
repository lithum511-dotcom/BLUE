package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CallRecord
import com.example.data.model.Channel
import com.example.data.model.ChannelPost
import com.example.data.model.IceCandidateRecord
import com.example.data.model.ModerationReport
import com.example.data.model.StoryUpdate
import com.example.data.model.UiState
import com.example.data.model.UserDirectoryEntry
import kotlinx.coroutines.flow.Flow
import com.example.data.repository.AiChatTurn
import com.example.data.repository.BlueAiRepository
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SocialCallsAiViewModel(
    private val socialRepo: SocialAndAdminRepository,
    private val userRepo: UserAccountRepository,
    private val aiRepo: BlueAiRepository,
    val currentUserId: String
) : ViewModel() {

    private val _selectedChannelId = MutableStateFlow<String?>(null)
    val selectedChannelId: StateFlow<String?> = _selectedChannelId.asStateFlow()

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _aiTurns = MutableStateFlow<List<AiChatTurn>>(
        listOf(
            AiChatTurn(
                isUser = false,
                text = "Ayubowan! I'm BLUE AI. Ask me anything in English, Sinhala (සිංහල), or Singlish — I can draft messages, translate, or brainstorm with you."
            )
        )
    )
    val aiTurns: StateFlow<List<AiChatTurn>> = _aiTurns.asStateFlow()

    private val _aiStreamState = MutableStateFlow<UiState<String>>(UiState.Success(""))
    val aiStreamState: StateFlow<UiState<String>> = _aiStreamState.asStateFlow()

    init {
        viewModelScope.launch {
            _isAdmin.value = userRepo.checkIsAdmin()
        }
    }

    val stories: StateFlow<UiState<List<StoryUpdate>>> = socialRepo.observeActiveStories(currentUserId)
        .map<List<StoryUpdate>, UiState<List<StoryUpdate>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreError(err) ?: throw err
            emit(UiState.Error(root.message ?: "Failed to load stories"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val channels: StateFlow<UiState<List<Channel>>> = socialRepo.observeChannels(currentUserId)
        .map<List<Channel>, UiState<List<Channel>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreError(err) ?: throw err
            emit(UiState.Error(root.message ?: "Failed to load channels"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val channelPosts: StateFlow<UiState<List<ChannelPost>>> = _selectedChannelId
        .flatMapLatest { cid ->
            if (cid.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                socialRepo.observeChannelPosts(cid, currentUserId)
                    .map<List<ChannelPost>, UiState<List<ChannelPost>>> { UiState.Success(it) }
                    .catch { err ->
                        val root = unwrapFirestoreError(err) ?: throw err
                        emit(UiState.Error(root.message ?: "Failed to load posts"))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val calls: StateFlow<UiState<List<CallRecord>>> = socialRepo.observeCalls(currentUserId)
        .map<List<CallRecord>, UiState<List<CallRecord>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreError(err) ?: throw err
            emit(UiState.Error(root.message ?: "Failed to load calls"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val reports: StateFlow<UiState<List<ModerationReport>>> = _isAdmin
        .flatMapLatest { admin ->
            socialRepo.observeReports(currentUserId, admin)
                .map<List<ModerationReport>, UiState<List<ModerationReport>>> { UiState.Success(it) }
                .catch { err ->
                    val root = unwrapFirestoreError(err) ?: throw err
                    emit(UiState.Error(root.message ?: "Failed to load reports"))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val adminUsers: StateFlow<UiState<List<UserDirectoryEntry>>> = _isAdmin
        .flatMapLatest { admin ->
            if (!admin) {
                flowOf(UiState.Success(emptyList()))
            } else {
                socialRepo.observeAllUsersForAdmin(currentUserId)
                    .map<List<UserDirectoryEntry>, UiState<List<UserDirectoryEntry>>> { UiState.Success(it) }
                    .catch { err ->
                        val root = unwrapFirestoreError(err) ?: throw err
                        emit(UiState.Error(root.message ?: "Failed to load users"))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun selectChannel(channelId: String?) {
        _selectedChannelId.value = channelId
    }

    // Stories
    fun createStory(
        authorName: String,
        authorAvatar: String?,
        text: String,
        mediaData: String?,
        mediaType: String,
        gradientIndex: Long,
        visibility: String = "PUBLIC",
        allowedUids: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            socialRepo.createStory(authorName, authorAvatar, text, mediaData, mediaType, gradientIndex, visibility, allowedUids)
                .onSuccess { _statusMessage.value = "Status published ($visibility, 24h)" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Status publish failed" }
        }
    }

    fun markStoryViewed(story: StoryUpdate) {
        viewModelScope.launch {
            socialRepo.markStoryViewed(story)
        }
    }

    // Channels
    fun createChannel(name: String, description: String, category: String) {
        viewModelScope.launch {
            socialRepo.createChannel(name, description, category)
                .onSuccess { _statusMessage.value = "Channel created" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Channel creation failed" }
        }
    }

    fun toggleChannelSubscribe(channel: Channel) {
        viewModelScope.launch {
            socialRepo.toggleChannelSubscribe(channel)
        }
    }

    fun publishChannelPost(channelId: String, authorName: String, text: String) {
        viewModelScope.launch {
            socialRepo.publishChannelPost(channelId, authorName, text)
                .onSuccess { _statusMessage.value = "Broadcast sent" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Post failed" }
        }
    }

    // Calls & WebRTC Signaling
    fun observeCall(callId: String): Flow<CallRecord?> = socialRepo.observeCall(callId, currentUserId)

    fun observeIceCandidates(callId: String): Flow<List<IceCandidateRecord>> =
        socialRepo.observeIceCandidates(callId, currentUserId)

    fun startCall(
        callerName: String,
        calleeName: String,
        participantUids: List<String>,
        callType: String,
        onCallStarted: (String) -> Unit
    ) {
        viewModelScope.launch {
            socialRepo.startCallRecord(callerName, calleeName, participantUids, callType)
                .onSuccess { onCallStarted(it) }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Call start failed" }
        }
    }

    fun updateOfferSdp(callId: String, offerSdp: String) {
        viewModelScope.launch {
            socialRepo.updateOfferSdp(callId, offerSdp)
        }
    }

    fun acceptIncomingCall(callId: String, answerSdp: String? = null) {
        viewModelScope.launch {
            socialRepo.answerCallRecord(callId, answerSdp)
        }
    }

    fun sendIceCandidate(callId: String, participantUids: List<String>, sdpMid: String, sdpMLineIndex: Int, sdpCandidate: String) {
        viewModelScope.launch {
            socialRepo.addIceCandidate(callId, participantUids, sdpMid, sdpMLineIndex, sdpCandidate)
        }
    }

    fun endCall(callId: String, durationSec: Long, terminalStatus: String = "ENDED") {
        viewModelScope.launch {
            socialRepo.finishCallRecord(callId, durationSec, terminalStatus)
        }
    }

    fun deleteCallRecord(callId: String) {
        viewModelScope.launch {
            socialRepo.deleteCallRecord(callId)
                .onSuccess { _statusMessage.value = "Call record deleted" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to delete call record" }
        }
    }

    // Reports & Admin
    fun submitReport(targetUid: String, conversationId: String?, reason: String, details: String) {
        viewModelScope.launch {
            socialRepo.submitReport(targetUid, conversationId, reason, details)
                .onSuccess { _statusMessage.value = "Report submitted for review" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Report failed" }
        }
    }

    fun resolveReport(reportId: String, status: String) {
        viewModelScope.launch {
            socialRepo.resolveReport(reportId, status)
                .onSuccess { _statusMessage.value = "Report marked $status" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun setUserSuspended(targetUid: String, suspended: Boolean) {
        viewModelScope.launch {
            socialRepo.setUserSuspended(targetUid, suspended)
                .onSuccess { _statusMessage.value = if (suspended) "Account suspended" else "Account restored" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Action failed" }
        }
    }

    fun saveSystemConfig(banner: String, aiEnabled: Boolean, maxDisappearingHours: Long, registrationOpen: Boolean) {
        viewModelScope.launch {
            socialRepo.saveSystemConfig(banner, aiEnabled, maxDisappearingHours, registrationOpen)
                .onSuccess { _statusMessage.value = "System configuration saved" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Config save failed" }
        }
    }

    // BLUE AI Assistant
    fun sendAiMessage(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        val priorHistory = _aiTurns.value
        _aiTurns.value = priorHistory + AiChatTurn(isUser = true, text = clean)
        _aiStreamState.value = UiState.Loading

        viewModelScope.launch {
            try {
                var latestText = ""
                aiRepo.streamAssistantChat(priorHistory.takeLast(12), clean).collect { partial ->
                    latestText = partial
                    _aiStreamState.value = UiState.Success(partial)
                }
                if (latestText.isNotBlank()) {
                    _aiTurns.value = _aiTurns.value + AiChatTurn(isUser = false, text = latestText)
                    _aiStreamState.value = UiState.Success("")
                } else {
                    _aiStreamState.value = UiState.Error("Blue AI returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Blue AI timed out", e)
                _aiStreamState.value = UiState.Error("Blue AI timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Blue AI error", e)
                _aiStreamState.value = UiState.Error(e.localizedMessage ?: "Blue AI request failed.")
            }
        }
    }

    fun resetAiChat() {
        _aiTurns.value = listOf(
            AiChatTurn(
                isUser = false,
                text = "Fresh session ready! Ask me anything in English, Sinhala, or Singlish."
            )
        )
        _aiStreamState.value = UiState.Success("")
    }

    private fun unwrapFirestoreError(error: Throwable): Throwable? {
        val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (fe == null && error is CancellationException) return null
        return fe ?: error
    }

    private companion object {
        const val TAG = "SocialCallsAiVM"
    }
}
