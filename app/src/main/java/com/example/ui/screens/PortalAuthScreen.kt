package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.admin.AdminUiState
import com.example.admin.AdminViewModel
import com.example.auth.onGoogleSignInClicked
import com.example.data.preferences.AppLanguage
import com.example.ui.i18n.LanguageTogglePill
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.TealSecondary
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PortalAuthScreen(
    uiState: AdminUiState,
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    isFirebaseConfigured: Boolean = false,
    onLogin: (email: String, password: String, onError: (String) -> Unit) -> Unit,
    onSetupAdmin: (email: String, password: String, confirmPassword: String, onError: (String) -> Unit) -> Unit,
    onRestoreAdminFromCloud: (uid: String, googleEmail: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _, _, onErr ->
        onErr("Cloud restore unavailable.")
    }
) {
    val s = LocalAppStrings.current

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showAdminSetupDialog by remember { mutableStateOf(false) }
    var logoTapCount by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            LanguageTogglePill(
                currentLanguage = currentLanguage,
                onSelectLanguage = onSelectLanguage
            )
            Spacer(Modifier.height(18.dp))
            Image(
                painter = painterResource(id = R.drawable.img_store_logo),
                contentDescription = s.portalLoginTitle,
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .combinedClickable(
                        onClick = {
                            if (!uiState.hasAdminConfigured) {
                                logoTapCount++
                                if (logoTapCount >= 5) {
                                    logoTapCount = 0
                                    showAdminSetupDialog = true
                                }
                            }
                        },
                        onLongClick = {
                            if (!uiState.hasAdminConfigured) {
                                logoTapCount = 0
                                showAdminSetupDialog = true
                            }
                        }
                    )
                    .testTag("portal_brand_logo")
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = s.portalLoginTitle,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = s.portalLoginSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))

            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.outlinedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = TealSecondary)
                        Text(
                            text = s.shopOwner,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            errorMessage = null
                        },
                        label = { Text(s.portalEmailLabel) },
                        placeholder = { Text("shop@gmail.com") },
                        leadingIcon = { Icon(Icons.Filled.Email, contentDescription = s.portalEmailLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("portal_email_input")
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            errorMessage = null
                        },
                        label = { Text(s.portalPasswordLabel) },
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = s.portalPasswordLabel) },
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (passwordVisible) s.hide else s.portalPasswordLabel
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("portal_password_input")
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage!!,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            errorMessage = null
                            onLogin(email, password) { err ->
                                errorMessage = err
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("portal_login_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(s.portalSignInBtn, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (showAdminSetupDialog) {
        FirstTimeAdminSetupDialog(
            isFirebaseConfigured = isFirebaseConfigured,
            onDismiss = { showAdminSetupDialog = false },
            onSubmit = { adminEmail, pass, confirm, setErr ->
                onSetupAdmin(adminEmail, pass, confirm) { err ->
                    setErr(err)
                }
            },
            onRestoreFromCloud = onRestoreAdminFromCloud
        )
    }
}

@Composable
private fun FirstTimeAdminSetupDialog(
    isFirebaseConfigured: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (email: String, password: String, confirmPassword: String, onError: (String) -> Unit) -> Unit,
    onRestoreFromCloud: (uid: String, googleEmail: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val adminEmail = AdminViewModel.AUTHORIZED_OWNER_EMAIL
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isRestoringCloud by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(s.portalAdminSetupTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = s.portalAdminSetupDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = adminEmail,
                    onValueChange = {},
                    readOnly = true,
                    enabled = false,
                    label = { Text(s.portalEmailLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_setup_email_input")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMsg = null
                    },
                    label = { Text(s.portalPasswordLabel) },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = s.portalPasswordLabel
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_setup_password_input")
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        errorMsg = null
                    },
                    label = { Text(s.portalConfirmPasswordLabel) },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_setup_confirm_input")
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (isFirebaseConfigured) {
                    HorizontalDivider()
                    OutlinedButton(
                        onClick = {
                            errorMsg = null
                            isRestoringCloud = true
                            val current = runCatching { Firebase.auth.currentUser }.getOrNull()
                            if (current != null) {
                                onRestoreFromCloud(
                                    current.uid,
                                    current.email.orEmpty(),
                                    {
                                        isRestoringCloud = false
                                        onDismiss()
                                    },
                                    { err ->
                                        isRestoringCloud = false
                                        errorMsg = err
                                    }
                                )
                            } else {
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        val user = runCatching { Firebase.auth.currentUser }.getOrNull()
                                        if (user == null) {
                                            isRestoringCloud = false
                                            errorMsg = "Google authentication failed."
                                        } else {
                                            onRestoreFromCloud(
                                                user.uid,
                                                user.email.orEmpty(),
                                                {
                                                    isRestoringCloud = false
                                                    onDismiss()
                                                },
                                                { err ->
                                                    isRestoringCloud = false
                                                    errorMsg = err
                                                }
                                            )
                                        }
                                    },
                                    onAuthError = {
                                        isRestoringCloud = false
                                        errorMsg = it
                                    },
                                    scope = scope,
                                    onAuthCancelled = { isRestoringCloud = false }
                                )
                            }
                        },
                        enabled = !isRestoringCloud,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_cloud_restore_button")
                    ) {
                        if (isRestoringCloud) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Filled.CloudDownload, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(s.adminRestoreShopsBtn)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(adminEmail, password, confirmPassword) { err ->
                        errorMsg = err
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("create_admin_submit_button")
            ) {
                Text(s.portalCreateAdminBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
                Text(s.cancel)
            }
        }
    )
}
