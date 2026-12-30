package com.example.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.NetworkUtils
import com.example.core.NexusTool
import com.example.core.TimeFormatters
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusEmptyState
import com.example.ui.components.NexusSearchBar
import com.example.ui.components.NexusSectionHeader
import com.example.ui.components.NexusToolBadge
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NexusAmber
import com.example.ui.theme.NexusAmberLight
import com.example.ui.theme.NexusCobalt
import com.example.ui.theme.NexusEmerald
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenTool: (NexusTool) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAllTools: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isOnline = remember(context) { NetworkUtils.isNetworkAvailable(context) }
    var showQuickActions by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshCachedWeather()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .testTag("home_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = TimeFormatters.formatFullDateHeader().uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${TimeFormatters.greetingForCurrentHour()}, ${state.userName}",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                        ) {
                            IconButton(
                                onClick = { showQuickActions = true },
                                modifier = Modifier.testTag("home_quick_actions_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = "Quick actions",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 1.dp
                        ) {
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("home_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = "Open settings",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Offline indicator banner
            if (!isOnline) {
                item {
                    NexusCard(
                        containerColor = NexusAmberLight,
                        borderColor = NexusAmber.copy(alpha = 0.25f),
                        elevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudOff,
                                contentDescription = "Offline mode",
                                tint = NexusAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Offline mode — local tools, notes, files, calculators & stats remain available.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexusAmber
                            )
                        }
                    }
                }
            }

            // Global command search bar
            item {
                NexusSearchBar(
                    query = state.searchQuery,
                    onQueryChange = viewModel::updateSearchQuery,
                    placeholder = "Command search: tools, notes, tasks...",
                    testTag = "home_search_input"
                )
            }

            if (state.searchQuery.isNotBlank()) {
                item { NexusSectionHeader(title = "Search Results") }

                if (state.matchedTools.isEmpty() && state.matchedNotes.isEmpty() && state.matchedTasks.isEmpty()) {
                    item {
                        NexusEmptyState(
                            icon = Icons.Rounded.CheckCircleOutline,
                            title = "No matches found",
                            message = "Try searching for productivity, files, QR, PDF, weather, or a task title."
                        )
                    }
                }

                if (state.matchedTools.isNotEmpty()) {
                    items(state.matchedTools, key = { "tool_${it.id}" }) { tool ->
                        NexusCard(
                            onClick = {
                                viewModel.recordToolOpen(tool.id)
                                onOpenTool(tool)
                            },
                            elevation = 0.5.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_tool_${tool.id}")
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
                                    Text(
                                        text = tool.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = tool.subtitle,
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
                }

                if (state.matchedNotes.isNotEmpty()) {
                    item {
                        Text(
                            text = "Notes",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(state.matchedNotes, key = { "note_${it.id}" }) { note ->
                        NexusCard(
                            onClick = {
                                viewModel.recordToolOpen(NexusTool.NOTES.id)
                                onOpenTool(NexusTool.NOTES)
                            },
                            elevation = 0.5.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = note.title.ifBlank { "Untitled Note" },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (note.content.isNotBlank()) {
                                        Text(
                                            text = note.content,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.matchedTasks.isNotEmpty()) {
                    item {
                        Text(
                            text = "Tasks",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(state.matchedTasks, key = { "task_${it.id}" }) { task ->
                        NexusCard(
                            onClick = {
                                viewModel.recordToolOpen(NexusTool.TASKS.id)
                                onOpenTool(NexusTool.TASKS)
                            },
                            elevation = 0.5.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircleOutline,
                                    contentDescription = null,
                                    tint = if (task.isCompleted) NexusEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            } else {
                // User-ordered customizable dashboard sections
                state.dashboardOrder.forEach { sectionKey ->
                    when (sectionKey) {
                        "stats" -> item(key = "sec_stats") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                QuickStatCard(
                                    label = "Pending Tasks",
                                    value = state.pendingTaskCount.toString(),
                                    subtitle = if (state.pendingTaskCount == 0) "All clear" else "Tap to manage",
                                    accentColor = NexusEmerald,
                                    onClick = {
                                        viewModel.recordToolOpen(NexusTool.TASKS.id)
                                        onOpenTool(NexusTool.TASKS)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("home_stat_tasks")
                                )
                                QuickStatCard(
                                    label = "Saved Notes",
                                    value = state.noteCount.toString(),
                                    subtitle = "Offline ready",
                                    accentColor = NexusCobalt,
                                    onClick = {
                                        viewModel.recordToolOpen(NexusTool.NOTES.id)
                                        onOpenTool(NexusTool.NOTES)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("home_stat_notes")
                                )
                            }
                        }

                        "weather" -> item(key = "sec_weather") {
                            val weather = state.cachedWeather
                            val tempText = if (weather != null) {
                                val value = if (state.useCelsius) weather.tempCelsius else weather.tempCelsius * 9.0 / 5.0 + 32.0
                                val unit = if (state.useCelsius) "°C" else "°F"
                                "${value.roundToInt()}$unit"
                            } else {
                                "—"
                            }
                            NexusCard(
                                onClick = {
                                    viewModel.recordToolOpen(NexusTool.WEATHER.id)
                                    onOpenTool(NexusTool.WEATHER)
                                },
                                elevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_weather_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(NexusAmberLight),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.WbSunny,
                                            contentDescription = "Weather",
                                            tint = NexusAmber,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = weather?.cityName ?: state.defaultCity,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = weather?.condition ?: "Tap for 7-day forecast & AQI",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = tempText,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        "favorites" -> if (state.favoriteTools.isNotEmpty()) {
                            item(key = "sec_favorites") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    NexusSectionHeader(
                                        title = "Favourites",
                                        actionLabel = "All tools",
                                        onActionClick = onOpenAllTools
                                    )
                                    val rows = state.favoriteTools.chunked(2)
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        rows.forEach { rowTools ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                rowTools.forEach { tool ->
                                                    FavoriteToolTile(
                                                        tool = tool,
                                                        onClick = {
                                                            viewModel.recordToolOpen(tool.id)
                                                            onOpenTool(tool)
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                                if (rowTools.size == 1) {
                                                    Spacer(Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        "recent" -> if (state.recentTools.isNotEmpty()) {
                            item(key = "sec_recent") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    NexusSectionHeader(title = "Recently Used")
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        items(state.recentTools, key = { "recent_${it.id}" }) { tool ->
                                            NexusCard(
                                                onClick = {
                                                    viewModel.recordToolOpen(tool.id)
                                                    onOpenTool(tool)
                                                },
                                                elevation = 0.5.dp,
                                                modifier = Modifier.width(148.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    NexusToolBadge(tool = tool, size = 34.dp, iconSize = 18.dp)
                                                    Spacer(Modifier.width(10.dp))
                                                    Text(
                                                        text = tool.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        "ai" -> item(key = "sec_ai") {
                            NexusCard(
                                onClick = {
                                    viewModel.recordToolOpen(NexusTool.AI_ASSISTANT.id)
                                    onOpenTool(NexusTool.AI_ASSISTANT)
                                },
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                elevation = 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_ai_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NexusToolBadge(
                                        tool = NexusTool.AI_ASSISTANT,
                                        size = 44.dp,
                                        iconSize = 22.dp
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "NEXUS AI Studio",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Chat, summarize, grammar, code & translate",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = "Open AI Studio",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        "discover" -> item(key = "sec_discover") {
                            NexusCard(
                                onClick = {
                                    viewModel.recordToolOpen(NexusTool.HELP_CENTER.id)
                                    onOpenTool(NexusTool.HELP_CENTER)
                                },
                                elevation = 0.5.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_discover_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NexusToolBadge(
                                        tool = NexusTool.HELP_CENTER,
                                        size = 42.dp,
                                        iconSize = 20.dp
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Discover All ${NexusTool.entries.size} Modules",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Help centre, offline tips, widgets & privacy guide",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = "Open Help & Discover",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showQuickActions) {
        val quickTools = listOf(
            NexusTool.NOTES,
            NexusTool.TASKS,
            NexusTool.PRODUCTIVITY,
            NexusTool.ADV_CALCULATORS,
            NexusTool.FILE_MANAGER,
            NexusTool.INTERNET_TOOLS,
            NexusTool.SECURITY,
            NexusTool.ANALYTICS
        )
        ModalBottomSheet(
            onDismissRequest = { showQuickActions = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Quick Actions",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                quickTools.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { tool ->
                            NexusCard(
                                onClick = {
                                    showQuickActions = false
                                    viewModel.recordToolOpen(tool.id)
                                    onOpenTool(tool)
                                },
                                elevation = 0.5.dp,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NexusToolBadge(tool = tool, size = 34.dp, iconSize = 18.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = tool.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickStatCard(
    label: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    NexusCard(
        onClick = onClick,
        elevation = 1.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.displayMedium.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FavoriteToolTile(
    tool: NexusTool,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    NexusCard(
        onClick = onClick,
        elevation = 1.dp,
        modifier = modifier.testTag("fav_tool_${tool.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                NexusToolBadge(tool = tool, size = 42.dp, iconSize = 21.dp)
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = "Favourite",
                    tint = Color(0xFFD97706),
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = tool.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = tool.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
