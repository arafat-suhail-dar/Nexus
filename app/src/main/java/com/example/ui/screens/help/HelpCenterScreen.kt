package com.example.ui.screens.help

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.NexusTool
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusSectionHeader
import com.example.ui.components.NexusStatusBadge
import com.example.ui.components.NexusSubTopBar
import com.example.ui.components.NexusToolBadge

@Composable
fun HelpCenterScreen(
    onOpenTool: (NexusTool) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        NexusSubTopBar(
            title = "Help & Discover",
            subtitle = "Guide, privacy & feature catalog",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 800.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                NexusSectionHeader(title = "Quick Tips")
            }

            item {
                HelpTipCard(
                    icon = Icons.Outlined.OfflinePin,
                    title = "Offline-First Architecture",
                    body = "All productivity tools, calculators, file viewers, education guides, and analytics work fully offline using Room and DataStore. Weather caches your last forecast automatically."
                )
            }
            item {
                HelpTipCard(
                    icon = Icons.Outlined.Lock,
                    title = "Privacy & Security",
                    body = "Private Notes use Android Keystore AES-256-GCM encryption. App Lock uses salted SHA-256 PIN hashing. File browsing uses Android's Scoped Storage picker — no broad storage permissions."
                )
            }
            item {
                HelpTipCard(
                    icon = Icons.Outlined.Widgets,
                    title = "Widgets, Shortcuts & Backup",
                    body = "Add the NEXUS Quick Notes widget from your home screen launcher. Long-press the NEXUS icon for quick shortcuts. Export/restore a full JSON backup inside Security & Vault."
                )
            }
            item {
                HelpTipCard(
                    icon = Icons.Outlined.Info,
                    title = "AI Studio (OpenRouter / Gemini API)",
                    body = "AI Studio connects directly to OpenRouter (via OPENROUTER_API_KEY or an sk-or- key in GEMINI_API_KEY) or the Gemini API, configured automatically at build time via GitHub Actions Secrets."
                )
            }

            item {
                Spacer(Modifier.height(4.dp))
                NexusSectionHeader(title = "Feature Discovery (${NexusTool.entries.size} Modules)")
            }

            items(NexusTool.entries.filter { it != NexusTool.HELP_CENTER }, key = { it.id }) { tool ->
                NexusCard(
                    onClick = { onOpenTool(tool) },
                    elevation = 0.5.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("help_discover_${tool.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NexusToolBadge(tool = tool, size = 40.dp, iconSize = 20.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = tool.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                NexusStatusBadge(
                                    text = if (tool.isOnlineTool) "Online" else "Offline",
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${tool.category} · ${tool.subtitle}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Open ${tool.title}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                HelpTipCard(
                    icon = Icons.Outlined.Info,
                    title = "Version & Updates",
                    body = "NEXUS v${com.example.BuildConfig.VERSION_NAME} (build ${com.example.BuildConfig.VERSION_CODE}). Updates are delivered through your app distribution channel (no unverified background APK downloads)."
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun HelpTipCard(
    icon: ImageVector,
    title: String,
    body: String
) {
    NexusCard(elevation = 0.5.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
