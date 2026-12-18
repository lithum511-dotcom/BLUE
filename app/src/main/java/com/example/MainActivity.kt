package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.CryptoUtils
import com.example.core.authStateFlow
import com.example.core.configureAppCheck
import com.example.core.signOutUser
import com.example.data.model.UiState
import com.example.data.preferences.PreferencesManager
import com.example.data.repository.BlueAiRepository
import com.example.data.repository.MessagingRepository
import com.example.data.repository.SocialAndAdminRepository
import com.example.data.repository.UserAccountRepository
import com.example.ui.components.AnimatedBlueChatLogo
import com.example.ui.components.BlueChatBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.QrIdentityCard
import com.example.ui.screens.ActiveCallScreen
import com.example.ui.screens.ActiveCallSession
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BlueAiScreen
import com.example.ui.screens.CallsScreen
import com.example.ui.screens.ChatRoomScreen
import com.example.ui.screens.ChatsListScreen
import com.example.ui.screens.SettingsAndAdminScreen
import com.example.ui.screens.StoriesAndChannelsScreen
import com.example.ui.theme.BlueChatTheme
import com.example.ui.viewmodel.MainChatViewModel
import com.example.ui.viewmodel.SocialCallsAiViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private data class NavTabItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopTabs = listOf(
    NavTabItem("Chats", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_chats"),
    NavTabItem("Stories", Icons.Filled.AutoStories, Icons.Outlined.AutoStories, "nav_stories"),
    NavTabItem("Calls", Icons.Filled.Call, Icons.Outlined.Call, "nav_calls"),
    NavTabItem("Blue AI", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_blue_ai"),
    NavTabItem("More", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_more")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val prefs = remember(context) { PreferencesManager(context.applicationContext) }
            val darkThemeOverride by prefs.darkThemePreference.collectAsStateWithLifecycle(initialValue = null)
            val appLockPinHash by prefs.appLockPinHash.collectAsStateWithLifecycle(initialValue = null)
            val useDark = darkThemeOverride ?: isSystemInDarkTheme()

            BlueChatTheme(darkTheme = useDark) {
                BlueChatRoot(
                    prefs = prefs,
                    darkThemeOverride = darkThemeOverride,
                    appLockPinHash = appLockPinHash
                )
            }
        }
    }
}

@Composable
private fun BlueChatRoot(
    prefs: PreferencesManager,
    darkThemeOverride: Boolean?,
    appLockPinHash: String?
) {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var unlocked by remember(appLockPinHash) { mutableStateOf(appLockPinHash.isNullOrBlank()) }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else if (!unlocked && !appLockPinHash.isNullOrBlank()) {
        PinLockGate(
            expectedHash = appLockPinHash,
            onUnlocked = { unlocked = true }
        )
    } else {
        val uid = user.uid
        key(uid) {
            BlueChatAuthenticatedShell(
                currentUserId = uid,
                prefs = prefs,
                darkThemeOverride = darkThemeOverride,
                appLockEnabled = !appLockPinHash.isNullOrBlank()
            )
        }
    }
}

@Composable
private fun PinLockGate(
    expectedHash: String,
    onUnlocked: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    BlueChatBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(), cornerRadius = 24.dp) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedBlueChatLogo(size = 84.dp)
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Blue Chat Locked", style = MaterialTheme.typography.headlineMedium)
                    Text("Enter your 2FA PIN to unlock messages", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = pin,
                        onValueChange = {
                            if (it.length <= 6) {
                                pin = it.filter { ch -> ch.isDigit() }
                                error = false
                            }
                        },
                        label = { Text("Security PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        isError = error,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (error) {
                        Text("Incorrect PIN", color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = {
                            if (CryptoUtils.hashPin(pin) == expectedHash) onUnlocked() else error = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Unlock") }
                }
            }
        }
    }
}

@Composable
private fun BlueChatAuthenticatedShell(
    currentUserId: String,
    prefs: PreferencesManager,
    darkThemeOverride: Boolean?,
    appLockEnabled: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val mainVm: MainChatViewModel = viewModel(
        key = "main_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                MainChatViewModel(
                    userRepo = UserAccountRepository(db),
                    msgRepo = MessagingRepository(db),
                    socialRepo = SocialAndAdminRepository(db),
                    aiRepo = BlueAiRepository(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val socialVm: SocialCallsAiViewModel = viewModel(
        key = "social_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                SocialCallsAiViewModel(
                    socialRepo = SocialAndAdminRepository(db),
                    userRepo = UserAccountRepository(db),
                    aiRepo = BlueAiRepository(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    LaunchedEffect(currentUserId) {
        mainVm.bootstrapUser(context.applicationContext)
    }

    val myProfile by mainVm.myProfile.collectAsStateWithLifecycle()
    val privateAccount by mainVm.privateAccount.collectAsStateWithLifecycle()
    val directoryState by mainVm.directoryUsers.collectAsStateWithLifecycle()
    val conversationsState by mainVm.conversations.collectAsStateWithLifecycle()
    val selectedConversationId by mainVm.selectedConversationId.collectAsStateWithLifecycle()
    val messagesState by mainVm.messagesState.collectAsStateWithLifecycle()
    val translations by mainVm.translations.collectAsStateWithLifecycle()
    val translatingMessageId by mainVm.translatingMessageId.collectAsStateWithLifecycle()
    val writingAssistText by mainVm.writingAssistText.collectAsStateWithLifecycle()
    val aiHelperState by mainVm.aiHelperState.collectAsStateWithLifecycle()
    val summaryState by mainVm.summaryState.collectAsStateWithLifecycle()
    val sessions by mainVm.sessions.collectAsStateWithLifecycle()
    val blockedUsers by mainVm.blockedUsers.collectAsStateWithLifecycle()
    val systemConfig by mainVm.systemConfig.collectAsStateWithLifecycle()
    val actionStatus by mainVm.actionStatus.collectAsStateWithLifecycle()

    val storiesState by socialVm.stories.collectAsStateWithLifecycle()
    val channelsState by socialVm.channels.collectAsStateWithLifecycle()
    val selectedChannelId by socialVm.selectedChannelId.collectAsStateWithLifecycle()
    val channelPostsState by socialVm.channelPosts.collectAsStateWithLifecycle()
    val callsState by socialVm.calls.collectAsStateWithLifecycle()
    val isAdmin by socialVm.isAdmin.collectAsStateWithLifecycle()
    val reportsState by socialVm.reports.collectAsStateWithLifecycle()
    val adminUsersState by socialVm.adminUsers.collectAsStateWithLifecycle()
    val aiTurns by socialVm.aiTurns.collectAsStateWithLifecycle()
    val aiStreamState by socialVm.aiStreamState.collectAsStateWithLifecycle()
    val socialStatus by socialVm.statusMessage.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var activeCall by remember { mutableStateOf<ActiveCallSession?>(null) }
    var showQrModal by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionStatus) {
        actionStatus?.let {
            snackbarHostState.showSnackbar(it)
            mainVm.clearStatus()
        }
    }
    LaunchedEffect(socialStatus) {
        socialStatus?.let {
            snackbarHostState.showSnackbar(it)
            socialVm.clearStatus()
        }
    }

    val allConversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val openedConversation = allConversations.firstOrNull { it.id == selectedConversationId }
    val myDisplayName = myProfile?.displayName ?: Firebase.auth.currentUser?.displayName ?: "Blue User"

    if (activeCall != null) {
        val session = activeCall!!
        ActiveCallScreen(
            session = session,
            onHangUp = { duration ->
                socialVm.endCall(session.callId, duration)
                activeCall = null
            }
        )
        return
    }

    if (openedConversation != null) {
        ChatRoomScreen(
            conversation = openedConversation,
            allConversations = allConversations,
            messagesState = messagesState,
            currentUserId = currentUserId,
            translations = translations,
            translatingMessageId = translatingMessageId,
            writingAssistText = writingAssistText,
            aiHelperState = aiHelperState,
            summaryState = summaryState,
            onBack = { mainVm.selectConversation(null) },
            onSendMessage = { text, type, mediaData, mediaName, lat, lng, replyId, replyPreview, schedMs ->
                mainVm.sendMessage(openedConversation, text, type, mediaData, mediaName, lat, lng, replyId, replyPreview, false, schedMs)
            },
            onEditMessage = { msgId, newText -> mainVm.editMessage(openedConversation.id, msgId, newText) },
            onDeleteMessage = { msgId -> mainVm.deleteMessage(openedConversation.id, msgId) },
            onReactMessage = { msg, emoji -> mainVm.reactToMessage(openedConversation.id, msg, emoji) },
            onMarkRead = { msg -> mainVm.markMessageRead(openedConversation.id, msg) },
            onPinMessage = { msgId -> mainVm.pinMessage(openedConversation.id, msgId) },
            onForwardMessage = { target, msg -> mainVm.forwardMessage(target, msg) },
            onSetTyping = { typing -> mainVm.setTyping(openedConversation, typing) },
            onTranslateMessage = { msgId, text, lang -> mainVm.translateMessage(msgId, text, lang) },
            onAssistWriting = { draft, instr -> mainVm.assistWriting(draft, instr) },
            onClearWritingAssist = { mainVm.clearWritingAssist() },
            onSummarizeChat = { msgs -> mainVm.summarizeConversation(openedConversation.title, msgs) },
            onClearSummary = { mainVm.clearSummary() },
            onUpdateAppearance = { theme, hours, enc ->
                mainVm.updateConversationSettings(openedConversation.id, theme, hours, enc)
            },
            onStartVoiceCall = {
                socialVm.startCall(myDisplayName, openedConversation.title, openedConversation.memberUids, "VOICE") { id ->
                    activeCall = ActiveCallSession(id, openedConversation.title, "VOICE")
                }
            },
            onStartVideoCall = {
                socialVm.startCall(myDisplayName, openedConversation.title, openedConversation.memberUids, "VIDEO") { id ->
                    activeCall = ActiveCallSession(id, openedConversation.title, "VIDEO")
                }
            },
            onReportUser = { targetUid, reason ->
                socialVm.submitReport(targetUid, openedConversation.id, reason, "Reported from chat ${openedConversation.title}")
            },
            onBlockUser = { targetUid ->
                mainVm.blockUser(targetUid, "Blocked from chat")
            }
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        TopTabs.forEachIndexed { idx, item ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == idx) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            BlueChatBackdrop(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
                            Spacer(Modifier.height(16.dp))
                            TopTabs.forEachIndexed { idx, item ->
                                NavigationRailItem(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    icon = {
                                        Icon(
                                            imageVector = if (selectedTab == idx) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = { Text(item.label) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "tab_transition",
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    ) { tab ->
                        when (tab) {
                            0 -> ChatsListScreen(
                                currentUserId = currentUserId,
                                conversationsState = conversationsState,
                                directoryState = directoryState,
                                storiesState = storiesState,
                                systemConfig = systemConfig,
                                onOpenConversation = { mainVm.selectConversation(it.id) },
                                onCreateConversation = { title, type, members, enc, hrs ->
                                    mainVm.createConversation(title, type, members, enc, hrs)
                                },
                                onOpenStoriesTab = { selectedTab = 1 },
                                onOpenQrDialog = { showQrModal = true }
                            )

                            1 -> StoriesAndChannelsScreen(
                                currentUserId = currentUserId,
                                currentUserName = myDisplayName,
                                storiesState = storiesState,
                                channelsState = channelsState,
                                selectedChannelId = selectedChannelId,
                                channelPostsState = channelPostsState,
                                onCreateStory = { text, media, grad ->
                                    socialVm.createStory(myDisplayName, myProfile?.avatarData, text, media, grad)
                                },
                                onMarkStoryViewed = { socialVm.markStoryViewed(it) },
                                onSelectChannel = { socialVm.selectChannel(it) },
                                onCreateChannel = { name, desc, cat -> socialVm.createChannel(name, desc, cat) },
                                onToggleSubscribe = { socialVm.toggleChannelSubscribe(it) },
                                onPublishChannelPost = { cid, text -> socialVm.publishChannelPost(cid, myDisplayName, text) }
                            )

                            2 -> CallsScreen(
                                currentUserId = currentUserId,
                                currentUserName = myDisplayName,
                                callsState = callsState,
                                directoryState = directoryState,
                                onStartCall = { calleeName, participants, callType ->
                                    socialVm.startCall(myDisplayName, calleeName, participants, callType) { callId ->
                                        activeCall = ActiveCallSession(callId, calleeName, callType)
                                    }
                                }
                            )

                            3 -> BlueAiScreen(
                                turns = aiTurns,
                                streamState = aiStreamState,
                                aiEnabled = systemConfig?.aiAssistantEnabled ?: true,
                                onSendPrompt = { socialVm.sendAiMessage(it) },
                                onResetChat = { socialVm.resetAiChat() }
                            )

                            else -> SettingsAndAdminScreen(
                                currentUserId = currentUserId,
                                myProfile = myProfile,
                                privateAccount = privateAccount,
                                sessions = sessions,
                                blockedUsers = blockedUsers,
                                darkThemeOverride = darkThemeOverride,
                                appLockEnabled = appLockEnabled,
                                isAdmin = isAdmin,
                                adminUsersState = adminUsersState,
                                reportsState = reportsState,
                                channelsState = channelsState,
                                storiesState = storiesState,
                                systemConfig = systemConfig,
                                onSetThemeMode = { dark -> scope.launch { prefs.setThemeMode(dark) } },
                                onSetAppLockPin = { hash -> scope.launch { prefs.setAppLockPin(hash) } },
                                onUpdateProfile = { name, user, bio, avatar, online, lastSeen, searchable ->
                                    mainVm.updateProfile(name, user, bio, avatar, online, lastSeen, searchable)
                                },
                                onUpdatePrivacy = { phone, twoFa, pinHash, hrs, receipts, lastSeenEn ->
                                    mainVm.updatePrivacy(phone, twoFa, pinHash, hrs, receipts, lastSeenEn)
                                },
                                onRevokeSession = { mainVm.revokeSession(it) },
                                onUnblockUser = { mainVm.unblockUser(it) },
                                onExportEncryptedBackup = { pass -> mainVm.exportEncryptedBackup(pass) },
                                onRestoreEncryptedBackup = { blob, pass -> mainVm.restoreEncryptedBackup(blob, pass) },
                                onResolveReport = { rid, st -> socialVm.resolveReport(rid, st) },
                                onSetUserSuspended = { target, susp -> socialVm.setUserSuspended(target, susp) },
                                onSaveSystemConfig = { banner, aiEn, maxHrs, regOpen ->
                                    socialVm.saveSystemConfig(banner, aiEn, maxHrs, regOpen)
                                },
                                onSignOut = {
                                    signOutUser(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onBeforeSignOut = { mainVm.setOfflineBeforeSignOut() }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showQrModal) {
        AlertDialog(
            onDismissRequest = { showQrModal = false },
            title = { Text("Share Contact QR") },
            text = {
                QrIdentityCard(
                    payload = "bluechat://user/$currentUserId",
                    username = myProfile?.username ?: "blueuser",
                    displayName = myDisplayName
                )
            },
            confirmButton = { TextButton(onClick = { showQrModal = false }) { Text("Done") } }
        )
    }
}
