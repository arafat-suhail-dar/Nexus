package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.configureAppCheck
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

        setContent {
            val loadedSettings by container.preferences.settingsFlow
                .collectAsStateWithLifecycle<UserSettings?>(initialValue = null)
            var currentUser by remember {
                mutableStateOf<FirebaseUser?>(if (isFirebaseReady) Firebase.auth.currentUser else null)
            }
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
            NexusTheme(themeMode = settings?.themeMode ?: ThemeMode.LIGHT) {
                when {
                    settings == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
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
                            NexusAppShell(container = container)
                        }
                    }
                }
            }
        }
    }
}
