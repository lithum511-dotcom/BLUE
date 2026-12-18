package com.example.ui.components

import android.util.Patterns
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.core.BlueChatStrings
import com.example.core.CountryCodeDirectory
import com.example.core.buildPhoneOtpCredential
import com.example.core.changeAccountPassword
import com.example.core.findActivity
import com.example.core.linkEmailCredential
import com.example.core.linkGoogleCredential
import com.example.core.linkPhoneAuthCredential
import com.example.core.reloadCurrentUser
import com.example.core.sendEmailVerificationLink
import com.example.core.startPhoneNumberVerification
import com.example.core.unlinkAuthProvider
import com.example.ui.theme.CoralRed
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonMint
import com.google.firebase.Firebase
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountSecurityPanel(
    language: String,
    onCredentialsChanged: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val strings = remember(language) { BlueChatStrings.get(language) }

    var refreshTick by remember { mutableIntStateOf(0) }
    val user = remember(refreshTick) { Firebase.auth.currentUser }
    val providerIds = remember(user, refreshTick) {
        user?.providerData?.map { it.providerId }?.filter { it != "firebase" }?.distinct().orEmpty()
    }
    val hasGoogle = GoogleAuthProvider.PROVIDER_ID in providerIds
    val hasEmail = EmailAuthProvider.PROVIDER_ID in providerIds
    val hasPhone = PhoneAuthProvider.PROVIDER_ID in providerIds
    val canUnlink = providerIds.size > 1

    var showLinkEmailDialog by remember { mutableStateOf(false) }
    var showLinkPhoneDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var busyAction by remember { mutableStateOf(false) }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.VerifiedUser, null, tint = CyanGlow)
                Text(strings.accountSecurityTitle, style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = strings.linkedMethodsLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Google row
            ProviderStatusRow(
                icon = Icons.Filled.AccountCircle,
                title = "Google",
                subtitle = if (hasGoogle) (user?.email ?: "Linked") else "Not linked",
                linked = hasGoogle,
                canUnlink = canUnlink,
                unlinkLabel = strings.unlink,
                enabled = !busyAction,
                onLink = {
                    busyAction = true
                    scope.launch {
                        linkGoogleCredential(context, credentialManager)
                            .onSuccess {
                                refreshTick += 1
                                onCredentialsChanged()
                                Toast.makeText(context, "Google linked!", Toast.LENGTH_SHORT).show()
                            }
                            .onFailure { err ->
                                Toast.makeText(context, BlueChatStrings.mapAuthError(err, language), Toast.LENGTH_LONG).show()
                            }
                        busyAction = false
                    }
                },
                onUnlink = {
                    busyAction = true
                    scope.launch {
                        unlinkAuthProvider(GoogleAuthProvider.PROVIDER_ID)
                            .onSuccess {
                                refreshTick += 1
                                onCredentialsChanged()
                            }
                            .onFailure { err ->
                                Toast.makeText(context, BlueChatStrings.mapAuthError(err, language), Toast.LENGTH_LONG).show()
                            }
                        busyAction = false
                    }
                }
            )

            // Email & Password row
            ProviderStatusRow(
                icon = Icons.Filled.Email,
                title = strings.tabEmail,
                subtitle = if (hasEmail) (user?.email ?: "Linked") else "Not linked",
                linked = hasEmail,
                canUnlink = canUnlink,
                unlinkLabel = strings.unlink,
                enabled = !busyAction,
                onLink = { showLinkEmailDialog = true },
                onUnlink = {
                    busyAction = true
                    scope.launch {
                        unlinkAuthProvider(EmailAuthProvider.PROVIDER_ID)
                            .onSuccess {
                                refreshTick += 1
                                onCredentialsChanged()
                            }
                            .onFailure { err ->
                                Toast.makeText(context, BlueChatStrings.mapAuthError(err, language), Toast.LENGTH_LONG).show()
                            }
                        busyAction = false
                    }
                }
            )

            if (hasEmail && user != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (user.isEmailVerified) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                contentDescription = null,
                                tint = if (user.isEmailVerified) NeonMint else CoralRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (user.isEmailVerified) strings.verifiedBadge else strings.unverifiedBadge,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (user.isEmailVerified) NeonMint else CoralRed
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!user.isEmailVerified) {
                                OutlinedButton(
                                    enabled = !busyAction,
                                    onClick = {
                                        busyAction = true
                                        scope.launch {
                                            sendEmailVerificationLink()
                                                .onSuccess {
                                                    Toast.makeText(context, "Verification email sent!", Toast.LENGTH_SHORT).show()
                                                }
                                                .onFailure { err ->
                                                    Toast.makeText(context, BlueChatStrings.mapAuthError(err, language), Toast.LENGTH_LONG).show()
                                                }
                                            busyAction = false
                                        }
                                    }
                                ) {
                                    Text(strings.resendVerification)
                                }
                                OutlinedButton(
                                    enabled = !busyAction,
                                    onClick = {
                                        busyAction = true
                                        scope.launch {
                                            reloadCurrentUser()
                                                .onSuccess { refreshTick += 1 }
                                                .onFailure { err ->
                                                    Toast.makeText(context, BlueChatStrings.mapAuthError(err, language), Toast.LENGTH_LONG).show()
                                                }
                                            busyAction = false
                                        }
                                    }
                                ) {
                                    Text(strings.checkVerified)
                                }
                            }
                            OutlinedButton(
                                enabled = !busyAction,
                                onClick = { showChangePasswordDialog = true },
                                modifier = Modifier.testTag("change_password_button")
                            ) {
                                Icon(Icons.Filled.Key, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.changePassword)
                            }
                        }
                    }
                }
            }

            // Phone OTP row
            ProviderStatusRow(
                icon = Icons.Filled.PhoneAndroid,
                title = strings.tabPhone,
                subtitle = if (hasPhone) (user?.phoneNumber ?: "Linked") else "Not linked",
                linked = hasPhone,
                canUnlink = canUnlink,
                unlinkLabel = strings.unlink,
                enabled = !busyAction,
                onLink = { showLinkPhoneDialog = true },
                onUnlink = {
                    busyAction = true
                    scope.launch {
                        unlinkAuthProvider(PhoneAuthProvider.PROVIDER_ID)
                            .onSuccess {
                                refreshTick += 1
                                onCredentialsChanged()
                            }
                            .onFailure { err ->
                                Toast.makeText(context, BlueChatStrings.mapAuthError(err, language), Toast.LENGTH_LONG).show()
                            }
                        busyAction = false
                    }
                }
            )
        }
    }

    if (showLinkEmailDialog) {
        var linkEmail by remember { mutableStateOf(user?.email ?: "") }
        var linkPassword by remember { mutableStateOf("") }
        var linkConfirm by remember { mutableStateOf("") }
        var dialogLoading by remember { mutableStateOf(false) }
        var dialogError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { if (!dialogLoading) showLinkEmailDialog = false },
            title = { Text(strings.linkEmail) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = linkEmail,
                        onValueChange = { linkEmail = it },
                        label = { Text(strings.emailLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = linkPassword,
                        onValueChange = { linkPassword = it },
                        label = { Text(strings.passwordLabel) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = linkConfirm,
                        onValueChange = { linkConfirm = it },
                        label = { Text(strings.confirmPasswordLabel) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (dialogError != null) {
                        Text(dialogError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !dialogLoading,
                    onClick = {
                        val clean = linkEmail.trim()
                        if (!Patterns.EMAIL_ADDRESS.matcher(clean).matches()) {
                            dialogError = "Invalid email address."
                            return@TextButton
                        }
                        if (linkPassword.length < 8) {
                            dialogError = "Password must be at least 8 characters."
                            return@TextButton
                        }
                        if (linkPassword != linkConfirm) {
                            dialogError = "Passwords do not match."
                            return@TextButton
                        }
                        dialogLoading = true
                        dialogError = null
                        scope.launch {
                            linkEmailCredential(clean, linkPassword)
                                .onSuccess {
                                    refreshTick += 1
                                    onCredentialsChanged()
                                    showLinkEmailDialog = false
                                    Toast.makeText(context, "Email linked & verification sent!", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { err ->
                                    dialogError = BlueChatStrings.mapAuthError(err, language)
                                }
                            dialogLoading = false
                        }
                    }
                ) { Text(strings.linkEmail) }
            },
            dismissButton = {
                TextButton(enabled = !dialogLoading, onClick = { showLinkEmailDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    if (showChangePasswordDialog) {
        var currentPw by remember { mutableStateOf("") }
        var newPw by remember { mutableStateOf("") }
        var confirmPw by remember { mutableStateOf("") }
        var dialogLoading by remember { mutableStateOf(false) }
        var dialogError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { if (!dialogLoading) showChangePasswordDialog = false },
            title = { Text(strings.changePassword) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currentPw,
                        onValueChange = { currentPw = it },
                        label = { Text(strings.currentPassword) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPw,
                        onValueChange = { newPw = it },
                        label = { Text(strings.newPassword) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPw,
                        onValueChange = { confirmPw = it },
                        label = { Text(strings.confirmNewPassword) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (dialogError != null) {
                        Text(dialogError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !dialogLoading,
                    onClick = {
                        if (newPw.length < 8) {
                            dialogError = "New password must be at least 8 characters."
                            return@TextButton
                        }
                        if (newPw != confirmPw) {
                            dialogError = "New passwords do not match."
                            return@TextButton
                        }
                        dialogLoading = true
                        dialogError = null
                        scope.launch {
                            changeAccountPassword(currentPw, newPw)
                                .onSuccess {
                                    showChangePasswordDialog = false
                                    Toast.makeText(context, "Password updated!", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { err ->
                                    dialogError = BlueChatStrings.mapAuthError(err, language)
                                }
                            dialogLoading = false
                        }
                    }
                ) { Text(strings.savePassword) }
            },
            dismissButton = {
                TextButton(enabled = !dialogLoading, onClick = { showChangePasswordDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    if (showLinkPhoneDialog) {
        var selectedCountry by remember { mutableStateOf(CountryCodeDirectory.sriLanka) }
        var showCountryPicker by remember { mutableStateOf(false) }
        var phoneInput by remember { mutableStateOf("") }
        var verificationId by remember { mutableStateOf<String?>(null) }
        var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
        var otpInput by remember { mutableStateOf("") }
        var countdown by remember { mutableIntStateOf(0) }
        var dialogLoading by remember { mutableStateOf(false) }
        var dialogError by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(countdown) {
            if (countdown > 0) {
                delay(1000L)
                countdown -= 1
            }
        }

        AlertDialog(
            onDismissRequest = { if (!dialogLoading) showLinkPhoneDialog = false },
            title = { Text(strings.linkPhone) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (verificationId == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CountryCodeChip(
                                country = selectedCountry,
                                onClick = { showCountryPicker = true },
                                enabled = !dialogLoading
                            )
                            OutlinedTextField(
                                value = phoneInput,
                                onValueChange = { ch -> phoneInput = ch.filter { it.isDigit() || it == '+' || it == ' ' } },
                                label = { Text(strings.phoneNumberLabel) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = otpInput,
                            onValueChange = { if (it.length <= 6) otpInput = it.filter { d -> d.isDigit() } },
                            label = { Text(strings.otpLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        TextButton(
                            enabled = countdown == 0 && !dialogLoading,
                            onClick = {
                                val e164 = CountryCodeDirectory.normalizeInternational(selectedCountry, phoneInput) ?: return@TextButton
                                val activity = context.findActivity() ?: return@TextButton
                                dialogLoading = true
                                startPhoneNumberVerification(
                                    activity = activity,
                                    phoneE164 = e164,
                                    resendToken = resendToken,
                                    onCodeSent = { vId, token ->
                                        dialogLoading = false
                                        verificationId = vId
                                        resendToken = token
                                        countdown = 60
                                    },
                                    onAutoVerified = { cred ->
                                        scope.launch {
                                            linkPhoneAuthCredential(cred)
                                                .onSuccess {
                                                    refreshTick += 1
                                                    onCredentialsChanged()
                                                    showLinkPhoneDialog = false
                                                }
                                                .onFailure { err -> dialogError = BlueChatStrings.mapAuthError(err, language) }
                                            dialogLoading = false
                                        }
                                    },
                                    onFailed = { ex ->
                                        dialogLoading = false
                                        dialogError = BlueChatStrings.mapAuthError(ex, language)
                                    }
                                )
                            }
                        ) {
                            Text(if (countdown > 0) strings.resendInSeconds(countdown) else strings.resendOtp)
                        }
                    }
                    if (dialogError != null) {
                        Text(dialogError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !dialogLoading,
                    onClick = {
                        dialogError = null
                        if (verificationId == null) {
                            val e164 = CountryCodeDirectory.normalizeInternational(selectedCountry, phoneInput)
                            val activity = context.findActivity()
                            if (e164 == null) {
                                dialogError = "Enter a valid mobile number."
                                return@TextButton
                            }
                            if (activity == null) {
                                dialogError = "Activity context unavailable."
                                return@TextButton
                            }
                            dialogLoading = true
                            startPhoneNumberVerification(
                                activity = activity,
                                phoneE164 = e164,
                                resendToken = null,
                                onCodeSent = { vId, token ->
                                    dialogLoading = false
                                    verificationId = vId
                                    resendToken = token
                                    countdown = 60
                                },
                                onAutoVerified = { cred ->
                                    scope.launch {
                                        linkPhoneAuthCredential(cred)
                                            .onSuccess {
                                                refreshTick += 1
                                                onCredentialsChanged()
                                                showLinkPhoneDialog = false
                                                Toast.makeText(context, "Phone linked!", Toast.LENGTH_SHORT).show()
                                            }
                                            .onFailure { err -> dialogError = BlueChatStrings.mapAuthError(err, language) }
                                        dialogLoading = false
                                    }
                                },
                                onFailed = { ex ->
                                    dialogLoading = false
                                    dialogError = BlueChatStrings.mapAuthError(ex, language)
                                }
                            )
                        } else {
                            if (otpInput.length != 6) {
                                dialogError = "Enter the 6-digit SMS code."
                                return@TextButton
                            }
                            dialogLoading = true
                            scope.launch {
                                val cred = buildPhoneOtpCredential(verificationId!!, otpInput)
                                linkPhoneAuthCredential(cred)
                                    .onSuccess {
                                        refreshTick += 1
                                        onCredentialsChanged()
                                        showLinkPhoneDialog = false
                                        Toast.makeText(context, "Phone linked!", Toast.LENGTH_SHORT).show()
                                    }
                                    .onFailure { err -> dialogError = BlueChatStrings.mapAuthError(err, language) }
                                dialogLoading = false
                            }
                        }
                    }
                ) {
                    Text(if (verificationId == null) strings.sendOtpButton else strings.verifyOtpButton)
                }
            },
            dismissButton = {
                TextButton(enabled = !dialogLoading, onClick = { showLinkPhoneDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )

        if (showCountryPicker) {
            CountryPickerDialog(
                selectedCountry = selectedCountry,
                title = strings.selectCountry,
                searchPlaceholder = strings.searchCountry,
                closeLabel = strings.close,
                onSelect = {
                    selectedCountry = it
                    showCountryPicker = false
                },
                onDismiss = { showCountryPicker = false }
            )
        }
    }
}

@Composable
private fun ProviderStatusRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    linked: Boolean,
    canUnlink: Boolean,
    unlinkLabel: String,
    enabled: Boolean,
    onLink: () -> Unit,
    onUnlink: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = if (linked) NeonMint else ElectricBlue)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (linked) CyanGlow else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (linked) {
            if (canUnlink) {
                TextButton(enabled = enabled, onClick = onUnlink) {
                    Icon(Icons.Filled.LinkOff, null, modifier = Modifier.size(16.dp), tint = CoralRed)
                    Spacer(Modifier.width(4.dp))
                    Text(unlinkLabel, color = CoralRed)
                }
            } else {
                Icon(Icons.Filled.CheckCircle, contentDescription = "Primary sign-in", tint = NeonMint)
            }
        } else {
            OutlinedButton(enabled = enabled, onClick = onLink) {
                Icon(Icons.Filled.Link, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Link")
            }
        }
    }
}
