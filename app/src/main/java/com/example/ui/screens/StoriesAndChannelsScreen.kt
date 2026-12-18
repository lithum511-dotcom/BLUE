package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.MediaUtils
import com.example.data.model.Channel
import com.example.data.model.ChannelPost
import com.example.data.model.StoryUpdate
import com.example.data.model.UiState
import com.example.ui.components.GlassCard
import com.example.ui.components.UserAvatarBadge
import com.example.ui.theme.AzurePulse
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonMint

private val StoryGradients = listOf(
    listOf(Color(0xFF061A40), Color(0xFF00A3FF)),
    listOf(Color(0xFF091540), Color(0xFF00E5FF)),
    listOf(Color(0xFF0A1128), Color(0xFF2979FF)),
    listOf(Color(0xFF042A2B), Color(0xFF00B4D8))
)

@Composable
fun StoriesAndChannelsScreen(
    currentUserId: String,
    currentUserName: String,
    storiesState: UiState<List<StoryUpdate>>,
    channelsState: UiState<List<Channel>>,
    selectedChannelId: String?,
    channelPostsState: UiState<List<ChannelPost>>,
    onCreateStory: (text: String, mediaData: String?, mediaType: String, gradientIndex: Long, visibility: String) -> Unit,
    onMarkStoryViewed: (StoryUpdate) -> Unit,
    onSelectChannel: (String?) -> Unit,
    onCreateChannel: (name: String, description: String, category: String) -> Unit,
    onToggleSubscribe: (Channel) -> Unit,
    onPublishChannelPost: (channelId: String, text: String) -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) }
    var activeStoryViewer by remember { mutableStateOf<StoryUpdate?>(null) }
    var showCreateStory by remember { mutableStateOf(false) }
    var showCreateChannel by remember { mutableStateOf(false) }

    val channels = (channelsState as? UiState.Success)?.data.orEmpty()
    val openedChannel = channels.firstOrNull { it.id == selectedChannelId }

    if (openedChannel != null) {
        BackHandler { onSelectChannel(null) }
        ChannelFeedView(
            channel = openedChannel,
            currentUserId = currentUserId,
            postsState = channelPostsState,
            onBack = { onSelectChannel(null) },
            onToggleSubscribe = { onToggleSubscribe(openedChannel) },
            onPublishPost = { text -> onPublishChannelPost(openedChannel.id, text) }
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Updates & Communities", style = MaterialTheme.typography.headlineMedium)
                Text("24-hour disappearing stories & broadcast channels", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("24h Stories") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Channels") })
            }

            if (selectedTab == 0) {
                when (storiesState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    is UiState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) { Text(storiesState.message, color = MaterialTheme.colorScheme.error) }
                    is UiState.Success -> {
                        val list = storiesState.data
                        if (list.isEmpty()) {
                            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Filled.AutoAwesome, null, tint = CyanGlow, modifier = Modifier.size(40.dp))
                                        Spacer(Modifier.height(10.dp))
                                        Text("No active 24h stories yet", style = MaterialTheme.typography.titleMedium)
                                        Text("Share a quick status or photo that expires automatically after 24 hours.", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(list, key = { it.id }) { story ->
                                    val viewed = currentUserId in story.viewedByUids
                                    val grad = StoryGradients[(story.gradientIndex.toInt()).coerceIn(0, StoryGradients.lastIndex)]
                                    GlassCard(
                                        onClick = {
                                            onMarkStoryViewed(story)
                                            activeStoryViewer = story
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(54.dp)
                                                    .clip(CircleShape)
                                                    .background(Brush.linearGradient(grad)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                UserAvatarBadge(displayName = story.authorName, size = 46.dp)
                                            }
                                            Spacer(Modifier.width(14.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(story.authorName, style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    text = "${story.visibility} • " + story.text.ifBlank {
                                                        if (story.mediaType == "VIDEO") "Video Story" else "Photo Story"
                                                    },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = if (viewed) "Viewed" else "NEW",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (viewed) MaterialTheme.colorScheme.onSurfaceVariant else CyanGlow
                                                )
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Icon(Icons.Filled.Visibility, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    Text("${story.viewedByUids.size}", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                when (channelsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    is UiState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) { Text(channelsState.message, color = MaterialTheme.colorScheme.error) }
                    is UiState.Success -> {
                        if (channels.isEmpty()) {
                            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Filled.Campaign, null, tint = CyanGlow, modifier = Modifier.size(40.dp))
                                        Spacer(Modifier.height(10.dp))
                                        Text("Create the first Blue Chat Channel", style = MaterialTheme.typography.titleMedium)
                                        Text("Launch a public community channel to broadcast news, tech updates, or announcements.", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(channels, key = { it.id }) { channel ->
                                    val joined = currentUserId in channel.subscriberUids
                                    GlassCard(
                                        onClick = { onSelectChannel(channel.id) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .background(Brush.linearGradient(listOf(AzurePulse, ElectricBlue))),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Filled.Campaign, null, tint = Color(0xFF001429))
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text(channel.name, style = MaterialTheme.typography.titleMedium)
                                                    if (channel.verified) {
                                                        Icon(Icons.Filled.Verified, "Verified channel", tint = CyanGlow, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                                Text("${channel.category} • ${channel.subscriberCount} subscribers", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                                                Text(channel.lastPostText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                            }
                                            OutlinedButton(onClick = { onToggleSubscribe(channel) }) {
                                                Text(if (joined) "Joined" else "Join")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { if (selectedTab == 0) showCreateStory = true else showCreateChannel = true },
            containerColor = ElectricBlue,
            contentColor = Color(0xFF001429),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("stories_channels_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = if (selectedTab == 0) "Create Story" else "Create Channel")
        }
    }

    // Story Viewer Overlay Dialog
    activeStoryViewer?.let { story ->
        val context = LocalContext.current
        val grad = StoryGradients[(story.gradientIndex.toInt()).coerceIn(0, StoryGradients.lastIndex)]
        val bmp = remember(story.mediaData, story.mediaType) {
            if (story.mediaType != "VIDEO") MediaUtils.decodeBase64ToBitmap(story.mediaData) else null
        }
        val videoFile = remember(story.mediaData, story.mediaType) {
            if (story.mediaType == "VIDEO") MediaUtils.writeBase64VideoToTempFile(context, story.mediaData) else null
        }
        AlertDialog(
            onDismissRequest = { activeStoryViewer = null },
            confirmButton = { TextButton(onClick = { activeStoryViewer = null }) { Text("Close") } },
            title = { Text("${story.authorName}'s Story (${story.visibility})") },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.verticalGradient(grad)),
                    contentAlignment = Alignment.Center
                ) {
                    if (videoFile != null) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoPath(videoFile.absolutePath)
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = true
                                        start()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Story photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (story.text.isNotBlank()) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(16.dp)
                        ) {
                            Text(
                                text = story.text,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        )
    }

    // Create Story Dialog
    if (showCreateStory) {
        val context = LocalContext.current
        var storyText by remember { mutableStateOf("") }
        var gradientIdx by remember { mutableLongStateOf(0L) }
        var privacy by remember { mutableStateOf("PUBLIC") }
        var pickedMediaBase64 by remember { mutableStateOf<String?>(null) }
        var pickedMediaType by remember { mutableStateOf("TEXT") }

        val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                pickedMediaBase64 = MediaUtils.compressImageUriToBase64(context, uri)
                if (pickedMediaBase64 != null) pickedMediaType = "IMAGE"
            }
        }
        val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                when (val res = MediaUtils.encodeVideoUriToBase64(context, uri)) {
                    is MediaUtils.VideoEncodeResult.Ready -> {
                        pickedMediaBase64 = res.base64
                        pickedMediaType = "VIDEO"
                    }
                    is MediaUtils.VideoEncodeResult.TooLargeForFirestore -> {
                        Toast.makeText(
                            context,
                            "Clip is ${res.sizeKb}KB. Configure Firebase Storage in Firebase Console for >240KB videos.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    MediaUtils.VideoEncodeResult.Failed -> {
                        Toast.makeText(context, "Could not read selected video", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showCreateStory = false },
            title = { Text("Publish 24h Story") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = storyText,
                        onValueChange = { storyText = it },
                        label = { Text("What's happening?") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Privacy", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PUBLIC" to "Everyone", "CONTACTS" to "Contacts", "PRIVATE" to "Only Me").forEach { (key, label) ->
                            FilterChip(
                                selected = privacy == key,
                                onClick = { privacy = key },
                                label = { Text(label) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StoryGradients.indices.forEach { idx ->
                            FilterChip(
                                selected = gradientIdx == idx.toLong(),
                                onClick = { gradientIdx = idx.toLong() },
                                label = { Text("Style ${idx + 1}") }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                            Icon(Icons.Filled.Image, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (pickedMediaType == "IMAGE" && pickedMediaBase64 != null) "Photo ✓" else "Photo")
                        }
                        OutlinedButton(onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }) {
                            Icon(Icons.Filled.Videocam, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (pickedMediaType == "VIDEO" && pickedMediaBase64 != null) "Video ✓" else "Video Clip")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (storyText.isNotBlank() || pickedMediaBase64 != null) {
                            val defaultText = if (pickedMediaType == "VIDEO") "Video status" else "Photo update"
                            onCreateStory(storyText.ifBlank { defaultText }, pickedMediaBase64, pickedMediaType, gradientIdx, privacy)
                            showCreateStory = false
                        }
                    }
                ) { Text("Post Story") }
            },
            dismissButton = { TextButton(onClick = { showCreateStory = false }) { Text("Cancel") } }
        )
    }

    // Create Channel Dialog
    if (showCreateChannel) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Technology") }
        AlertDialog(
            onDismissRequest = { showCreateChannel = false },
            title = { Text("Create Community Channel") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Channel Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.trim().length >= 2) {
                        onCreateChannel(name, desc, category)
                        showCreateChannel = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateChannel = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ChannelFeedView(
    channel: Channel,
    currentUserId: String,
    postsState: UiState<List<ChannelPost>>,
    onBack: () -> Unit,
    onToggleSubscribe: () -> Unit,
    onPublishPost: (String) -> Unit
) {
    var postDraft by remember { mutableStateOf("") }
    val isOwner = channel.ownerId == currentUserId
    val joined = currentUserId in channel.subscriberUids

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to channels")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(channel.name, style = MaterialTheme.typography.titleLarge)
                    Text("${channel.subscriberCount} subscribers", style = MaterialTheme.typography.labelSmall, color = CyanGlow)
                }
                OutlinedButton(onClick = onToggleSubscribe) {
                    Text(if (joined) "Joined" else "Join")
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (postsState) {
                is UiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                is UiState.Error -> Text(postsState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.align(Alignment.Center).padding(16.dp))
                is UiState.Success -> {
                    val posts = postsState.data
                    if (posts.isEmpty()) {
                        Text("No broadcasts yet.", modifier = Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(posts, key = { it.id }) { post ->
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(14.dp)) {
                                        Text(post.authorName, style = MaterialTheme.typography.labelLarge, color = CyanGlow)
                                        Spacer(Modifier.height(4.dp))
                                        Text(post.text, style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isOwner) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = postDraft,
                    onValueChange = { postDraft = it },
                    placeholder = { Text("Broadcast to channel subscribers...") },
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = {
                    if (postDraft.isNotBlank()) {
                        onPublishPost(postDraft)
                        postDraft = ""
                    }
                }) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Publish broadcast", tint = CyanGlow)
                }
            }
        }
    }
}
