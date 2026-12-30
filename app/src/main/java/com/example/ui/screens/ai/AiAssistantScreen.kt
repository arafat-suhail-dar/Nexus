package com.example.ui.screens.ai

import android.content.ClipData
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.MarkdownPreview
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusEmptyState
import com.example.ui.components.NexusFilterPill
import com.example.ui.components.NexusSubTopBar
import kotlinx.coroutines.launch
import java.util.Locale

private val STARTER_PROMPTS = listOf(
    "Search latest Android developer news today",
    "What is the weather and rain forecast today?",
    "Plan my day in 4 steps",
    "Explain compound interest simply"
)

private val TRANSLATE_LANGUAGES = listOf(
    "Spanish", "French", "German", "Hindi", "Japanese", "Chinese", "Arabic", "Portuguese"
)

@Composable
fun AiAssistantScreen(
    viewModel: AiAssistantViewModel,
    onBack: () -> Unit
) {
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val requestState by viewModel.requestState.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val selectedMode by viewModel.selectedMode.collectAsStateWithLifecycle()
    val translateLang by viewModel.translateLanguage.collectAsStateWithLifecycle()
    val defaultModel by viewModel.defaultModelId.collectAsStateWithLifecycle()
    val webSearchEnabled by viewModel.webSearchEnabled.collectAsStateWithLifecycle()
    val pendingAttachments by viewModel.pendingAttachments.collectAsStateWithLifecycle()
    val attachedWeather by viewModel.attachedWeather.collectAsStateWithLifecycle()
    val weatherLoading by viewModel.weatherLoading.collectAsStateWithLifecycle()
    val mediaNotice by viewModel.mediaNotice.collectAsStateWithLifecycle()
    val useCelsius by viewModel.useCelsius.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachMedia(uri)
        }
    }

    val isBusy = requestState is AiRequestState.Loading || requestState is AiRequestState.Streaming
    val canSend = draft.isNotBlank() || pendingAttachments.isNotEmpty() || attachedWeather != null

    LaunchedEffect(messages.size) {
        val total = messages.size + if (requestState !is AiRequestState.Idle) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    LaunchedEffect(requestState) {
        if (requestState is AiRequestState.Streaming || requestState is AiRequestState.Loading || requestState is AiRequestState.Error) {
            val total = messages.size + 1
            if (total > 0) {
                listState.scrollToItem(total - 1)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        NexusSubTopBar(
            title = "AI Studio",
            subtitle = "Web search · Photos & video · Weather · $defaultModel",
            onBack = onBack,
            actions = {
                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = viewModel::clearChat,
                        modifier = Modifier.testTag("ai_clear_chat")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Clear chat history",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        )

        // Mode switcher pills
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AiStudioMode.entries) { mode ->
                NexusFilterPill(
                    label = mode.label,
                    selected = selectedMode == mode,
                    onClick = { viewModel.selectMode(mode) },
                    testTag = "ai_mode_${mode.name.lowercase()}"
                )
            }
        }

        // Capabilities strip: Web Search toggle, Attach Photo/Video, Live Weather
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                CapabilityPill(
                    label = if (webSearchEnabled) "Web Search ON" else "Web Search OFF",
                    icon = Icons.Outlined.Language,
                    active = webSearchEnabled,
                    onClick = viewModel::toggleWebSearch,
                    testTag = "ai_toggle_web_search"
                )
            }
            item {
                CapabilityPill(
                    label = "Photo / Video",
                    icon = Icons.Outlined.PermMedia,
                    active = pendingAttachments.isNotEmpty(),
                    onClick = {
                        mediaPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    testTag = "ai_attach_media_button"
                )
            }
            item {
                CapabilityPill(
                    label = if (weatherLoading) "Loading..." else "Weather",
                    icon = Icons.Outlined.WbSunny,
                    active = attachedWeather != null,
                    onClick = viewModel::attachWeatherNow,
                    testTag = "ai_attach_weather_button"
                )
            }
        }

        // Optional translate target language strip
        if (selectedMode == AiStudioMode.TRANSLATE) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(TRANSLATE_LANGUAGES) { lang ->
                    NexusFilterPill(
                        label = lang,
                        selected = translateLang == lang,
                        onClick = { viewModel.setTranslateLanguage(lang) },
                        testTag = "ai_lang_${lang.lowercase()}"
                    )
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .widthIn(max = 760.dp)
                .testTag("ai_messages_list"),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty() && requestState is AiRequestState.Idle) {
                item {
                    NexusEmptyState(
                        icon = Icons.Outlined.AutoAwesome,
                        title = "AI Studio · ${selectedMode.label}",
                        message = "Search the live web, analyze public URLs, attach photos or short videos (<18 MB), and pull live weather right inside chat."
                    )
                }
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        items(STARTER_PROMPTS) { prompt ->
                            Surface(
                                onClick = { viewModel.sendPrompt(prompt) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(
                                    text = prompt,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                val sources = remember(msg.sourcesJson) { AiMetadataCodec.decodeSources(msg.sourcesJson) }
                val queries = remember(msg.searchQueriesJson) { AiMetadataCodec.decodeQueries(msg.searchQueriesJson) }
                val attachments = remember(msg.attachmentsJson) { AiMetadataCodec.decodeAttachments(msg.attachmentsJson) }
                val weather = remember(msg.weatherJson) { AiMetadataCodec.decodeWeather(msg.weatherJson) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (isUser) 18.dp else 4.dp,
                            bottomEnd = if (isUser) 4.dp else 18.dp
                        ),
                        color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = if (isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = if (isUser) 1.dp else 0.5.dp,
                        modifier = Modifier.widthIn(max = if (isUser) 320.dp else 340.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                            if (isUser) {
                                AiMessageAttachmentsRow(attachments = attachments)
                                Text(
                                    text = msg.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                if (weather != null) {
                                    AiWeatherBubbleCard(
                                        weather = weather,
                                        useCelsius = useCelsius,
                                        modifier = Modifier.padding(bottom = 10.dp)
                                    )
                                }
                                MarkdownPreview(markdown = msg.content)
                                AiWebGroundingSection(searchQueries = queries, sources = sources)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                clipboard.setClipEntry(
                                                    ClipEntry(ClipData.newPlainText("NEXUS AI", msg.content))
                                                )
                                            }
                                        },
                                        modifier = Modifier.testTag("ai_copy_${msg.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentCopy,
                                            contentDescription = "Copy response",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            when (val req = requestState) {
                is AiRequestState.Loading -> {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 6.dp)
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = req.statusLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                is AiRequestState.Streaming -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.widthIn(max = 340.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                                req.weather?.let { w ->
                                    AiWeatherBubbleCard(
                                        weather = w,
                                        useCelsius = useCelsius,
                                        modifier = Modifier.padding(bottom = 10.dp)
                                    )
                                }
                                MarkdownPreview(markdown = req.text)
                                AiWebGroundingSection(searchQueries = req.searchQueries, sources = req.sources)
                            }
                        }
                    }
                }
                is AiRequestState.Error -> {
                    item {
                        NexusCard(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.25f),
                            elevation = 0.dp
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = req.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    val debugToken = req.appCheckDebugToken
                                    if (debugToken != null) {
                                        TextButton(
                                            onClick = {
                                                scope.launch {
                                                    clipboard.setClipEntry(
                                                        ClipEntry(
                                                            ClipData.newPlainText(
                                                                "NEXUS App Check Debug Token",
                                                                debugToken
                                                            )
                                                        )
                                                    )
                                                }
                                            },
                                            modifier = Modifier.testTag("ai_copy_appcheck_token_button")
                                        ) {
                                            Text("Copy token", color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    TextButton(onClick = viewModel::dismissError) {
                                        Text("Dismiss", color = MaterialTheme.colorScheme.onErrorContainer)
                                    }
                                    TextButton(
                                        onClick = viewModel::retryLastError,
                                        modifier = Modifier.testTag("ai_retry_button")
                                    ) {
                                        Text("Retry", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
                is AiRequestState.Idle -> Unit
            }
        }

        // Composer bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )

                mediaNotice?.let { notice ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = viewModel::clearMediaNotice) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Dismiss notice",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                if (pendingAttachments.isNotEmpty() || attachedWeather != null) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        attachedWeather?.let { w ->
                            item {
                                val t = if (useCelsius) "${"%.0f".format(Locale.US, w.tempCelsius)}°C"
                                else "${"%.0f".format(Locale.US, w.tempCelsius * 9.0 / 5.0 + 32.0)}°F"
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Outlined.WbSunny, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("${w.cityName} · $t", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                                        IconButton(onClick = viewModel::clearAttachedWeather) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Remove weather", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                        items(pendingAttachments, key = { it.id }) { att ->
                            PendingAttachmentChip(
                                attachment = att,
                                onRemove = { viewModel.removeAttachment(att.id) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = viewModel::updateDraft,
                        placeholder = { Text(selectedMode.placeholder) },
                        maxLines = 4,
                        shape = RoundedCornerShape(20.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { if (!isBusy && canSend) viewModel.sendPrompt() }),
                        modifier = Modifier.weight(1f).testTag("ai_input_field")
                    )
                    Surface(
                        shape = CircleShape,
                        color = when {
                            isBusy -> MaterialTheme.colorScheme.errorContainer
                            canSend -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.size(50.dp).clip(CircleShape)
                    ) {
                        if (isBusy) {
                            IconButton(
                                onClick = viewModel::stopGenerating,
                                modifier = Modifier.testTag("ai_stop_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = "Stop generating",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { viewModel.sendPrompt() },
                                enabled = canSend,
                                modifier = Modifier.testTag("ai_send_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send message",
                                    tint = if (canSend) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CapabilityPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
