package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.BlueChatStrings
import com.example.core.CryptoUtils
import com.example.core.MediaUtils
import com.example.core.SriLankaPhoneUtils
import com.example.data.model.BlockedUser
import com.example.data.model.Channel
import com.example.data.model.ModerationReport
import com.example.data.model.StoryUpdate
import com.example.data.model.SystemConfig
import com.example.data.model.UiState
import com.example.data.model.UserDirectoryEntry
import com.example.data.model.UserPrivateAccount
import com.example.data.model.UserSession
import com.example.ui.components.AccountSecurityPanel
import com.example.ui.components.GlassCard
import com.example.ui.components.QrIdentityCard
import com.example.ui.components.UserAvatarBadge
import com.example.ui.theme.CoralRed
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonMint
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsAndAdminScreen(
    currentUserId: String,
    myProfile: UserDirectoryEntry?,
    privateAccount: UserPrivateAccount?,
    sessions: List<UserSession>,
    blockedUsers: List<BlockedUser>,
    darkThemeOverride: Boolean?,
    appLanguage: String = "en",
    appLockEnabled: Boolean,
    isAdmin: Boolean,
    adminUsersState: UiState<List<UserDirectoryEntry>>,
    reportsState: UiState<List<ModerationReport>>,
    channelsState: UiState<List<Channel>>,
    storiesState: UiState<List<StoryUpdate>>,
    systemConfig: SystemConfig?,
    onSetThemeMode: (Boolean?) -> Unit,
    onSetAppLanguage: (String) -> Unit = {},
    onCredentialsChanged: () -> Unit = {},
    onSetAppLockPin: (String?) -> Unit,
    onUpdateProfile: (displayName: String, username: String, bio: String, avatarData: String?, online: Boolean, lastSeen: String, searchable: Boolean) -> Unit,
    onUpdatePrivacy: (phone: String?, twoFa: Boolean, pinHash: String?, disappearingHours: Long, readReceipts: Boolean, lastSeenEnabled: Boolean) -> Unit,
    onRevokeSession: (String) -> Unit,
    onUnblockUser: (String) -> Unit,
    onExportEncryptedBackup: suspend (String) -> Result<String>,
    onRestoreEncryptedBackup: (String, String) -> Unit,
    onResolveReport: (String, String) -> Unit,
    onSetUserSuspended: (String, Boolean) -> Unit,
    onSaveSystemConfig: (banner: String, aiEnabled: Boolean, maxDisappearingHours: Long, registrationOpen: Boolean) -> Unit,
    onSignOut: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    if (onBack != null) {
        BackHandler { onBack() }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf(0) }
    var showQrDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showBackupExportDialog by remember { mutableStateOf(false) }
    var showBackupRestoreDialog by remember { mutableStateOf(false) }
    var pendingRestoreBlob by remember { mutableStateOf<String?>(null) }
    var pendingExportBlob by remember { mutableStateOf<String?>(null) }

    val exportDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val blob = pendingExportBlob
        if (uri != null && blob != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(blob.toByteArray(Charsets.UTF_8)) }
                Toast.makeText(context, "Encrypted backup saved!", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Save failed: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
        pendingExportBlob = null
    }

    val importDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
                if (!text.isNullOrBlank()) {
                    pendingRestoreBlob = text
                    showBackupRestoreDialog = true
                }
            }.onFailure {
                Toast.makeText(context, "Could not read backup file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
                Column {
                    Text("Account & Control", style = MaterialTheme.typography.headlineMedium)
                    Text("Profile, Encryption, Backup & Admin", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            OutlinedButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
                Icon(Icons.Filled.Logout, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sign Out")
            }
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Profile") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Security") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Admin") })
        }

        when (selectedTab) {
            0 -> {
                var displayName by remember(myProfile) { mutableStateOf(myProfile?.displayName ?: "") }
                var username by remember(myProfile) { mutableStateOf(myProfile?.username ?: "") }
                var bio by remember(myProfile) { mutableStateOf(myProfile?.bio ?: "") }
                var phone by remember(privateAccount) { mutableStateOf(privateAccount?.phone ?: "") }
                var online by remember(myProfile) { mutableStateOf(myProfile?.online ?: true) }
                var searchable by remember(myProfile) { mutableStateOf(myProfile?.searchable ?: true) }
                var lastSeenVis by remember(myProfile) { mutableStateOf(myProfile?.lastSeenVisibility ?: "EVERYONE") }
                var avatarBase64 by remember { mutableStateOf<String?>(null) }

                val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                    if (uri != null) {
                        avatarBase64 = MediaUtils.compressImageUriToBase64(context, uri, maxDim = 256, maxBytes = 90_000)
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    UserAvatarBadge(
                                        displayName = displayName.ifBlank { "Blue" },
                                        avatarBase64 = myProfile?.avatarData,
                                        online = online,
                                        size = 60.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(displayName.ifBlank { "Blue User" }, style = MaterialTheme.typography.titleLarge)
                                        Text("@${username.ifBlank { "blueuser" }}", style = MaterialTheme.typography.bodyMedium, color = CyanGlow)
                                        Text(privateAccount?.email.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { showQrDialog = true }) {
                                        Icon(Icons.Filled.QrCode2, contentDescription = "Show QR code", tint = CyanGlow)
                                    }
                                }
                                OutlinedButton(onClick = {
                                    avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }) {
                                    Icon(Icons.Filled.Image, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (avatarBase64 != null) "New Avatar Ready ✓" else "Upload Profile Picture")
                                }
                                OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Bio") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Sri Lanka Phone (+94 7X XXX XXXX)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Online Presence", style = MaterialTheme.typography.bodyLarge)
                                    Switch(checked = online, onCheckedChange = { online = it })
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Discoverable in Directory", style = MaterialTheme.typography.bodyLarge)
                                    Switch(checked = searchable, onCheckedChange = { searchable = it })
                                }
                                Text("Last Seen Visibility", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("EVERYONE", "CONTACTS", "NOBODY").forEach { vis ->
                                        FilterChip(selected = lastSeenVis == vis, onClick = { lastSeenVis = vis }, label = { Text(vis) })
                                    }
                                }
                                Button(
                                    onClick = {
                                        val cleanPhone = SriLankaPhoneUtils.normalizePhone(phone) ?: phone.trim().ifBlank { null }
                                        onUpdateProfile(displayName, username, bio, avatarBase64, online, lastSeenVis, searchable)
                                        onUpdatePrivacy(
                                            cleanPhone,
                                            privateAccount?.twoFactorEnabled ?: false,
                                            privateAccount?.pinHash?.ifBlank { null },
                                            privateAccount?.disappearingDefaultHours ?: 0L,
                                            privateAccount?.readReceiptsEnabled ?: true,
                                            lastSeenVis != "NOBODY"
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("save_profile_button")
                                ) {
                                    Text("Save Profile")
                                }
                            }
                        }
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.DarkMode, null, tint = CyanGlow)
                                    Text("Appearance Theme", style = MaterialTheme.typography.titleMedium)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(selected = darkThemeOverride == null, onClick = { onSetThemeMode(null) }, label = { Text("System") })
                                    FilterChip(selected = darkThemeOverride == true, onClick = { onSetThemeMode(true) }, label = { Text("Dark Navy") })
                                    FilterChip(selected = darkThemeOverride == false, onClick = { onSetThemeMode(false) }, label = { Text("Ice Light") })
                                }
                            }
                        }
                    }

                    item {
                        val uiStrings = remember(appLanguage) { BlueChatStrings.get(appLanguage) }
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.Language, null, tint = CyanGlow)
                                    Text(uiStrings.languageLabel, style = MaterialTheme.typography.titleMedium)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = appLanguage != "si",
                                        onClick = { onSetAppLanguage("en") },
                                        label = { Text("English") }
                                    )
                                    FilterChip(
                                        selected = appLanguage == "si",
                                        onClick = { onSetAppLanguage("si") },
                                        label = { Text("සිංහල (Sinhala)") }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                var readReceipts by remember(privateAccount) { mutableStateOf(privateAccount?.readReceiptsEnabled ?: true) }
                var defaultTimer by remember(privateAccount) { mutableStateOf(privateAccount?.disappearingDefaultHours ?: 0L) }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        AccountSecurityPanel(
                            language = appLanguage,
                            onCredentialsChanged = onCredentialsChanged
                        )
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.Security, null, tint = NeonMint)
                                    Text("Privacy & Two-Factor App Lock", style = MaterialTheme.typography.titleMedium)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("2FA Security PIN Lock", style = MaterialTheme.typography.bodyLarge)
                                        Text(if (appLockEnabled) "Enabled (SHA-256 protected)" else "Off", style = MaterialTheme.typography.labelSmall, color = CyanGlow)
                                    }
                                    OutlinedButton(onClick = { showPinDialog = true }) {
                                        Text(if (appLockEnabled) "Manage PIN" else "Enable PIN")
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Send Read Receipts", style = MaterialTheme.typography.bodyLarge)
                                    Switch(checked = readReceipts, onCheckedChange = {
                                        readReceipts = it
                                        onUpdatePrivacy(privateAccount?.phone?.ifBlank { null }, appLockEnabled, null, defaultTimer, it, privateAccount?.lastSeenEnabled ?: true)
                                    })
                                }
                                Text("Default Disappearing Timer", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(0L to "Off", 24L to "24h", 168L to "7d").forEach { (hrs, label) ->
                                        FilterChip(
                                            selected = defaultTimer == hrs,
                                            onClick = {
                                                defaultTimer = hrs
                                                onUpdatePrivacy(privateAccount?.phone?.ifBlank { null }, appLockEnabled, null, hrs, readReceipts, privateAccount?.lastSeenEnabled ?: true)
                                            },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.Lock, null, tint = CyanGlow)
                                    Text("AES-256 Encrypted Chat Backups", style = MaterialTheme.typography.titleMedium)
                                }
                                Text("Export all your Firestore conversations to an AES-GCM encrypted file or restore from a backup.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(onClick = { showBackupExportDialog = true }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Filled.Backup, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Export")
                                    }
                                    OutlinedButton(onClick = { importDocLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Filled.Restore, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Restore")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.Devices, null, tint = ElectricBlue)
                                    Text("Active Sessions (${sessions.size})", style = MaterialTheme.typography.titleMedium)
                                }
                                sessions.forEach { sess ->
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(sess.deviceName, style = MaterialTheme.typography.bodyLarge)
                                            Text("${sess.platform} • v${sess.appVersion}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { onRevokeSession(sess.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Revoke session", tint = CoralRed)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.Block, null, tint = CoralRed)
                                    Text("Blocked Contacts (${blockedUsers.size})", style = MaterialTheme.typography.titleMedium)
                                }
                                if (blockedUsers.isEmpty()) {
                                    Text("No blocked users.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    blockedUsers.forEach { blk ->
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text(blk.blockedUid, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                            TextButton(onClick = { onUnblockUser(blk.blockedUid) }) { Text("Unblock") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                val users = (adminUsersState as? UiState.Success)?.data.orEmpty()
                val reports = (reportsState as? UiState.Success)?.data.orEmpty()
                val channelCount = (channelsState as? UiState.Success)?.data?.size ?: 0
                val storyCount = (storiesState as? UiState.Success)?.data?.size ?: 0

                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!isAdmin) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Filled.AdminPanelSettings, null, tint = CyanGlow)
                                        Text("Admin Dashboard Locked", style = MaterialTheme.typography.titleMedium)
                                    }
                                    Text(
                                        text = "Full moderation, analytics, and system configuration are restricted to verified Blue Chat administrators. Below are moderation reports you have submitted.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Filled.Shield, null, tint = NeonMint)
                                        Text("Platform Analytics", style = MaterialTheme.typography.titleMedium)
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StatPill("Users", users.size.toString())
                                        StatPill("Open Reports", reports.count { it.status == "OPEN" }.toString())
                                        StatPill("Channels", channelCount.toString())
                                        StatPill("Active Stories", storyCount.toString())
                                    }
                                }
                            }
                        }

                        item {
                            var banner by remember(systemConfig) { mutableStateOf(systemConfig?.maintenanceBanner ?: "") }
                            var aiEnabled by remember(systemConfig) { mutableStateOf(systemConfig?.aiAssistantEnabled ?: true) }
                            var regOpen by remember(systemConfig) { mutableStateOf(systemConfig?.registrationOpen ?: true) }
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("System Configuration", style = MaterialTheme.typography.titleMedium)
                                    OutlinedTextField(value = banner, onValueChange = { banner = it }, label = { Text("Global Announcement Banner") }, modifier = Modifier.fillMaxWidth())
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Blue AI Enabled")
                                        Switch(checked = aiEnabled, onCheckedChange = { aiEnabled = it })
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Open Registration")
                                        Switch(checked = regOpen, onCheckedChange = { regOpen = it })
                                    }
                                    Button(
                                        onClick = { onSaveSystemConfig(banner, aiEnabled, 168L, regOpen) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("Publish System Config") }
                                }
                            }
                        }

                        item {
                            Text("User Moderation (${users.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        items(users, key = { it.userId }) { u ->
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${u.displayName} (@${u.username})", style = MaterialTheme.typography.bodyLarge)
                                        Text(if (u.suspended) "SUSPENDED" else "Active", style = MaterialTheme.typography.labelSmall, color = if (u.suspended) CoralRed else NeonMint)
                                    }
                                    if (u.userId != currentUserId) {
                                        OutlinedButton(onClick = { onSetUserSuspended(u.userId, !u.suspended) }) {
                                            Text(if (u.suspended) "Restore" else "Suspend")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text("Moderation Reports (${reports.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    items(reports, key = { it.id }) { rep ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${rep.reason} • ${rep.status}", style = MaterialTheme.typography.labelLarge, color = CyanGlow)
                                if (rep.details.isNotBlank()) Text(rep.details, style = MaterialTheme.typography.bodyMedium)
                                if (isAdmin && rep.status == "OPEN") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { onResolveReport(rep.id, "RESOLVED") }) { Text("Resolve") }
                                        OutlinedButton(onClick = { onResolveReport(rep.id, "DISMISSED") }) { Text("Dismiss") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQrDialog) {
        val payload = "bluechat://user/$currentUserId"
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            title = { Text("My Blue Chat QR") },
            text = {
                QrIdentityCard(
                    payload = payload,
                    username = myProfile?.username ?: "blueuser",
                    displayName = myProfile?.displayName ?: "Blue User"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Connect with me on Blue Chat: $payload")
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share Blue Chat ID"))
                }) { Text("Share ID") }
            },
            dismissButton = { TextButton(onClick = { showQrDialog = false }) { Text("Close") } }
        )
    }

    if (showPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("2FA App Lock PIN") },
            text = {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 6) pinInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Enter 4-6 digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pinInput.length >= 4) {
                        val hashed = CryptoUtils.hashPin(pinInput)
                        onSetAppLockPin(hashed)
                        onUpdatePrivacy(privateAccount?.phone?.ifBlank { null }, true, hashed, privateAccount?.disappearingDefaultHours ?: 0L, privateAccount?.readReceiptsEnabled ?: true, privateAccount?.lastSeenEnabled ?: true)
                        showPinDialog = false
                    }
                }) { Text("Set PIN") }
            },
            dismissButton = {
                TextButton(onClick = {
                    onSetAppLockPin(null)
                    onUpdatePrivacy(privateAccount?.phone?.ifBlank { null }, false, null, privateAccount?.disappearingDefaultHours ?: 0L, privateAccount?.readReceiptsEnabled ?: true, privateAccount?.lastSeenEnabled ?: true)
                    showPinDialog = false
                }) { Text("Disable PIN", color = CoralRed) }
            }
        )
    }

    if (showBackupExportDialog) {
        var passphrase by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBackupExportDialog = false },
            title = { Text("Encrypt Chat Backup") },
            text = {
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Backup Passphrase (min 4 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (passphrase.length >= 4) {
                        scope.launch {
                            onExportEncryptedBackup(passphrase)
                                .onSuccess { cipher ->
                                    pendingExportBlob = cipher
                                    showBackupExportDialog = false
                                    exportDocLauncher.launch("bluechat_backup_${System.currentTimeMillis()}.bcbak")
                                }
                                .onFailure {
                                    Toast.makeText(context, it.localizedMessage ?: "Export failed", Toast.LENGTH_SHORT).show()
                                }
                        }
                    }
                }) { Text("Encrypt & Save") }
            },
            dismissButton = { TextButton(onClick = { showBackupExportDialog = false }) { Text("Cancel") } }
        )
    }

    if (showBackupRestoreDialog && pendingRestoreBlob != null) {
        var passphrase by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBackupRestoreDialog = false; pendingRestoreBlob = null },
            title = { Text("Decrypt & Restore Backup") },
            text = {
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Enter Backup Passphrase") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val blob = pendingRestoreBlob
                    if (blob != null && passphrase.isNotBlank()) {
                        onRestoreEncryptedBackup(blob, passphrase)
                    }
                    showBackupRestoreDialog = false
                    pendingRestoreBlob = null
                }) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { showBackupRestoreDialog = false; pendingRestoreBlob = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Column {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = CyanGlow)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
