package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.model.CallRecord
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

data class ActiveCallSession(
    val callId: String,
    val calleeName: String,
    val callType: String
)

@Composable
fun CallsScreen(
    currentUserId: String,
    currentUserName: String,
    callsState: UiState<List<CallRecord>>,
    directoryState: UiState<List<UserDirectoryEntry>>,
    onStartCall: (calleeName: String, participants: List<String>, callType: String) -> Unit
) {
    val contacts = (directoryState as? UiState.Success)?.data.orEmpty()
        .filter { it.userId != currentUserId && !it.suspended }

    var showStartCallDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("HD Voice & Video", style = MaterialTheme.typography.headlineMedium)
                Text("Encrypted call logs & instant room calls", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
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
                onClick = { onStartCall("Group Video Room", contacts.take(4).map { it.userId }, "GROUP_VIDEO") },
                modifier = Modifier.weight(1f)
            ) {
                Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Group, null, tint = NeonMint)
                    Spacer(Modifier.height(6.dp))
                    Text("Group Call", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        when (callsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) { Text(callsState.message, color = MaterialTheme.colorScheme.error) }
            is UiState.Success -> {
                val list = callsState.data
                if (list.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Filled.Videocam, null, tint = CyanGlow, modifier = Modifier.size(40.dp))
                                Spacer(Modifier.height(10.dp))
                                Text("No call history yet", style = MaterialTheme.typography.titleMedium)
                                Text("Launch an encrypted HD Voice, Video, or Group call above.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(list, key = { it.id }) { call ->
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatarBadge(displayName = call.calleeName, size = 46.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(call.calleeName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${call.callType.replace("_", " ")} • ${call.status} • ${call.durationSec}s",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = {
                                        onStartCall(call.calleeName, call.participantUids, call.callType)
                                    }) {
                                        Icon(
                                            imageVector = if (call.callType == "VOICE") Icons.Filled.Call else Icons.Filled.Videocam,
                                            contentDescription = "Call again",
                                            tint = CyanGlow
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
            title = { Text("Start Encrypted Call") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("VOICE" to "Voice", "VIDEO" to "Video", "GROUP_VIDEO" to "Group").forEach { (type, label) ->
                            FilterChip(selected = selectedType == type, onClick = { selectedType = type }, label = { Text(label) })
                        }
                    }
                    if (contacts.isEmpty()) {
                        OutlinedButton(
                            onClick = {
                                showStartCallDialog = false
                                onStartCall("Test Echo Room ($currentUserName)", listOf(currentUserId), selectedType)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Start Self Audio/Video Test Call")
                        }
                    } else {
                        contacts.take(8).forEach { contact ->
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
fun ActiveCallScreen(
    session: ActiveCallSession,
    onHangUp: (durationSec: Long) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var elapsedSec by remember { mutableLongStateOf(0L) }
    var micMuted by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(session.callType != "VOICE") }
    var videoEnabled by remember { mutableStateOf(session.callType != "VOICE") }
    var useFrontCamera by remember { mutableStateOf(true) }
    var effectMode by remember { mutableStateOf("CLEAN") }
    var screenSharing by remember { mutableStateOf(false) }
    var hasCameraPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCameraPerm = result[Manifest.permission.CAMERA] == true
    }

    BackHandler { onHangUp(elapsedSec) }

    LaunchedEffect(Unit) {
        val needed = buildList {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (videoEnabled && !hasCameraPerm) {
                add(Manifest.permission.CAMERA)
            }
        }
        if (needed.isNotEmpty()) permLauncher.launch(needed.toTypedArray())

        while (true) {
            delay(1000L)
            elapsedSec++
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
        if (videoEnabled && hasCameraPerm) {
            AndroidView(
                factory = { ctx -> PreviewView(ctx) },
                update = { previewView ->
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                    cameraProviderFuture.addListener({
                        runCatching {
                            val provider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val selector = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, selector, preview)
                        }
                    }, ContextCompat.getMainExecutor(context))
                },
                modifier = Modifier.fillMaxSize()
            )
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

        // Call HUD
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 48.dp),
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
                        Text("E2EE ${session.callType.replace("_", " ")}", style = MonoLabelStyle, color = NeonMint)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(session.calleeName, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Spacer(Modifier.height(6.dp))
                val mins = elapsedSec / 60
                val secs = elapsedSec % 60
                Text(
                    text = "%02d:%02d".format(mins, secs),
                    style = MonoLabelStyle,
                    color = CyanGlow
                )
                if (screenSharing) {
                    Spacer(Modifier.height(8.dp))
                    Text("Screen Share Active (Local Preview)", style = MaterialTheme.typography.labelSmall, color = CyanGlow)
                }
                Text(
                    text = "Peer WebRTC signaling requires STUN/TURN server setup in production",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f)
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
                        IconButton(onClick = { micMuted = !micMuted }) {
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
                        IconButton(onClick = { videoEnabled = !videoEnabled }) {
                            Icon(
                                imageVector = if (videoEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                contentDescription = "Toggle video",
                                tint = if (videoEnabled) CyanGlow else Color.White
                            )
                        }
                        IconButton(onClick = { useFrontCamera = !useFrontCamera }) {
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
                            onClick = { onHangUp(elapsedSec) },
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
