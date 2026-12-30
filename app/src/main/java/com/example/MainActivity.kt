package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.SecurityCrypto
import com.example.core.configureAppCheck
import com.example.data.local.AccentPalette
import com.example.data.local.ThemeMode
import com.example.data.local.UserSettings
import com.example.ui.navigation.NexusAppShell
import com.example.ui.screens.auth.AuthScreen
import com.example.ui.theme.NexusTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge display
        enableEdgeToEdge()

        val container = (application as NexusApplication).container
        val isFirebaseReady = FirebaseApp.getApps(this).isNotEmpty()
        val initialRoute = intent?.getStringExtra("nexus_route")

        setContent {
            val loadedSettings by container.preferences.settingsFlow
                .collectAsStateWithLifecycle<UserSettings?>(initialValue = null)
            var currentUser by remember {
                mutableStateOf<FirebaseUser?>(if (isFirebaseReady) Firebase.auth.currentUser else null)
            }
            var isPinUnlocked by rememberSaveable { mutableStateOf(false) }
            val scope = rememberCoroutineScope()

            DisposableEffect(isFirebaseReady) {
                if (!isFirebaseReady) {
                    return@DisposableEffect onDispose { }
                }
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose {
                    Firebase.auth.removeAuthStateListener(listener)
                }
            }

            // Personalize greeting with Google account name and clear guest mode when signed in
            LaunchedEffect(currentUser?.uid) {
                val user = currentUser ?: return@LaunchedEffect
                container.preferences.setGuestMode(false)
                val googleName = user.displayName?.trim()?.takeIf { it.isNotBlank() }
                    ?: user.email?.substringBefore("@")?.trim()?.takeIf { it.isNotBlank() }
                if (googleName != null) {
                    container.preferences.setUserName(googleName)
                }
            }

            val settings = loadedSettings
            NexusTheme(
                themeMode = settings?.themeMode ?: ThemeMode.LIGHT,
                accentPalette = settings?.accentPalette ?: AccentPalette.COBALT,
                fontScale = settings?.fontScale ?: 1.0f
            ) {
                when {
                    settings == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                        )
                    }
                    settings.appLockEnabled && settings.appLockPinHash.isNotBlank() && !isPinUnlocked -> {
                        AppLockGateScreen(
                            expectedHash = settings.appLockPinHash,
                            saltHex = settings.appLockPinSalt,
                            onUnlocked = { isPinUnlocked = true }
                        )
                    }
                    currentUser == null && !settings.isGuestMode -> {
                        AuthScreen(
                            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                            onContinueAsGuest = { guestName ->
                                scope.launch {
                                    container.preferences.enterGuestMode(guestName)
                                }
                            }
                        )
                    }
                    else -> {
                        val sessionKey = currentUser?.uid ?: "guest"
                        key(sessionKey) {
                            NexusAppShell(
                                container = container,
                                initialRoute = initialRoute
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppLockGateScreen(
    expectedHash: String,
    saltHex: String,
    onUnlocked: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var pinInput by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val biometricAvailable = remember(context) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val bm = context.getSystemService(android.hardware.biometrics.BiometricManager::class.java)
            bm?.canAuthenticate(
                android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
            ) == android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS
        } else {
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P
        }
    }

    val launchBiometric: () -> Unit = {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            runCatching {
                val builder = android.hardware.biometrics.BiometricPrompt.Builder(context)
                    .setTitle("Unlock NEXUS")
                    .setSubtitle("Authenticate to access your utilities")
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    builder.setAllowedAuthenticators(
                        android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG or
                            android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                } else {
                    builder.setNegativeButton("Use PIN", context.mainExecutor) { _, _ -> }
                }
                val prompt = builder.build()
                prompt.authenticate(
                    android.os.CancellationSignal(),
                    context.mainExecutor,
                    object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult?) {
                            onUnlocked()
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                            if (errorCode != android.hardware.biometrics.BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                                errorCode != android.hardware.biometrics.BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                            ) {
                                errorText = errString?.toString() ?: "Biometric auth unavailable. Enter PIN."
                            }
                        }
                    }
                )
            }.onFailure {
                errorText = "Biometric prompt unavailable. Please use your PIN."
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "App locked",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = "NEXUS Locked",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = if (biometricAvailable) "Enter your PIN or use device biometrics." else "Enter your PIN to continue.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = pinInput,
                onValueChange = {
                    if (it.length <= 8 && it.all(Char::isDigit)) {
                        pinInput = it
                        errorText = null
                    }
                },
                label = { Text("PIN") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                isError = errorText != null,
                supportingText = errorText?.let { msg -> { Text(msg) } },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("applock_pin_input")
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    val computed = SecurityCrypto.hashPinWithSalt(pinInput, saltHex)
                    if (computed == expectedHash) {
                        onUnlocked()
                    } else {
                        errorText = "Incorrect PIN. Please try again."
                        pinInput = ""
                    }
                },
                enabled = pinInput.length >= 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("applock_unlock_button")
            ) {
                Text("Unlock with PIN")
            }
            if (biometricAvailable) {
                androidx.compose.material3.OutlinedButton(
                    onClick = launchBiometric,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("applock_biometric_button")
                ) {
                    Text("Use Biometrics / Device Lock")
                }
            }
        }
    }
}
