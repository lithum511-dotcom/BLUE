package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Conversation
import com.example.data.model.StoryUpdate
import com.example.data.model.SystemConfig
import com.example.data.model.UiState
import com.example.data.model.UserDirectoryEntry
import com.example.ui.components.GlassCard
import com.example.ui.components.UserAvatarBadge
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonMint

@Composable
fun ChatsListScreen(
    currentUserId: String,
    conversationsState: UiState<List<Conversation>>,
    directoryState: UiState<List<UserDirectoryEntry>>,
    storiesState: UiState<List<StoryUpdate>>,
    systemConfig: SystemConfig?,
    onOpenConversation: (Conversation) -> Unit,
    onCreateConversation: (title: String, type: String, members: List<String>, encrypted: Boolean, disappearingHours: Long) -> Unit,
    onOpenStoriesTab: () -> Unit,
    onOpenQrDialog: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ALL") }
    var showNewChatDialog by remember { mutableStateOf(false) }

    val directoryUsers = (directoryState as? UiState.Success)?.data.orEmpty()
        .filter { it.userId != currentUserId && !it.suspended }
    val stories = (storiesState as? UiState.Success)?.data.orEmpty()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "BLUE CHAT",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "End-to-End Encrypted Cloud Messaging",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenQrDialog,
                        modifier = Modifier.testTag("open_qr_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.QrCode2,
                            contentDescription = "Share QR contact card",
                            tint = CyanGlow
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("open_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Account, Privacy & Admin Settings",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            if (!systemConfig?.maintenanceBanner.isNullOrBlank()) {
                Surface(
                    color = AmberAlert.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, tint = AmberAlert)
                        Text(
                            text = systemConfig?.maintenanceBanner.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search chats, groups, or messages") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("chat_search_input")
            )

            // Active Stories Quick Strip
            if (stories.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(stories.take(10), key = { it.id }) { story ->
                        val viewed = currentUserId in story.viewedByUids
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenStoriesTab() }
                                .padding(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .border(
                                        width = 2.dp,
                                        brush = if (viewed) {
                                            Brush.linearGradient(listOf(Color.Gray, Color.Gray))
                                        } else {
                                            Brush.linearGradient(listOf(ElectricBlue, CyanGlow))
                                        },
                                        shape = CircleShape
                                    )
                                    .padding(3.dp)
                            ) {
                                UserAvatarBadge(
                                    displayName = story.authorName,
                                    size = 50.dp
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = story.authorName.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Filter chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filters = listOf("ALL" to "All", "DIRECT" to "Direct", "GROUP" to "Groups", "PRIVATE" to "Private Vault")
                items(filters) { (key, label) ->
                    FilterChip(
                        selected = selectedFilter == key,
                        onClick = { selectedFilter = key },
                        label = { Text(label) }
                    )
                }
            }

            when (conversationsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ElectricBlue)
                    }
                }

                is UiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        GlassCard {
                            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Unable to load chats", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(6.dp))
                                Text(conversationsState.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    val filtered = conversationsState.data.filter { conv ->
                        val typeMatch = selectedFilter == "ALL" || conv.type == selectedFilter
                        val qMatch = searchQuery.isBlank() ||
                            conv.title.contains(searchQuery, ignoreCase = true) ||
                            conv.lastMessageText.contains(searchQuery, ignoreCase = true)
                        typeMatch && qMatch
                    }

                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ChatBubble,
                                        contentDescription = null,
                                        tint = CyanGlow,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = "Start your first Blue Chat",
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Tap the + button to start an encrypted 1-to-1 chat, group room, or private self-notes vault.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { conv ->
                                ConversationRow(
                                    conversation = conv,
                                    directoryUsers = directoryUsers,
                                    currentUserId = currentUserId,
                                    onClick = { onOpenConversation(conv) }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showNewChatDialog = true },
            containerColor = ElectricBlue,
            contentColor = Color(0xFF001429),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("new_chat_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Start new conversation")
        }
    }

    if (showNewChatDialog) {
        NewConversationDialog(
            contacts = directoryUsers,
            onDismiss = { showNewChatDialog = false },
            onCreate = { title, type, members, encrypted, disappearingHours ->
                showNewChatDialog = false
                onCreateConversation(title, type, members, encrypted, disappearingHours)
            }
        )
    }
}

@Composable
private fun ConversationRow(
    conversation: Conversation,
    directoryUsers: List<UserDirectoryEntry>,
    currentUserId: String,
    onClick: () -> Unit
) {
    val otherMember = conversation.memberUids
        .firstOrNull { it != currentUserId }
        ?.let { uid -> directoryUsers.firstOrNull { it.userId == uid } }
    val isOnline = otherMember?.online == true

    GlassCard(
        onClick = onClick,
        cornerRadius = 20.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("conversation_card_${conversation.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (conversation.type == "GROUP") {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Group, contentDescription = null, tint = CyanGlow)
                }
            } else {
                UserAvatarBadge(
                    displayName = conversation.title,
                    online = isOnline,
                    size = 50.dp
                )
            }

            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = conversation.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (conversation.encrypted) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Encrypted",
                            tint = NeonMint,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (conversation.disappearingHours > 0L) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = "Disappearing messages active",
                            tint = CyanGlow,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                val typingOthers = conversation.typingUids.filter { it != currentUserId }
                Text(
                    text = if (typingOthers.isNotEmpty()) "typing..." else conversation.lastMessageText.ifBlank { "No messages yet" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (typingOthers.isNotEmpty()) CyanGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun NewConversationDialog(
    contacts: List<UserDirectoryEntry>,
    onDismiss: () -> Unit,
    onCreate: (title: String, type: String, members: List<String>, encrypted: Boolean, disappearingHours: Long) -> Unit
) {
    var chatTitle by remember { mutableStateOf("") }
    var chatType by remember { mutableStateOf("DIRECT") }
    var disappearing24h by remember { mutableStateOf(false) }
    var manualUidOrQr by remember { mutableStateOf("") }
    val selectedUids = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Blue Chat") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("DIRECT" to "Direct", "GROUP" to "Group", "PRIVATE" to "Private").forEach { (type, label) ->
                        FilterChip(
                            selected = chatType == type,
                            onClick = { chatType = type },
                            label = { Text(label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = chatTitle,
                    onValueChange = { chatTitle = it },
                    label = { Text(if (chatType == "PRIVATE") "Vault Name" else "Chat / Group Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_chat_title_input")
                )

                if (chatType != "PRIVATE") {
                    OutlinedTextField(
                        value = manualUidOrQr,
                        onValueChange = { manualUidOrQr = it },
                        label = { Text("Paste Contact ID or bluechat:// QR link (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (contacts.isNotEmpty()) {
                        Text("Directory Contacts:", style = MaterialTheme.typography.labelLarge)
                        LazyColumn(modifier = Modifier.height(140.dp)) {
                            items(contacts, key = { it.userId }) { user ->
                                val checked = user.userId in selectedUids
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (checked) selectedUids.remove(user.userId) else selectedUids.add(user.userId)
                                            if (chatType == "DIRECT" && chatTitle.isBlank()) {
                                                chatTitle = user.displayName
                                            }
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(checked = checked, onCheckedChange = null)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(user.displayName, style = MaterialTheme.typography.bodyLarge)
                                        Text("@${user.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { disappearing24h = !disappearing24h }
                ) {
                    Checkbox(checked = disappearing24h, onCheckedChange = { disappearing24h = it })
                    Text("24-hour disappearing messages", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsedManual = manualUidOrQr.trim().removePrefix("bluechat://user/").trim()
                    val members = buildList {
                        addAll(selectedUids)
                        if (parsedManual.isNotEmpty() && parsedManual.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                            add(parsedManual)
                        }
                    }
                    val finalTitle = chatTitle.trim().ifBlank {
                        when (chatType) {
                            "PRIVATE" -> "Private Encrypted Vault"
                            "GROUP" -> "Blue Group"
                            else -> "Direct Chat"
                        }
                    }
                    onCreate(finalTitle, chatType, members, true, if (disappearing24h) 24L else 0L)
                },
                modifier = Modifier.testTag("confirm_create_chat_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
