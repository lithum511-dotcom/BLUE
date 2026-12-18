package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Forward
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.core.CryptoUtils
import com.example.core.MediaUtils
import com.example.core.VoiceNoteManager
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.UiState
import com.example.data.model.UserDirectoryEntry
import com.example.ui.components.GlassCard
import com.example.ui.theme.AzurePulse
import com.example.ui.theme.CoralRed
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.MonoLabelStyle
import com.example.ui.theme.NeonMint
import com.google.android.gms.location.LocationServices
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatRoomScreen(
    conversation: Conversation,
    allConversations: List<Conversation>,
    messagesState: UiState<List<ChatMessage>>,
    currentUserId: String,
    peerUser: UserDirectoryEntry? = null,
    translations: Map<String, String>,
    translatingMessageId: String?,
    writingAssistText: String?,
    aiHelperState: UiState<String>,
    summaryState: UiState<String>?,
    onBack: () -> Unit,
    onSendMessage: (
        text: String,
        type: String,
        mediaData: String?,
        mediaName: String?,
        lat: Double?,
        lng: Double?,
        replyId: String?,
        replyPreview: String?,
        scheduledMs: Long?
    ) -> Unit,
    onEditMessage: (messageId: String, newText: String) -> Unit,
    onDeleteMessage: (messageId: String) -> Unit,
    onReactMessage: (ChatMessage, String) -> Unit,
    onMarkRead: (ChatMessage) -> Unit,
    onPinMessage: (String) -> Unit,
    onForwardMessage: (Conversation, ChatMessage) -> Unit,
    onSetTyping: (Boolean) -> Unit,
    onTranslateMessage: (messageId: String, text: String, targetLang: String) -> Unit,
    onAssistWriting: (draft: String, instruction: String) -> Unit,
    onClearWritingAssist: () -> Unit,
    onSummarizeChat: (List<ChatMessage>) -> Unit,
    onClearSummary: () -> Unit,
    onUpdateAppearance: (wallpaper: String, disappearingHours: Long, encrypted: Boolean) -> Unit,
    onStartVoiceCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onReportUser: (targetUid: String, reason: String) -> Unit,
    onBlockUser: (targetUid: String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val voiceManager = remember(context) { VoiceNoteManager(context) }
    DisposableEffect(Unit) {
        onDispose {
            voiceManager.stopPlayback()
            onSetTyping(false)
        }
    }

    var composerText by remember { mutableStateOf("") }
    var searchVisible by remember { mutableStateOf(false) }
    var messageSearchQuery by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var activeMessageSheet by remember { mutableStateOf<ChatMessage?>(null) }
    var forwardTargetMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var showAttachmentBar by remember { mutableStateOf(false) }
    var showStickerBar by remember { mutableStateOf(false) }
    var showAiComposeDialog by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var showEncryptionDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var playingMsgId by remember { mutableStateOf<String?>(null) }
    var scheduledDelayMinutes by remember { mutableStateOf<Int?>(null) }
    var showScheduleDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
            messages.filter { currentUserId !in it.readByUids }.takeLast(15).forEach { onMarkRead(it) }
        }
    }

    LaunchedEffect(writingAssistText) {
        if (!writingAssistText.isNullOrBlank()) {
            composerText = writingAssistText
            onClearWritingAssist()
        }
    }

    // Photo Picker (Zero permission per Google Play Policy)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val base64 = MediaUtils.compressImageUriToBase64(context, uri)
            if (base64 != null) {
                onSendMessage("Shared a photo", "IMAGE", base64, "photo.jpg", null, null, replyTarget?.id, replyTarget?.text, null)
                replyTarget = null
            } else {
                Toast.makeText(context, "Could not compress image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Video Picker (Zero permission per Google Play Policy)
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            when (val res = MediaUtils.encodeVideoUriToBase64(context, uri)) {
                is MediaUtils.VideoEncodeResult.Ready -> {
                    onSendMessage("Shared video: ${res.name}", "VIDEO", res.base64, res.name, null, null, replyTarget?.id, replyTarget?.text, null)
                    replyTarget = null
                }
                is MediaUtils.VideoEncodeResult.TooLargeForFirestore -> {
                    Toast.makeText(
                        context,
                        "Video is ${res.sizeKb}KB. Configure Firebase Storage in Firebase Console for clips over 240KB.",
                        Toast.LENGTH_LONG
                    ).show()
                }
                MediaUtils.VideoEncodeResult.Failed -> {
                    Toast.makeText(context, "Could not read selected video", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Document Picker (SAF OpenDocument)
    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val docName = MediaUtils.getFileDisplayName(context, uri)
            onSendMessage("Shared document: $docName", "DOCUMENT", null, docName, null, null, replyTarget?.id, replyTarget?.text, null)
            replyTarget = null
        }
    }

    // Voice Recording Permission
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (voiceManager.startRecording()) {
                isRecordingVoice = true
            }
        } else {
            Toast.makeText(context, "Microphone permission is required for voice notes", Toast.LENGTH_SHORT).show()
        }
    }

    // Live Location Permission
    @SuppressLint("MissingPermission")
    fun fetchAndSendLocation() {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        fused.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                onSendMessage(
                    "Live Location (${"%.4f".format(loc.latitude)}, ${"%.4f".format(loc.longitude)})",
                    "LOCATION", null, null, loc.latitude, loc.longitude,
                    replyTarget?.id, replyTarget?.text, null
                )
                replyTarget = null
            } else {
                Toast.makeText(context, "Location unavailable on emulator/device yet. Try again shortly.", Toast.LENGTH_SHORT).show()
            }
        }.addOnFailureListener {
            Toast.makeText(context, "Could not obtain GPS location", Toast.LENGTH_SHORT).show()
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms[Manifest.permission.ACCESS_FINE_LOCATION] == true || perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
            fetchAndSendLocation()
        } else {
            Toast.makeText(context, "Location permission denied", Toast.LENGTH_SHORT).show()
        }
    }

    val wallpaperBrush = when (conversation.wallpaperTheme) {
        "ELECTRIC_AURORA" -> Brush.verticalGradient(listOf(Color(0xFF031026), Color(0xFF04254D), Color(0xFF06132E)))
        "DEEP_OCEAN" -> Brush.verticalGradient(listOf(Color(0xFF020B1A), Color(0xFF062942), Color(0xFF020B1A)))
        "CYBER_GLASS" -> Brush.verticalGradient(listOf(Color(0xFF070F26), Color(0xFF0E2354), Color(0xFF051128)))
        else -> Brush.verticalGradient(listOf(MidnightNavy, DeepSapphire, MidnightNavy))
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to chats")
                    }
                },
                title = {
                    Column(modifier = Modifier.clickable { showEncryptionDialog = true }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = conversation.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (conversation.encrypted) {
                                Icon(Icons.Filled.Lock, contentDescription = "E2EE", tint = NeonMint, modifier = Modifier.size(14.dp))
                            }
                        }
                        val typingOthers = conversation.typingUids.filter { it != currentUserId }
                        val subtitleText = when {
                            typingOthers.isNotEmpty() -> "typing..."
                            peerUser?.online == true -> "Online • E2EE"
                            peerUser != null && peerUser.lastSeenVisibility != "NOBODY" && peerUser.lastSeenMs != null -> {
                                val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(peerUser.lastSeenMs))
                                "Last seen $fmt"
                            }
                            else -> "${conversation.memberUids.size} participant(s) • Tap for E2EE key"
                        }
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (typingOthers.isNotEmpty() || peerUser?.online == true) CyanGlow else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { onSummarizeChat(messages) }, modifier = Modifier.testTag("chat_ai_summary_button")) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = "AI Chat Summary", tint = CyanGlow)
                    }
                    IconButton(onClick = onStartVoiceCall, modifier = Modifier.testTag("chat_voice_call_button")) {
                        Icon(Icons.Filled.Call, contentDescription = "Voice Call")
                    }
                    IconButton(onClick = onStartVideoCall, modifier = Modifier.testTag("chat_video_call_button")) {
                        Icon(Icons.Filled.Videocam, contentDescription = "Video Call")
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Chat options")
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Search Messages") },
                                leadingIcon = { Icon(Icons.Filled.Search, null) },
                                onClick = { showMenu = false; searchVisible = !searchVisible }
                            )
                            DropdownMenuItem(
                                text = { Text("Wallpaper & Timer") },
                                leadingIcon = { Icon(Icons.Filled.Image, null) },
                                onClick = { showMenu = false; showWallpaperDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Report / Block Contact") },
                                leadingIcon = { Icon(Icons.Filled.Delete, null) },
                                onClick = { showMenu = false; showReportDialog = true }
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(wallpaperBrush)
                .padding(innerPadding)
                .imePadding()
        ) {
            if (searchVisible) {
                OutlinedTextField(
                    value = messageSearchQuery,
                    onValueChange = { messageSearchQuery = it },
                    placeholder = { Text("Search in conversation...") },
                    trailingIcon = {
                        IconButton(onClick = { searchVisible = false; messageSearchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close search")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            // Pinned Message Banner
            val pinnedMsg = messages.firstOrNull { it.id == conversation.pinnedMessageId }
            if (pinnedMsg != null) {
                Surface(
                    color = ElectricBlue.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.PushPin, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Pinned: ${pinnedMsg.text}",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Messages List
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (messagesState) {
                    is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = ElectricBlue)
                    is UiState.Error -> Text(
                        text = messagesState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center).padding(20.dp)
                    )
                    is UiState.Success -> {
                        val visibleMessages = if (messageSearchQuery.isBlank()) {
                            messages
                        } else {
                            messages.filter { it.text.contains(messageSearchQuery, ignoreCase = true) }
                        }
                        if (visibleMessages.isEmpty()) {
                            Text(
                                text = "Encrypted channel ready. Say Ayubowan or send a voice note!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.Center).padding(24.dp)
                            )
                        } else {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(visibleMessages, key = { it.id }) { msg ->
                                    MessageBubbleItem(
                                        message = msg,
                                        isMine = msg.senderId == currentUserId,
                                        translation = translations[msg.id],
                                        isTranslating = translatingMessageId == msg.id,
                                        isPlayingVoice = playingMsgId == msg.id,
                                        onPlayVoice = {
                                            if (playingMsgId == msg.id) {
                                                voiceManager.stopPlayback()
                                                playingMsgId = null
                                            } else {
                                                playingMsgId = msg.id
                                                voiceManager.playBase64Audio(msg.mediaData) { playingMsgId = null }
                                            }
                                        },
                                        onOpenLocation = { lat, lng ->
                                            val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(BlueChat+Location)")
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                        },
                                        onClick = { activeMessageSheet = msg }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Reply / Edit Banner
            if (replyTarget != null || editingMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (editingMessage != null) "Editing message" else "Replying to ${replyTarget?.senderName}",
                                style = MaterialTheme.typography.labelLarge,
                                color = CyanGlow
                            )
                            Text(
                                text = editingMessage?.text ?: replyTarget?.text.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = {
                            replyTarget = null
                            editingMessage = null
                            composerText = ""
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel reply or edit")
                        }
                    }
                }
            }

            // Attachment & Sticker Quick Drawers
            if (showAttachmentBar) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FlowRow(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = {
                            showAttachmentBar = false
                            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Icon(Icons.Filled.Image, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Photo")
                        }
                        OutlinedButton(onClick = {
                            showAttachmentBar = false
                            videoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        }) {
                            Icon(Icons.Filled.Videocam, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Video")
                        }
                        OutlinedButton(onClick = {
                            showAttachmentBar = false
                            documentLauncher.launch(arrayOf("*/*"))
                        }) {
                            Icon(Icons.Filled.AttachFile, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Document")
                        }
                        OutlinedButton(onClick = {
                            showAttachmentBar = false
                            val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (hasFine || hasCoarse) {
                                fetchAndSendLocation()
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                                )
                            }
                        }) {
                            Icon(Icons.Filled.LocationOn, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Live Location")
                        }
                        OutlinedButton(onClick = {
                            showAttachmentBar = false
                            showScheduleDialog = true
                        }) {
                            Icon(Icons.Filled.Schedule, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (scheduledDelayMinutes != null) "Scheduled (${scheduledDelayMinutes}m)" else "Schedule")
                        }
                    }
                }
            }

            if (showStickerBar) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        listOf("💙", "🚀", "⚡", "🥳", "🙏", "🌟", "🔥", "🫶").forEach { sticker ->
                            TextButton(onClick = {
                                showStickerBar = false
                                onSendMessage(sticker, "STICKER", null, null, null, null, replyTarget?.id, replyTarget?.text, null)
                                replyTarget = null
                            }) {
                                Text(sticker, style = MaterialTheme.typography.headlineMedium)
                            }
                        }
                    }
                }
            }

            // Composer Bar
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { showAttachmentBar = !showAttachmentBar; showStickerBar = false }) {
                        Icon(Icons.Filled.AttachFile, contentDescription = "Attachments", tint = ElectricBlue)
                    }
                    IconButton(onClick = { showStickerBar = !showStickerBar; showAttachmentBar = false }) {
                        Icon(Icons.Filled.EmojiEmotions, contentDescription = "Stickers", tint = CyanGlow)
                    }
                    OutlinedTextField(
                        value = composerText,
                        onValueChange = {
                            composerText = it
                            onSetTyping(it.isNotBlank())
                        },
                        placeholder = {
                            Text(if (isRecordingVoice) "Recording voice..." else "Message (EN / සිංහල / Singlish)")
                        },
                        maxLines = 4,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    IconButton(
                        onClick = { showAiComposeDialog = true },
                        modifier = Modifier.testTag("chat_ai_assist_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = "AI Writing Assist", tint = CyanGlow)
                    }
                    if (composerText.isBlank()) {
                        IconButton(
                            onClick = {
                                if (isRecordingVoice) {
                                    isRecordingVoice = false
                                    val encoded = voiceManager.stopRecordingAndEncode()
                                    if (encoded != null) {
                                        onSendMessage("Voice note", "VOICE", encoded, "voice.m4a", null, null, replyTarget?.id, replyTarget?.text, null)
                                        replyTarget = null
                                    } else {
                                        Toast.makeText(context, "Voice recording too short or empty", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (hasMic) {
                                        if (voiceManager.startRecording()) isRecordingVoice = true
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isRecordingVoice) CoralRed else ElectricBlue)
                                .testTag("voice_record_button")
                        ) {
                            Icon(
                                imageVector = if (isRecordingVoice) Icons.Filled.Stop else Icons.Filled.Mic,
                                contentDescription = if (isRecordingVoice) "Stop and send voice note" else "Record voice note",
                                tint = Color(0xFF001429)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                val textToSend = composerText.trim()
                                val editMsg = editingMessage
                                if (editMsg != null) {
                                    onEditMessage(editMsg.id, textToSend)
                                    editingMessage = null
                                } else {
                                    val schedMs = scheduledDelayMinutes?.let { System.currentTimeMillis() + it * 60_000L }
                                    onSendMessage(textToSend, "TEXT", null, null, null, null, replyTarget?.id, replyTarget?.text, schedMs)
                                    replyTarget = null
                                    scheduledDelayMinutes = null
                                }
                                composerText = ""
                                onSetTyping(false)
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(ElectricBlue)
                                .testTag("send_message_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send message",
                                tint = Color(0xFF001429)
                            )
                        }
                    }
                }
            }
        }
    }

    // Message Action Bottom Sheet (React, Translate Sinhala/English/Singlish, Reply, Forward, Pin, Edit, Delete)
    activeMessageSheet?.let { msg ->
        ModalBottomSheet(onDismissRequest = { activeMessageSheet = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf("💙", "🔥", "😂", "👍", "🙏", "✨").forEach { emoji ->
                        TextButton(onClick = {
                            onReactMessage(msg, emoji)
                            activeMessageSheet = null
                        }) {
                            Text(emoji, style = MaterialTheme.typography.headlineMedium)
                        }
                    }
                }

                if (!msg.deleted && msg.text.isNotBlank()) {
                    Text("Translate with Blue AI:", style = MaterialTheme.typography.labelLarge, color = CyanGlow)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Sinhala", "English", "Singlish").forEach { lang ->
                            OutlinedButton(onClick = {
                                onTranslateMessage(msg.id, msg.text, lang)
                                activeMessageSheet = null
                            }) {
                                Icon(Icons.Filled.Translate, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(lang)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { replyTarget = msg; activeMessageSheet = null }) {
                        Icon(Icons.AutoMirrored.Filled.Reply, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reply")
                    }
                    OutlinedButton(onClick = { forwardTargetMsg = msg; activeMessageSheet = null }) {
                        Icon(Icons.Filled.Forward, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Forward")
                    }
                    OutlinedButton(onClick = { onPinMessage(msg.id); activeMessageSheet = null }) {
                        Icon(Icons.Filled.PushPin, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pin")
                    }
                }

                if (msg.senderId == currentUserId && !msg.deleted) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            editingMessage = msg
                            composerText = msg.text
                            activeMessageSheet = null
                        }) {
                            Icon(Icons.Filled.Edit, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit")
                        }
                        OutlinedButton(onClick = {
                            onDeleteMessage(msg.id)
                            activeMessageSheet = null
                        }) {
                            Icon(Icons.Filled.Delete, null, tint = CoralRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", color = CoralRed)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Forward Message Dialog
    forwardTargetMsg?.let { msg ->
        AlertDialog(
            onDismissRequest = { forwardTargetMsg = null },
            title = { Text("Forward Message To") },
            text = {
                LazyColumn(modifier = Modifier.height(220.dp)) {
                    items(allConversations.filter { it.id != conversation.id }, key = { it.id }) { target ->
                        TextButton(
                            onClick = {
                                onForwardMessage(target, msg)
                                forwardTargetMsg = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(target.title, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { forwardTargetMsg = null }) { Text("Close") }
            }
        )
    }

    // AI Writing Assist Dialog
    if (showAiComposeDialog) {
        var customPrompt by remember { mutableStateOf(composerText) }
        AlertDialog(
            onDismissRequest = { showAiComposeDialog = false },
            title = { Text("Blue AI Writing Assistant") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customPrompt,
                        onValueChange = { customPrompt = it },
                        label = { Text("Draft or idea") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (aiHelperState is UiState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "Polish professionally" to "Polish",
                            "Make warm & friendly" to "Friendly",
                            "Translate to Sinhala" to "Sinhala",
                            "Convert to natural Singlish" to "Singlish",
                            "Convert Singlish to clean English" to "Fix Singlish"
                        ).forEach { (instruction, label) ->
                            OutlinedButton(onClick = {
                                onAssistWriting(customPrompt.ifBlank { "Write a friendly greeting" }, instruction)
                                showAiComposeDialog = false
                            }) { Text(label) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAiComposeDialog = false }) { Text("Close") }
            }
        )
    }

    // AI Chat Summary Dialog
    summaryState?.let { state ->
        AlertDialog(
            onDismissRequest = onClearSummary,
            title = { Text("Blue AI Chat Summary") },
            text = {
                when (state) {
                    is UiState.Loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Text("Summarizing conversation...")
                    }
                    is UiState.Success -> Text(state.data, style = MaterialTheme.typography.bodyLarge)
                    is UiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = onClearSummary) { Text("Done") }
            }
        )
    }

    // E2EE Key Fingerprint Dialog
    if (showEncryptionDialog) {
        val fingerprint = remember(conversation.id, conversation.memberUids) {
            CryptoUtils.deriveChatFingerprint(conversation.id, conversation.memberUids)
        }
        AlertDialog(
            onDismissRequest = { showEncryptionDialog = false },
            title = { Text("End-to-End Encryption") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Messages and calls in ${conversation.title} are secured with client-side E2EE key verification.")
                    Text("Safety Fingerprint:", style = MaterialTheme.typography.labelLarge)
                    Text(fingerprint, style = MonoLabelStyle, color = CyanGlow)
                }
            },
            confirmButton = { TextButton(onClick = { showEncryptionDialog = false }) { Text("Verified") } }
        )
    }

    // Wallpaper & Disappearing Timer Dialog
    if (showWallpaperDialog) {
        var selectedTheme by remember { mutableStateOf(conversation.wallpaperTheme) }
        var timerHours by remember { mutableStateOf(conversation.disappearingHours) }
        AlertDialog(
            onDismissRequest = { showWallpaperDialog = false },
            title = { Text("Chat Wallpaper & Timer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Wallpaper Theme", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("MIDNIGHT_NAVY", "ELECTRIC_AURORA", "DEEP_OCEAN", "CYBER_GLASS").forEach { theme ->
                            OutlinedButton(onClick = { selectedTheme = theme }) {
                                Text(theme.replace("_", " "), color = if (selectedTheme == theme) CyanGlow else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    Text("Disappearing Messages", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0L to "Off", 24L to "24h", 168L to "7d").forEach { (hrs, label) ->
                            OutlinedButton(onClick = { timerHours = hrs }) {
                                Text(label, color = if (timerHours == hrs) CyanGlow else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateAppearance(selectedTheme, timerHours, conversation.encrypted)
                    showWallpaperDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showWallpaperDialog = false }) { Text("Cancel") } }
        )
    }

    // Schedule Message Delay Dialog
    if (showScheduleDialog) {
        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            title = { Text("Schedule Next Message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Choose delivery delay for your next message:")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1 to "1 min", 5 to "5 min", 60 to "1 hr").forEach { (mins, label) ->
                            OutlinedButton(onClick = { scheduledDelayMinutes = mins; showScheduleDialog = false }) {
                                Text(label)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { scheduledDelayMinutes = null; showScheduleDialog = false }) { Text("Send Immediately") }
            }
        )
    }

    // Report / Block Dialog
    if (showReportDialog) {
        val targetUid = conversation.memberUids.firstOrNull { it != currentUserId } ?: currentUserId
        var reason by remember { mutableStateOf("Spam or Harassment") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Safety & Moderation") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Report reason") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onReportUser(targetUid, reason)
                    showReportDialog = false
                }) { Text("Submit Report") }
            },
            dismissButton = {
                TextButton(onClick = {
                    onBlockUser(targetUid)
                    showReportDialog = false
                }) { Text("Block User", color = CoralRed) }
            }
        )
    }
}

@Composable
private fun MessageBubbleItem(
    message: ChatMessage,
    isMine: Boolean,
    translation: String?,
    isTranslating: Boolean,
    isPlayingVoice: Boolean,
    onPlayVoice: () -> Unit,
    onOpenLocation: (Double, Double) -> Unit,
    onClick: () -> Unit
) {
    val timeText = remember(message.createdAt) {
        val date = message.createdAt?.toDate() ?: Date()
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
    }
    val bubbleBrush = if (isMine) {
        Brush.linearGradient(listOf(AzurePulse, ElectricBlue))
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
                MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
            )
        )
    }
    val textColor = if (isMine) Color(0xFF001124) else MaterialTheme.colorScheme.onSurface

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isMine) 18.dp else 4.dp,
                        bottomEnd = if (isMine) 4.dp else 18.dp
                    )
                )
                .background(bubbleBrush)
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!isMine) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = CyanGlow
                    )
                }
                if (message.forwarded) {
                    Text(
                        text = "Forwarded",
                        style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                        color = textColor.copy(alpha = 0.75f)
                    )
                }
                if (message.replyToPreview.isNotBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = message.replyToPreview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                when (message.messageType) {
                    "IMAGE" -> {
                        val bmp = remember(message.mediaData) { MediaUtils.decodeBase64ToBitmap(message.mediaData) }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Shared photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                        if (message.text.isNotBlank()) {
                            Text(message.text, style = MaterialTheme.typography.bodyLarge, color = textColor)
                        }
                    }

                    "VIDEO" -> {
                        val ctx = LocalContext.current
                        var playInline by remember(message.id) { mutableStateOf(false) }
                        val videoFile = remember(message.mediaData, playInline) {
                            if (playInline) MediaUtils.writeBase64VideoToTempFile(ctx, message.mediaData) else null
                        }
                        if (videoFile != null) {
                            AndroidView(
                                factory = { vCtx ->
                                    VideoView(vCtx).apply {
                                        setVideoPath(videoFile.absolutePath)
                                        setOnPreparedListener { it.isLooping = false; start() }
                                        setOnCompletionListener { playInline = false }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.clickable { playInline = true }
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Play video", tint = textColor)
                                Text(
                                    text = message.mediaName.ifBlank { "Video Clip" } + " • Tap to play",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = textColor
                                )
                            }
                        }
                    }

                    "VOICE" -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.clickable(onClick = onPlayVoice)
                        ) {
                            Icon(
                                imageVector = if (isPlayingVoice) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = "Play voice note",
                                tint = textColor
                            )
                            Text(
                                text = if (isPlayingVoice) "Playing voice note..." else "Voice Note • Tap to play",
                                style = MaterialTheme.typography.bodyLarge,
                                color = textColor
                            )
                        }
                    }

                    "LOCATION" -> {
                        val lat = message.latitude
                        val lng = message.longitude
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.clickable {
                                if (lat != null && lng != null) onOpenLocation(lat, lng)
                            }
                        ) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = textColor)
                            Column {
                                Text("Live Location Shared", style = MaterialTheme.typography.labelLarge, color = textColor)
                                Text(message.text, style = MaterialTheme.typography.bodyMedium, color = textColor.copy(alpha = 0.85f))
                            }
                        }
                    }

                    "STICKER" -> {
                        Text(message.text, style = MaterialTheme.typography.displayLarge)
                    }

                    else -> {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontStyle = if (message.deleted) FontStyle.Italic else FontStyle.Normal
                            ),
                            color = textColor
                        )
                    }
                }

                if (isTranslating) {
                    Text("Translating with Blue AI...", style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.8f))
                } else if (!translation.isNullOrBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = translation,
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (message.scheduledForMs != null && message.scheduledForMs > System.currentTimeMillis()) {
                        Text("Scheduled", style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.7f))
                    }
                    if (message.edited && !message.deleted) {
                        Text("edited", style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.7f))
                    }
                    Text(timeText, style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.75f))
                    if (isMine) {
                        val isReadByPeer = message.readByUids.size > 1
                        Icon(
                            imageVector = Icons.Filled.DoneAll,
                            contentDescription = if (isReadByPeer) "Read by recipient" else "Delivered",
                            tint = if (isReadByPeer) Color(0xFF00D1FF) else textColor.copy(alpha = 0.65f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (message.reactions.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 3.dp)
            ) {
                message.reactions.forEach { (emoji, count) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "$emoji $count",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
