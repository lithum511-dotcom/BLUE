package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.SriLankaPhoneUtils
import com.example.data.model.BlockedUser
import com.example.data.model.UiState
import com.example.data.model.UserContact
import com.example.data.model.UserDirectoryEntry
import com.example.data.model.UserPrivateAccount
import com.example.ui.components.GlassCard
import com.example.ui.components.UserAvatarBadge
import com.example.ui.theme.CoralRed
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonMint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ContactsScreen(
    currentUserId: String,
    privateAccount: UserPrivateAccount?,
    directoryState: UiState<List<UserDirectoryEntry>>,
    savedContacts: List<UserContact>,
    blockedUsers: List<BlockedUser>,
    onRegisterPhoneNumber: (normalizedPhone: String) -> Unit,
    onAddContact: (uid: String, displayName: String, phone: String?) -> Unit,
    onRemoveContact: (uid: String) -> Unit,
    onStartChat: (UserDirectoryEntry) -> Unit,
    onStartVoiceCall: (UserDirectoryEntry) -> Unit,
    onStartVideoCall: (UserDirectoryEntry) -> Unit,
    onBlockUser: (uid: String, reason: String) -> Unit,
    onUnblockUser: (uid: String) -> Unit,
    onReportUser: (uid: String, reason: String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var phoneInput by remember(privateAccount?.phone) { mutableStateOf(privateAccount?.phone.orEmpty()) }
    var reportTarget by remember { mutableStateOf<UserDirectoryEntry?>(null) }

    val blockedSet = remember(blockedUsers) { blockedUsers.map { it.blockedUid }.toSet() }
    val savedMap = remember(savedContacts) { savedContacts.associateBy { it.contactUid } }

    val queryPhoneHash = remember(searchQuery) {
        SriLankaPhoneUtils.normalizePhone(searchQuery)?.let { SriLankaPhoneUtils.hashPhone(it) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text("Contacts & Directory", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Find Blue Chat users by name, @username, or +94 number",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search name, @handle, or +94 7X XXX XXXX") },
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
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("contacts_search_input")
        )

        when (directoryState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ElectricBlue)
            }
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                Text(directoryState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val allUsers = directoryState.data.filter { it.userId != currentUserId && !it.suspended }
                val filteredUsers = allUsers.filter { user ->
                    val q = searchQuery.trim()
                    if (q.isEmpty()) true
                    else user.displayName.contains(q, ignoreCase = true) ||
                        user.username.contains(q, ignoreCase = true) ||
                        (queryPhoneHash != null && user.phoneHash == queryPhoneHash)
                }

                val mySavedEntries = filteredUsers.filter { it.userId in savedMap }
                val discoverEntries = filteredUsers.filter { it.userId !in savedMap }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Sri Lankan +94 Phone Linking Card
                    item {
                        val normalized = SriLankaPhoneUtils.normalizePhone(phoneInput)
                        val alreadyLinked = !privateAccount?.phone.isNullOrBlank()
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (alreadyLinked) Icons.Filled.CheckCircle else Icons.Filled.PhoneAndroid,
                                        contentDescription = null,
                                        tint = if (alreadyLinked) NeonMint else CyanGlow
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = if (alreadyLinked) "Linked Sri Lanka Number: ${privateAccount?.phone}" else "Link Your +94 Sri Lanka Number",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "Indexed via SHA-256 hash for private phone discovery. SMS OTP verification requires Phone Auth in Firebase Console.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = phoneInput,
                                        onValueChange = { phoneInput = it },
                                        placeholder = { Text("+94 77 123 4567 or 077...") },
                                        prefix = { Text("+94 ", color = CyanGlow) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("sl_phone_input")
                                    )
                                    Button(
                                        onClick = {
                                            if (normalized != null) onRegisterPhoneNumber(normalized)
                                        },
                                        enabled = normalized != null && normalized != privateAccount?.phone,
                                        modifier = Modifier.testTag("save_sl_phone_button")
                                    ) {
                                        Text(if (alreadyLinked) "Update" else "Link")
                                    }
                                }
                                if (phoneInput.isNotBlank() && normalized == null) {
                                    Text(
                                        text = "Enter a valid 9-digit Sri Lankan mobile number (e.g. 771234567 or +94771234567)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CoralRed
                                    )
                                }
                            }
                        }
                    }

                    if (mySavedEntries.isNotEmpty()) {
                        item {
                            Text(
                                text = "Saved Contacts (${mySavedEntries.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = CyanGlow,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(mySavedEntries, key = { "saved_${it.userId}" }) { user ->
                            ContactDirectoryRow(
                                user = user,
                                isSaved = true,
                                isBlocked = user.userId in blockedSet,
                                onToggleSave = { onRemoveContact(user.userId) },
                                onStartChat = { onStartChat(user) },
                                onVoiceCall = { onStartVoiceCall(user) },
                                onVideoCall = { onStartVideoCall(user) },
                                onToggleBlock = {
                                    if (user.userId in blockedSet) onUnblockUser(user.userId)
                                    else onBlockUser(user.userId, "Blocked from Contacts")
                                },
                                onReport = { reportTarget = user }
                            )
                        }
                    }

                    item {
                        Text(
                            text = if (queryPhoneHash != null) "Phone Number Matches (${discoverEntries.size})" else "Blue Chat Directory (${discoverEntries.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricBlue,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }

                    if (discoverEntries.isEmpty() && mySavedEntries.isEmpty()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("No matching users found", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Try searching by display name, @username, or +94 Sri Lanka phone number.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(discoverEntries, key = { "dir_${it.userId}" }) { user ->
                            ContactDirectoryRow(
                                user = user,
                                isSaved = false,
                                isBlocked = user.userId in blockedSet,
                                onToggleSave = { onAddContact(user.userId, user.displayName, null) },
                                onStartChat = { onStartChat(user) },
                                onVoiceCall = { onStartVoiceCall(user) },
                                onVideoCall = { onStartVideoCall(user) },
                                onToggleBlock = {
                                    if (user.userId in blockedSet) onUnblockUser(user.userId)
                                    else onBlockUser(user.userId, "Blocked from Contacts")
                                },
                                onReport = { reportTarget = user }
                            )
                        }
                    }
                }
            }
        }
    }

    reportTarget?.let { target ->
        var reason by remember { mutableStateOf("Spam or Harassment") }
        AlertDialog(
            onDismissRequest = { reportTarget = null },
            title = { Text("Report ${target.displayName}") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onReportUser(target.userId, reason)
                    reportTarget = null
                }) { Text("Submit Report", color = CoralRed) }
            },
            dismissButton = {
                TextButton(onClick = { reportTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ContactDirectoryRow(
    user: UserDirectoryEntry,
    isSaved: Boolean,
    isBlocked: Boolean,
    onToggleSave: () -> Unit,
    onStartChat: () -> Unit,
    onVoiceCall: () -> Unit,
    onVideoCall: () -> Unit,
    onToggleBlock: () -> Unit,
    onReport: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val statusLine = when {
        isBlocked -> "Blocked"
        user.online -> "Online"
        user.lastSeenVisibility != "NOBODY" && user.lastSeenMs != null -> {
            val formatted = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(user.lastSeenMs))
            "Last seen $formatted"
        }
        else -> "@${user.username}"
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatarBadge(
                displayName = user.displayName,
                avatarBase64 = user.avatarData,
                online = user.online && !isBlocked,
                size = 48.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = user.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (user.phoneHash.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = NeonMint.copy(alpha = 0.14f),
                            border = BorderStroke(0.5.dp, NeonMint.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "+94",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonMint,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = statusLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isBlocked) CoralRed else if (user.online) NeonMint else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onStartChat) {
                Icon(Icons.Filled.ChatBubble, contentDescription = "Message ${user.displayName}", tint = CyanGlow)
            }
            IconButton(onClick = onVoiceCall) {
                Icon(Icons.Filled.Call, contentDescription = "Voice call ${user.displayName}", tint = ElectricBlue)
            }
            IconButton(onClick = onVideoCall) {
                Icon(Icons.Filled.Videocam, contentDescription = "Video call ${user.displayName}", tint = NeonMint)
            }
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Contact options")
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(if (isSaved) "Remove from Contacts" else "Add to Contacts") },
                        leadingIcon = { Icon(if (isSaved) Icons.Filled.PersonRemove else Icons.Filled.PersonAdd, null) },
                        onClick = { showMenu = false; onToggleSave() }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isBlocked) "Unblock User" else "Block User") },
                        leadingIcon = { Icon(Icons.Filled.Block, null, tint = CoralRed) },
                        onClick = { showMenu = false; onToggleBlock() }
                    )
                    DropdownMenuItem(
                        text = { Text("Report User") },
                        leadingIcon = { Icon(Icons.Filled.Report, null, tint = CoralRed) },
                        onClick = { showMenu = false; onReport() }
                    )
                }
            }
        }
    }
}
