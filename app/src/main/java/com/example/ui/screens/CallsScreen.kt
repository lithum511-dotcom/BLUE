package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PresentToAll
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.WebRtcCallManager
import com.example.data.model.CallRecord
import com.example.data.model.IceCandidateRecord
import com.example.data.model.UiState
import com.example.data.model.UserDirectoryEntry
import com.example.ui.components.GlassCard
import com.example.ui.components.UserAvatarBadge
import com.example.ui.theme.CoralRed
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.MonoLabelStyle
import com.example.ui.theme.NeonMint
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ActiveCallSession(
    val callId: String,
    val calleeName: String,
    val callType: String,
    val isCaller: Boolean = true,
    val participantUids: List<String> = emptyList(),
    val initialOfferSdp: String = ""
)

@Composable
fun CallsScreen(
    currentUserId: String,
    currentUserName: String,
    callsState: UiState<List<CallRecord>>,
    directoryState: UiState<List<UserDirectoryEntry>>,
    onStartCall: (calleeName: String, participants: List<String>, callType: String) -> Unit,
    onDeleteCall: (callId: String) -> Unit
) {
    val directoryUsers = (directoryState as? UiState.Success)?.data.orEmpty()
        .filter { it.userId != currentUserId && !it.suspended }

    var showStartCallDialog by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf("ALL") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Calls & History", style = MaterialTheme.typography.headlineMedium)
                Text("WebRTC HD Voice & Video", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            OutlinedButton(onClick = { showStartCallDialog = true }, modifier = Modifier.testTag("start_new_call_button")) {
                Icon(Icons.Filled.Call, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("New Call")
            }
        }

        // Quick launch cards
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassCard(
                onClick = { showStartCallDialog = true },
                modifier = Modifier.weight(1f)
            ) {
                Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Call, null, tint = CyanGlow)
                    Spacer(Modifier.height(6.dp))
                    Text("HD Voice", style = MaterialTheme.typography.labelLarge)
                }
            }
            GlassCard(
                onClick = { showStartCallDialog = true },
                modifier = Modifier.weight(1f)
            ) {
                Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Videocam, null, tint = ElectricBlue)
                    Spacer(Modifier.height(6.dp))
                    Text("HD Video", style = MaterialTheme.typography.labelLarge)
                }
            }
            GlassCard(
                onClick = { onStartCall("Group Video Room", directoryUsers.take(4).map { it.userId }, "GROUP_VIDEO") },
                modifier = Modifier.weight(1f)
            ) {
                Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Group, null, tint = NeonMint)
                    Spacer(Modifier.height(6.dp))
                    Text("Group Call", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val filters = listOf(
                "ALL" to "All",
                "INCOMING" to "Incoming",
                "OUTGOING" to "Outgoing",
                "MISSED" to "Missed",
                "VOICE" to "Voice",
                "VIDEO" to "Video"
            )
            items(filters) { (key, label) ->
                FilterChip(
                    selected = selectedFilter == key,
                    onClick = { selectedFilter = key },
                    label = { Text(label) }
                )
            }
        }

        when (callsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                Text(callsState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val filteredList = callsState.data.filter { call ->
                    val isIncoming = call.callerUid != currentUserId
                    val isMissedOrRejected = call.status in listOf("MISSED", "REJECTED")
                    when (selectedFilter) {
                        "INCOMING" -> isIncoming
                        "OUTGOING" -> !isIncoming
                        "MISSED" -> isMissedOrRejected
                        "VOICE" -> call.callType == "VOICE"
                        "VIDEO" -> call.callType == "VIDEO" || call.callType == "GROUP_VIDEO"
                        else -> true
                    }
                }
                if (filteredList.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Filled.Videocam, null, tint = CyanGlow, modifier = Modifier.size(40.dp))
                                Spacer(Modifier.height(10.dp))
                                Text("No call records", style = MaterialTheme.typography.titleMedium)
                                Text("Launch an encrypted WebRTC Voice, Video, or Group call above.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredList, key = { it.id }) { call ->
                            val isIncoming = call.callerUid != currentUserId
                            val isMissed = call.status in listOf("MISSED", "REJECTED")
                            val displayName = if (isIncoming) call.callerName.ifBlank { call.calleeName } else call.calleeName
                            val dateLabel = remember(call.createdAt) {
                                val dt = call.createdAt?.toDate() ?: Date()
                                SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(dt)
                            }
                            val durationLabel = if (call.durationSec > 0L) {
                                "%d:%02d".format(call.durationSec / 60, call.durationSec % 60)
                            } else {
                                call.status
                            }

                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val peerEntry = directoryUsers.firstOrNull {
                                        it.userId == (if (isIncoming) call.callerUid else call.calleeUid)
                                    }
                                    UserAvatarBadge(
                                        displayName = displayName,
                                        avatarBase64 = peerEntry?.avatarData,
                                        online = peerEntry?.online ?: false,
                                        size = 46.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (isMissed) CoralRed else MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = when {
                                                    isMissed -> Icons.AutoMirrored.Filled.CallMissed
                                                    isIncoming -> Icons.AutoMirrored.Filled.CallReceived
                                                    else -> Icons.AutoMirrored.Filled.CallMade
                                                },
                                                contentDescription = null,
                                                tint = if (isMissed) CoralRed else if (isIncoming) NeonMint else CyanGlow,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "${call.callType.replace("_", " ")} • $durationLabel • $dateLabel",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(onClick = {
                                        val otherParticipants = call.participantUids.filter { it != currentUserId }
                                        onStartCall(displayName, otherParticipants, call.callType)
                                    }) {
                                        Icon(
                                            imageVector = if (call.callType == "VOICE") Icons.Filled.Call else Icons.Filled.Videocam,
                                            contentDescription = "Call again",
                                            tint = CyanGlow
                                        )
                                    }
                                    IconButton(onClick = { onDeleteCall(call.id) }) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Delete call record",
                                            tint = CoralRed.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStartCallDialog) {
        var selectedType by remember { mutableStateOf("VIDEO") }
        AlertDialog(
            onDismissRequest = { showStartCallDialog = false },
            title = { Text("Start Encrypted WebRTC Call") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("VOICE" to "Voice", "VIDEO" to "Video", "GROUP_VIDEO" to "Group").forEach { (type, label) ->
                            FilterChip(selected = selectedType == type, onClick = { selectedType = type }, label = { Text(label) })
                        }
                    }
                    if (directoryUsers.isEmpty()) {
                        OutlinedButton(
                            onClick = {
                                showStartCallDialog = false
                                onStartCall("Test Echo Room ($currentUserName)", emptyList(), selectedType)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Start Self Audio/Video Test Call")
                        }
                    } else {
                        directoryUsers.take(8).forEach { contact ->
                            OutlinedButton(
                                onClick = {
                                    showStartCallDialog = false
                                    onStartCall(contact.displayName, listOf(contact.userId), selectedType)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Call ${contact.displayName} (@${contact.username})")
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showStartCallDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun IncomingCallScreen(
    callRecord: CallRecord,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    val context = LocalContext.current
    val infiniteTransition = rememberInfiniteTransition(label = "incoming_ring")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(animation = tween(900), repeatMode = RepeatMode.Reverse),
        label = "pulse"
    )

    BackHandler { onReject() }

    DisposableEffect(callRecord.id) {
        val ringtone = runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            RingtoneManager.getRingtone(context, uri)?.also { it.play() }
        }.getOrNull()

        val vibrator = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 400), 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(longArrayOf(0, 500, 400), 0)
            }
        }

        onDispose {
            runCatching { ringtone?.stop() }
            runCatching { vibrator?.cancel() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MidnightNavy, DeepSapphire, MidnightNavy)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 40.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (callRecord.callType == "VOICE") Icons.Filled.Call else Icons.Filled.Videocam,
                            contentDescription = null,
                            tint = CyanGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (callRecord.callType == "VOICE") "INCOMING VOICE CALL" else "INCOMING VIDEO CALL",
                            style = MonoLabelStyle,
                            color = CyanGlow
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    text = callRecord.callerName.ifBlank { "Blue Chat Contact" },
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "End-to-End Encrypted WebRTC",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NeonMint
                )
            }

            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(156.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(ElectricBlue.copy(alpha = 0.22f))
                )
                UserAvatarBadge(
                    displayName = callRecord.callerName.ifBlank { "Blue" },
                    online = true,
                    size = 118.dp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onReject,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(CoralRed)
                            .testTag("reject_incoming_call_button")
                    ) {
                        Icon(Icons.Filled.CallEnd, contentDescription = "Decline call", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Decline", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onAccept,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(NeonMint)
                            .testTag("accept_incoming_call_button")
                    ) {
                        Icon(
                            imageVector = if (callRecord.callType == "VOICE") Icons.Filled.Call else Icons.Filled.Videocam,
                            contentDescription = "Accept call",
                            tint = Color(0xFF001429),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Accept", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun ActiveCallScreen(
    session: ActiveCallSession,
    callRecordFlow: Flow<CallRecord?>,
    iceCandidatesFlow: Flow<List<IceCandidateRecord>>,
    currentUserId: String,
    onUpdateOfferSdp: (callId: String, offerSdp: String) -> Unit,
    onAcceptWithAnswer: (callId: String, answerSdp: String) -> Unit,
    onSendIceCandidate: (callId: String, participantUids: List<String>, sdpMid: String, sdpMLineIndex: Int, sdpCandidate: String) -> Unit,
    onHangUp: (durationSec: Long, terminalStatus: String) -> Unit
) {
    val context = LocalContext.current
    val callRecord by callRecordFlow.collectAsStateWithLifecycle(initialValue = null)
    val iceCandidates by iceCandidatesFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    val isVideoCall = session.callType != "VOICE"
    var elapsedSec by remember { mutableLongStateOf(0L) }
    var micMuted by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(isVideoCall) }
    var videoEnabled by remember { mutableStateOf(isVideoCall) }
    var effectMode by remember { mutableStateOf("CLEAN") }
    var screenSharing by remember { mutableStateOf(false) }
    var offerDispatched by remember(session.callId) { mutableStateOf(false) }
    var answerDispatched by remember(session.callId) { mutableStateOf(false) }
    var endedByRemote by remember(session.callId) { mutableStateOf(false) }

    var hasAudioPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var hasCameraPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.containsKey(Manifest.permission.RECORD_AUDIO)) {
            hasAudioPerm = result[Manifest.permission.RECORD_AUDIO] == true
        }
        if (result.containsKey(Manifest.permission.CAMERA)) {
            hasCameraPerm = result[Manifest.permission.CAMERA] == true
        }
    }

    BackHandler {
        val status = if (session.isCaller && callRecord?.status == "RINGING" && session.participantUids.any { it != currentUserId }) "MISSED" else "ENDED"
        onHangUp(elapsedSec, status)
    }

    LaunchedEffect(Unit) {
        val needed = buildList {
            if (!hasAudioPerm) add(Manifest.permission.RECORD_AUDIO)
            if (isVideoCall && !hasCameraPerm) add(Manifest.permission.CAMERA)
        }
        if (needed.isNotEmpty()) permLauncher.launch(needed.toTypedArray())

        while (true) {
            delay(1000L)
            elapsedSec++
        }
    }

    // Create real WebRTC manager when permissions allow
    val allParticipants = remember(session.participantUids, currentUserId) {
        (listOf(currentUserId) + session.participantUids).distinct()
    }
    val webrtcManager = remember(session.callId, hasAudioPerm, hasCameraPerm) {
        if (!hasAudioPerm) null
        else WebRtcCallManager(
            context = context,
            enableVideo = isVideoCall && hasCameraPerm,
            onLocalIceCandidate = { sdpMid, idx, candidate ->
                onSendIceCandidate(session.callId, allParticipants, sdpMid, idx, candidate)
            }
        )
    }

    DisposableEffect(webrtcManager) {
        onDispose {
            webrtcManager?.release()
        }
    }

    val connectionState by (webrtcManager?.connectionState ?: remember { mutableStateOf("INITIALIZING") })
        .let { stateOrFlow ->
            if (webrtcManager != null) webrtcManager.connectionState.collectAsStateWithLifecycle()
            else remember { mutableStateOf("AWAITING_AUDIO_PERM") }
        }
    val hasRemoteVideo by if (webrtcManager != null) {
        webrtcManager.hasRemoteVideo.collectAsStateWithLifecycle()
    } else {
        remember { mutableStateOf(false) }
    }

    // WebRTC SDP Offer / Answer exchange over Firestore
    LaunchedEffect(webrtcManager, session.isCaller) {
        val mgr = webrtcManager ?: return@LaunchedEffect
        if (session.isCaller && !offerDispatched) {
            offerDispatched = true
            mgr.createOffer { offerSdp ->
                onUpdateOfferSdp(session.callId, offerSdp)
            }
        }
    }

    LaunchedEffect(webrtcManager, callRecord?.offerSdp, session.initialOfferSdp, session.isCaller) {
        val mgr = webrtcManager ?: return@LaunchedEffect
        if (!session.isCaller && !answerDispatched) {
            val offer = callRecord?.offerSdp?.takeIf { it.isNotBlank() } ?: session.initialOfferSdp
            if (offer.isNotBlank()) {
                answerDispatched = true
                mgr.acceptRemoteOfferAndCreateAnswer(offer) { answerSdp ->
                    onAcceptWithAnswer(session.callId, answerSdp)
                }
            }
        }
    }

    LaunchedEffect(webrtcManager, callRecord?.answerSdp, session.isCaller) {
        val mgr = webrtcManager ?: return@LaunchedEffect
        val answer = callRecord?.answerSdp.orEmpty()
        if (session.isCaller && answer.isNotBlank()) {
            mgr.applyRemoteAnswer(answer)
        }
    }

    LaunchedEffect(webrtcManager, iceCandidates) {
        val mgr = webrtcManager ?: return@LaunchedEffect
        iceCandidates
            .filter { it.senderUid != currentUserId || allParticipants.size == 1 }
            .forEach { c ->
                mgr.addRemoteIceCandidate(c.id, c.sdpMid, c.sdpMLineIndex, c.sdpCandidate)
            }
    }

    // React if remote participant ends or rejects call, or ringing timeout expires
    LaunchedEffect(callRecord?.status) {
        val st = callRecord?.status ?: return@LaunchedEffect
        if (!endedByRemote && st in listOf("ENDED", "REJECTED", "MISSED")) {
            endedByRemote = true
            onHangUp(elapsedSec, st)
        }
    }
    LaunchedEffect(elapsedSec, callRecord?.status) {
        if (session.isCaller && callRecord?.status == "RINGING" && elapsedSec >= 45L && allParticipants.size > 1) {
            onHangUp(0L, "MISSED")
        }
    }

    // Real AudioManager speaker control
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    LaunchedEffect(speakerOn) {
        @Suppress("DEPRECATION")
        runCatching { audioManager.isSpeakerphoneOn = speakerOn }
    }
    DisposableEffect(Unit) {
        onDispose {
            @Suppress("DEPRECATION")
            runCatching { audioManager.isSpeakerphoneOn = false }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MidnightNavy, DeepSapphire, MidnightNavy)))
    ) {
        // Primary full-screen renderer: remote video when connected, or local WebRTC camera preview while ringing
        if (webrtcManager != null && videoEnabled && hasCameraPerm) {
            if (hasRemoteVideo) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceViewRenderer(ctx).apply {
                            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                        }
                    },
                    update = { renderer -> webrtcManager.attachRemoteRenderer(renderer) },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AndroidView(
                    factory = { ctx ->
                        SurfaceViewRenderer(ctx).apply {
                            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                        }
                    },
                    update = { renderer -> webrtcManager.attachLocalRenderer(renderer) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Video effect tint overlay
        if (effectMode != "CLEAN") {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        when (effectMode) {
                            "NEON" -> Brush.verticalGradient(listOf(ElectricBlue.copy(alpha = 0.25f), CyanGlow.copy(alpha = 0.15f)))
                            else -> Brush.radialGradient(listOf(Color.Transparent, Color(0xAA040B1A)))
                        }
                    )
            )
        }

        // Picture-in-Picture Local Preview when remote video is active
        if (webrtcManager != null && hasRemoteVideo && videoEnabled && hasCameraPerm) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, CyanGlow.copy(alpha = 0.7f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 56.dp, end = 16.dp)
                    .size(width = 108.dp, height = 152.dp)
            ) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceViewRenderer(ctx).apply {
                            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                        }
                    },
                    update = { renderer -> webrtcManager.attachLocalRenderer(renderer) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Call HUD
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Lock, null, tint = NeonMint, modifier = Modifier.size(14.dp))
                        Text("WebRTC E2EE • ${callRecord?.status ?: connectionState}", style = MonoLabelStyle, color = NeonMint)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(session.calleeName, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Spacer(Modifier.height(6.dp))
                val mins = elapsedSec / 60
                val secs = elapsedSec % 60
                Text(
                    text = if (callRecord?.status == "RINGING" && allParticipants.size > 1) {
                        "Ringing... %02d:%02d".format(mins, secs)
                    } else {
                        "%02d:%02d".format(mins, secs)
                    },
                    style = MonoLabelStyle,
                    color = CyanGlow
                )
                if (screenSharing) {
                    Spacer(Modifier.height(6.dp))
                    Text("Screen Share Overlay Active", style = MaterialTheme.typography.labelSmall, color = CyanGlow)
                }
                Text(
                    text = "ICE: $connectionState (STUN; add TURN for strict carrier NATs)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.68f)
                )
            }

            if (!videoEnabled || !hasCameraPerm) {
                UserAvatarBadge(displayName = session.calleeName, online = true, size = 120.dp)
            }

            GlassCard(cornerRadius = 28.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IconButton(onClick = {
                            micMuted = !micMuted
                            webrtcManager?.setMicMuted(micMuted)
                        }) {
                            Icon(
                                imageVector = if (micMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                contentDescription = "Toggle microphone",
                                tint = if (micMuted) CoralRed else Color.White
                            )
                        }
                        IconButton(onClick = { speakerOn = !speakerOn }) {
                            Icon(
                                imageVector = Icons.Filled.VolumeUp,
                                contentDescription = "Toggle speaker",
                                tint = if (speakerOn) CyanGlow else Color.White
                            )
                        }
                        IconButton(onClick = {
                            videoEnabled = !videoEnabled
                            webrtcManager?.setVideoEnabled(videoEnabled)
                        }) {
                            Icon(
                                imageVector = if (videoEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                contentDescription = "Toggle video",
                                tint = if (videoEnabled) CyanGlow else Color.White
                            )
                        }
                        IconButton(onClick = { webrtcManager?.switchCamera() }) {
                            Icon(Icons.Filled.Cameraswitch, contentDescription = "Switch camera", tint = Color.White)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            effectMode = when (effectMode) {
                                "CLEAN" -> "VIGNETTE"
                                "VIGNETTE" -> "NEON"
                                else -> "CLEAN"
                            }
                            Toast.makeText(context, "Video effect: $effectMode", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Filled.BlurOn, contentDescription = "Video effect", tint = CyanGlow)
                        }
                        IconButton(onClick = { screenSharing = !screenSharing }) {
                            Icon(
                                Icons.Filled.PresentToAll,
                                contentDescription = "Screen sharing toggle",
                                tint = if (screenSharing) NeonMint else Color.White
                            )
                        }
                        IconButton(
                            onClick = {
                                val terminal = if (session.isCaller && callRecord?.status == "RINGING" && allParticipants.size > 1) {
                                    "MISSED"
                                } else {
                                    "ENDED"
                                }
                                onHangUp(elapsedSec, terminal)
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(CoralRed)
                                .testTag("hang_up_call_button")
                        ) {
                            Icon(Icons.Filled.CallEnd, contentDescription = "End call", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}
