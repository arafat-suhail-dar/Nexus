package com.example.ui.screens.security

import android.content.ClipData
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.AppContainer
import com.example.core.SecurityCrypto
import com.example.data.local.BackupManager
import com.example.data.local.PrivateNoteEntity
import com.example.data.local.UserSettings
import com.example.domain.QrAndDevUtils
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusEmptyState
import com.example.ui.components.NexusFilterPill
import com.example.ui.components.NexusSubTopBar
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SecurityTab(val label: String) {
    VAULT("Encrypted Notes"),
    LOCK("App Lock"),
    PRIVACY("Privacy & Backup")
}

@Composable
fun SecurityPrivacyScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val settings by container.preferences.settingsFlow.collectAsStateWithLifecycle(initialValue = UserSettings())
    val encryptedNotes by container.ecosystemDao.observePrivateNotes().collectAsStateWithLifecycle(initialValue = emptyList())
    var tab by remember { mutableStateOf(SecurityTab.VAULT) }
    var showNewPrivateNote by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = BackupManager.exportJson(container.database, container.preferences)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    }
                }.onSuccess { statusMsg = "Backup exported successfully." }
                    .onFailure { statusMsg = "Export failed: ${it.localizedMessage}" }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                    }.getOrNull()
                }
                if (raw.isNullOrBlank()) {
                    statusMsg = "Could not read selected backup file."
                } else {
                    BackupManager.importJson(raw, container.database, container.preferences)
                        .onSuccess { statusMsg = "Restored ${it.importedCount} records." }
                        .onFailure { statusMsg = "Restore failed: ${it.localizedMessage}" }
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            NexusSubTopBar(
                title = "Security & Privacy",
                subtitle = "AES-256-GCM vault, app lock & backups",
                onBack = onBack
            )
        },
        floatingActionButton = {
            if (tab == SecurityTab.VAULT) {
                FloatingActionButton(
                    onClick = { showNewPrivateNote = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) { Icon(Icons.Outlined.Add, contentDescription = "New encrypted note") }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(SecurityTab.entries) { t ->
                    NexusFilterPill(t.label, tab == t, { tab = t })
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                statusMsg?.let { msg ->
                    item {
                        NexusCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), elevation = 0.dp) {
                            Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                        }
                    }
                }

                when (tab) {
                    SecurityTab.VAULT -> {
                        item {
                            Text(
                                "Stored using Android Keystore AES-256-GCM encryption — plaintext is never written to SQLite.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (encryptedNotes.isEmpty()) {
                            item {
                                NexusEmptyState(
                                    icon = Icons.Outlined.Lock,
                                    title = "Private vault is empty",
                                    message = "Tap + to save sensitive notes encrypted with your device's hardware keystore."
                                )
                            }
                        } else {
                            items(encryptedNotes, key = { it.id }) { pn ->
                                val title = remember(pn.titleCipher) {
                                    runCatching { SecurityCrypto.decrypt(pn.titleCipher) }.getOrDefault("[Encrypted]")
                                }
                                val body = remember(pn.contentCipher) {
                                    runCatching { SecurityCrypto.decrypt(pn.contentCipher) }.getOrDefault("Unable to decrypt")
                                }
                                var revealed by remember { mutableStateOf(false) }
                                NexusCard(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                            TextButton(onClick = { revealed = !revealed }) { Text(if (revealed) "Hide" else "Reveal") }
                                            IconButton(onClick = { scope.launch { container.ecosystemDao.deletePrivateNote(pn.id) } }) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete private note")
                                            }
                                        }
                                        Text(
                                            if (revealed) body else "•••••••••••• (AES-256-GCM encrypted)",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    SecurityTab.LOCK -> {
                        item {
                            var pinInput by remember { mutableStateOf("") }
                            NexusCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text("PIN App Lock", style = MaterialTheme.typography.titleMedium)
                                            Text("Stores only a salted SHA-256 hash — never plaintext.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Switch(
                                            checked = settings.appLockEnabled,
                                            onCheckedChange = { enabled ->
                                                if (!enabled) {
                                                    scope.launch { container.preferences.setAppLock(false) }
                                                    statusMsg = "App lock disabled."
                                                }
                                            }
                                        )
                                    }
                                    OutlinedTextField(
                                        value = pinInput,
                                        onValueChange = { pinInput = it.filter(Char::isDigit).take(8) },
                                        label = { Text("Set 4–8 digit PIN") },
                                        visualTransformation = PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Button(
                                        onClick = {
                                            val salt = SecurityCrypto.generateSaltHex()
                                            val hash = SecurityCrypto.hashPinWithSalt(pinInput, salt)
                                            scope.launch { container.preferences.setAppLock(true, hash, salt) }
                                            pinInput = ""
                                            statusMsg = "App lock enabled with salted SHA-256 PIN."
                                        },
                                        enabled = pinInput.length >= 4
                                    ) { Text("Enable / Update PIN") }
                                }
                            }
                        }
                        item {
                            var checkPw by remember { mutableStateOf("") }
                            val strength = QrAndDevUtils.evaluatePasswordStrength(checkPw)
                            NexusCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Password Strength Checker", style = MaterialTheme.typography.titleMedium)
                                    OutlinedTextField(
                                        value = checkPw,
                                        onValueChange = { checkPw = it },
                                        label = { Text("Test a password locally") },
                                        visualTransformation = PasswordVisualTransformation(),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    LinearProgressIndicator(progress = { strength.score / 4f }, modifier = Modifier.fillMaxWidth().height(8.dp))
                                    Text("${strength.label} · ~${strength.entropyBits} bits", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
                                }
                            }
                        }
                    }

                    SecurityTab.PRIVACY -> {
                        item {
                            NexusCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Clipboard Privacy", style = MaterialTheme.typography.titleMedium)
                                    Text("Wipe any copied password or secret from the clipboard immediately or after 30 seconds.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = {
                                            scope.launch {
                                                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("", "")))
                                                statusMsg = "Clipboard cleared."
                                            }
                                        }, modifier = Modifier.weight(1f)) { Text("Clear Now") }
                                        OutlinedButton(onClick = {
                                            statusMsg = "Clipboard will auto-clear in 30 seconds."
                                            scope.launch {
                                                kotlinx.coroutines.delay(30_000L)
                                                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("", "")))
                                                statusMsg = "Clipboard auto-cleared."
                                            }
                                        }, modifier = Modifier.weight(1f)) { Text("Auto-Clear 30s") }
                                    }
                                }
                            }
                        }
                        item {
                            NexusCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Backup, Export & Restore", style = MaterialTheme.typography.titleMedium)
                                    Text("Exports notes, tasks, habits, goals, journals, flashcards, checklists, and settings as JSON (excludes plaintext PINs).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { exportBackupLauncher.launch("nexus_backup.json") },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Export JSON") }
                                        OutlinedButton(
                                            onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Import JSON") }
                                    }
                                }
                            }
                        }
                        item {
                            PermissionStatusCard(context)
                        }
                        item {
                            DatabaseIntegrityCard(context, container)
                        }
                        item {
                            NexusCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Clear Application Data", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                                    Text("Permanently erases all local Room databases and DataStore settings.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    OutlinedButton(onClick = { confirmClear = true }) {
                                        Text("Clear All Local Data", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }

    if (showNewPrivateNote) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewPrivateNote = false },
            title = { Text("New Encrypted Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(body, { body = it }, label = { Text("Secret note") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        runCatching {
                            val tEnc = SecurityCrypto.encrypt(title.trim())
                            val bEnc = SecurityCrypto.encrypt(body)
                            container.ecosystemDao.upsertPrivateNote(
                                PrivateNoteEntity(titleCipher = tEnc, contentCipher = bEnc)
                            )
                        }.onFailure { statusMsg = "Encryption failed: ${it.localizedMessage}" }
                    }
                    showNewPrivateNote = false
                }, enabled = title.isNotBlank() && body.isNotBlank()) { Text("Encrypt & Save") }
            },
            dismissButton = { TextButton({ showNewPrivateNote = false }) { Text("Cancel") } }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all local data?") },
            text = { Text("This deletes all notes, tasks, habits, encrypted notes, checklists, and settings on this device.") },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        container.clearAllLocalData()
                        statusMsg = "All local data cleared."
                    }
                    confirmClear = false
                }) { Text("Erase") }
            },
            dismissButton = { TextButton({ confirmClear = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PermissionStatusCard(context: Context) {
    val perms = listOfNotNull(
        "Location (Weather)" to android.Manifest.permission.ACCESS_COARSE_LOCATION,
        "Camera (QR Scan)" to android.Manifest.permission.CAMERA,
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "Notifications (Reminders)" to android.Manifest.permission.POST_NOTIFICATIONS else null
    )
    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Privacy & Permission Dashboard", style = MaterialTheme.typography.titleMedium)
            perms.forEach { (label, p) ->
                val granted = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, style = MaterialTheme.typography.bodySmall)
                    Text(
                        if (granted) "Granted" else "Not granted",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                        color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text("Zero broad storage or contacts permissions requested.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DatabaseIntegrityCard(context: Context, container: AppContainer) {
    val scope = rememberCoroutineScope()
    var integrityResult by remember { mutableStateOf("Tap Check Database to run SQLite PRAGMA integrity_check.") }
    val prefs = remember(context) { context.getSharedPreferences(com.example.NexusApplication.PREFS_HEALTH, Context.MODE_PRIVATE) }
    var lastCrashAt by remember { mutableStateOf(prefs.getLong(com.example.NexusApplication.KEY_LAST_CRASH_AT, 0L)) }
    var lastCrashSummary by remember { mutableStateOf(prefs.getString(com.example.NexusApplication.KEY_LAST_CRASH_SUMMARY, "").orEmpty()) }

    NexusCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Database Integrity & Recovery", style = MaterialTheme.typography.titleMedium)
            Text(integrityResult, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono), color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = {
                scope.launch {
                    integrityResult = withContext(Dispatchers.IO) {
                        runCatching {
                            val db = container.database.openHelper.readableDatabase
                            db.query("PRAGMA integrity_check").use { cursor ->
                                if (cursor.moveToFirst()) "SQLite Integrity: ${cursor.getString(0)}"
                                else "SQLite Integrity: no result"
                            }
                        }.getOrElse { "Check failed: ${it.localizedMessage}" }
                    }
                }
            }) { Text("Check Database") }

            if (lastCrashAt > 0L) {
                Text(
                    "Last recorded unexpected exit: ${com.example.core.TimeFormatters.formatRelativeTime(lastCrashAt)}\n$lastCrashSummary",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                TextButton(onClick = {
                    prefs.edit().clear().apply()
                    lastCrashAt = 0L
                    lastCrashSummary = ""
                }) { Text("Clear Notice") }
            } else {
                Text("No crashes recorded in local health log.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
