package com.example.ui.screens.ai

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.core.NetworkUtils
import com.example.data.local.ChatMessageEntity
import com.example.data.remote.GeminiApiException
import com.example.data.remote.GeminiChatMessage
import com.example.data.remote.GeminiInlineMedia
import com.example.data.remote.WeatherFetchResult
import com.example.data.remote.WeatherSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "AiAssistantVM"
private const val PRIMARY_TIMEOUT_MS = 35_000L
private const val FALLBACK_TIMEOUT_MS = 45_000L

enum class AiStudioMode(
    val label: String,
    val placeholder: String,
    val promptPrefix: String
) {
    CHAT("Chat", "Ask, search web, or attach media...", ""),
    SUMMARIZE("Summarize", "Paste text or URL to summarize...", "Summarize the following content clearly into concise bullet points highlighting the key takeaways:\n\n"),
    GRAMMAR("Grammar", "Paste text to proofread...", "Correct grammar, spelling, and clarity in the text below. First give the improved text, then briefly list the key fixes:\n\n"),
    WRITE("Write", "Describe what to draft...", "Write a polished, well-structured draft for the following request:\n\n"),
    EXPLAIN("Explain", "Concept or topic to explain...", "Explain the following topic clearly using simple language, one analogy, and a concise summary:\n\n"),
    STUDY("Study", "Topic or question to study...", "Act as a helpful tutor. Explain this concept clearly and end with 3 quick practice questions:\n\n"),
    CODE_EXPLAIN("Code Explain", "Paste code to explain...", "Explain what the following code does step by step, note any edge cases or bugs, and summarize its time complexity if relevant:\n\n"),
    CODE_FORMAT("Code Format", "Paste code to format/refactor...", "Format, clean up, and improve readability of the following code. Return the formatted code and briefly mention improvements:\n\n"),
    TRANSLATE("Translate", "Text to translate...", "Translate the following text accurately while preserving tone and meaning"),
    NOTE_SUMMARY("Note Summary", "Paste a long note...", "Turn this note into a structured summary with a 1-line TL;DR, key points, and action items:\n\n"),
    TASK_IDEAS("Task Ideas", "Describe your goal or project...", "Break down this goal into 5–8 concrete, prioritized, actionable tasks with estimated durations:\n\n")
}

sealed interface AiRequestState {
    data object Idle : AiRequestState
    data class Loading(val statusLabel: String = "Thinking...") : AiRequestState
    data class Streaming(
        val text: String,
        val sources: List<AiWebSource> = emptyList(),
        val searchQueries: List<String> = emptyList(),
        val weather: AiWeatherCardData? = null
    ) : AiRequestState
    data class Error(
        val message: String,
        val lastPrompt: String
    ) : AiRequestState
}

class AiAssistantViewModel(
    application: Application,
    private val container: AppContainer
) : AndroidViewModel(application) {

    val messages: StateFlow<List<ChatMessageEntity>> = container.chatRepository.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val defaultModelId: StateFlow<String> = container.preferences.settingsFlow
        .map { it.aiDefaultModel }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "gemini-3.5-flash-lite")

    val isUsingOpenRouter: Boolean = container.openRouterApiClient.hasApiKey()

    fun displayModelLabel(selectedModelId: String): String =
        if (isUsingOpenRouter) "OpenRouter (openrouter/free)" else selectedModelId

    val useCelsius: StateFlow<Boolean> = container.preferences.settingsFlow
        .map { it.useCelsius }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val defaultCity: StateFlow<String> = container.preferences.settingsFlow
        .map { it.defaultCity }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "San Francisco")

    private val _selectedMode = MutableStateFlow(AiStudioMode.CHAT)
    val selectedMode: StateFlow<AiStudioMode> = _selectedMode.asStateFlow()

    private val _translateLanguage = MutableStateFlow("Spanish")
    val translateLanguage: StateFlow<String> = _translateLanguage.asStateFlow()

    private val _webSearchEnabled = MutableStateFlow(true)
    val webSearchEnabled: StateFlow<Boolean> = _webSearchEnabled.asStateFlow()

    private val _pendingAttachments = MutableStateFlow<List<PendingMediaAttachment>>(emptyList())
    val pendingAttachments: StateFlow<List<PendingMediaAttachment>> = _pendingAttachments.asStateFlow()

    private val _attachedWeather = MutableStateFlow<WeatherSnapshot?>(null)
    val attachedWeather: StateFlow<AiWeatherCardData?> = _attachedWeather
        .map { it?.let(AiWeatherCardData::fromSnapshot) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _weatherLoading = MutableStateFlow(false)
    val weatherLoading: StateFlow<Boolean> = _weatherLoading.asStateFlow()

    private val _mediaNotice = MutableStateFlow<String?>(null)
    val mediaNotice: StateFlow<String?> = _mediaNotice.asStateFlow()

    private val _requestState = MutableStateFlow<AiRequestState>(AiRequestState.Idle)
    val requestState: StateFlow<AiRequestState> = _requestState.asStateFlow()

    private val _draft = MutableStateFlow("")
    val draft: StateFlow<String> = _draft.asStateFlow()

    private var activeJob: Job? = null

    private val systemPrompt =
        "You are NEXUS AI Studio, a fast, versatile assistant inside the NEXUS Android utility app. " +
            "You can search the live web, read public URLs when provided, analyze attached photos and videos, " +
            "and incorporate live weather context when supplied. Use clean Markdown formatting with short paragraphs, " +
            "bullet lists, and clear headings when helpful. Cite factual web findings naturally."

    private data class ModelConfig(val name: String, val thinkingLevel: String)

    private fun isTransientAiFailure(e: Exception): Boolean =
        e is GeminiApiException && e.isTransient

    private suspend fun <T> runWithFallback(
        block: suspend (ModelConfig) -> T
    ): T {
        val preferHydrogen = defaultModelId.value == "gemini-4-hydrogen"
        val primary = if (preferHydrogen) {
            ModelConfig("gemini-4-hydrogen", "low")
        } else {
            ModelConfig("gemini-3.5-flash-lite", "minimal")
        }
        val fallback = if (preferHydrogen) {
            ModelConfig("gemini-3.5-flash-lite", "minimal")
        } else {
            ModelConfig("gemini-4-hydrogen", "low")
        }
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model (${primary.name}) timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model (${primary.name}) hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun selectMode(mode: AiStudioMode) {
        _selectedMode.value = mode
    }

    fun setTranslateLanguage(lang: String) {
        _translateLanguage.value = lang
    }

    fun toggleWebSearch() {
        _webSearchEnabled.value = !_webSearchEnabled.value
    }

    fun updateDraft(text: String) {
        _draft.value = text
    }

    fun clearMediaNotice() {
        _mediaNotice.value = null
    }

    fun attachMedia(uri: Uri) {
        viewModelScope.launch {
            _mediaNotice.value = null
            when (val res = AiMediaLoader.load(getApplication(), uri)) {
                is MediaLoadResult.Success -> {
                    val item = res.attachment
                    _pendingAttachments.update { existing ->
                        when {
                            item.kind == "video" -> listOf(item)
                            existing.any { it.kind == "video" } -> listOf(item)
                            existing.size >= 4 -> {
                                _mediaNotice.value = "You can attach up to 4 photos per message."
                                existing
                            }
                            else -> existing + item
                        }
                    }
                }
                is MediaLoadResult.Error -> {
                    _mediaNotice.value = res.message
                }
            }
        }
    }

    fun removeAttachment(id: String) {
        _pendingAttachments.update { list -> list.filterNot { it.id == id } }
    }

    fun clearAttachedWeather() {
        _attachedWeather.value = null
    }

    fun attachWeatherNow() {
        if (_weatherLoading.value) return
        val city = AiMetadataCodec.extractWeatherCity(_draft.value) ?: defaultCity.value
        viewModelScope.launch {
            _weatherLoading.value = true
            _mediaNotice.value = null
            when (val result = container.weatherRepository.fetchWeather(city)) {
                is WeatherFetchResult.Success -> _attachedWeather.value = result.snapshot
                is WeatherFetchResult.OfflineWithCache -> {
                    _attachedWeather.value = result.snapshot
                    _mediaNotice.value = result.reason
                }
                is WeatherFetchResult.Error -> {
                    val cached = container.weatherRepository.getCachedLatest()
                    if (cached != null) {
                        _attachedWeather.value = cached
                        _mediaNotice.value = "Live weather unavailable; attached cached forecast for ${cached.cityName}."
                    } else {
                        _mediaNotice.value = result.message
                    }
                }
            }
            _weatherLoading.value = false
        }
    }

    fun stopGenerating() {
        val job = activeJob ?: return
        activeJob = null
        val streaming = _requestState.value as? AiRequestState.Streaming
        job.cancel()
        if (streaming != null && streaming.text.isNotBlank()) {
            viewModelScope.launch {
                container.chatRepository.addMessage(
                    role = "model",
                    content = streaming.text,
                    sourcesJson = AiMetadataCodec.encodeSources(streaming.sources),
                    searchQueriesJson = AiMetadataCodec.encodeQueries(streaming.searchQueries),
                    weatherJson = AiMetadataCodec.encodeWeather(streaming.weather)
                )
            }
        }
        _requestState.value = AiRequestState.Idle
    }

    private fun buildFormattedPrompt(rawText: String, mode: AiStudioMode): String {
        return when (mode) {
            AiStudioMode.CHAT -> rawText
            AiStudioMode.TRANSLATE -> "${mode.promptPrefix} into ${_translateLanguage.value}:\n\n$rawText"
            else -> "${mode.promptPrefix}$rawText"
        }
    }

    private suspend fun resolveWeatherForPrompt(rawText: String, explicit: WeatherSnapshot?): WeatherSnapshot? {
        if (explicit != null) return explicit
        if (!AiMetadataCodec.isWeatherQuery(rawText)) return null
        val city = AiMetadataCodec.extractWeatherCity(rawText) ?: defaultCity.value
        return when (val res = container.weatherRepository.fetchWeather(city)) {
            is WeatherFetchResult.Success -> res.snapshot
            is WeatherFetchResult.OfflineWithCache -> res.snapshot
            is WeatherFetchResult.Error -> {
                if (AiMetadataCodec.extractWeatherCity(rawText) == null) {
                    container.weatherRepository.getCachedLatest()
                } else {
                    null
                }
            }
        }
    }

    fun sendPrompt(overridePrompt: String? = null, isRetry: Boolean = false) {
        if (_requestState.value is AiRequestState.Loading || _requestState.value is AiRequestState.Streaming) {
            return
        }
        val attachmentsToSend = if (isRetry) emptyList() else _pendingAttachments.value
        val explicitWeather = if (isRetry) null else _attachedWeather.value
        val typed = (overridePrompt ?: _draft.value).trim()
        val rawText = when {
            typed.isNotEmpty() -> typed
            attachmentsToSend.any { it.kind == "video" } -> "Summarize and describe what happens in this video."
            attachmentsToSend.isNotEmpty() -> "Analyze and describe what is in this photo."
            explicitWeather != null -> "Give me a helpful weather summary and practical recommendations for today."
            else -> return
        }

        val mode = _selectedMode.value
        val displayText = if (isRetry || mode == AiStudioMode.CHAT || overridePrompt != null) {
            rawText
        } else {
            "[${mode.label}] $rawText"
        }
        val basePromptForModel = if (isRetry) rawText else buildFormattedPrompt(rawText, mode)
        val useWeb = _webSearchEnabled.value

        if (overridePrompt == null) _draft.value = ""
        if (!isRetry) {
            _pendingAttachments.value = emptyList()
            _attachedWeather.value = null
            _mediaNotice.value = null
        }

        if (!container.openRouterApiClient.hasApiKey() && !container.geminiApiClient.hasApiKey()) {
            _requestState.value = AiRequestState.Error(
                message = "No AI API key is configured in this build. Add OPENROUTER_API_KEY (or GEMINI_API_KEY) to GitHub Actions Secrets and rebuild.",
                lastPrompt = displayText
            )
            return
        }

        if (!NetworkUtils.isNetworkAvailable(getApplication())) {
            _requestState.value = AiRequestState.Error(
                message = "You appear to be offline. Connect to the internet to use NEXUS AI Studio.",
                lastPrompt = displayText
            )
            return
        }

        val rawHistory = messages.value.filter { !it.isError }
        val trimmedHistory = if (isRetry && rawHistory.lastOrNull()?.role == "user" && rawHistory.lastOrNull()?.content == displayText) {
            rawHistory.dropLast(1)
        } else {
            rawHistory
        }
        val historySnapshot: List<GeminiChatMessage> = trimmedHistory
            .takeLast(8)
            .map { msg ->
                GeminiChatMessage(
                    role = if (msg.role == "user") "user" else "model",
                    text = msg.content
                )
            }

        activeJob = viewModelScope.launch {
            val attachmentInfos = attachmentsToSend.map { it.toInfo() }
            if (!isRetry) {
                container.chatRepository.addMessage(
                    role = "user",
                    content = displayText,
                    attachmentsJson = AiMetadataCodec.encodeAttachments(attachmentInfos)
                )
            }
            _requestState.value = AiRequestState.Loading(
                when {
                    attachmentsToSend.any { it.kind == "video" } -> "Analyzing video..."
                    attachmentsToSend.isNotEmpty() -> "Analyzing photo..."
                    explicitWeather != null || AiMetadataCodec.isWeatherQuery(rawText) -> "Fetching live weather..."
                    useWeb -> "Searching web & thinking..."
                    else -> "Thinking..."
                }
            )

            try {
                val weatherSnapshot = resolveWeatherForPrompt(rawText, explicitWeather)
                val weatherCard = weatherSnapshot?.let(AiWeatherCardData::fromSnapshot)
                val fullPromptText = if (weatherSnapshot != null) {
                    "${AiMetadataCodec.formatWeatherForPrompt(weatherSnapshot, useCelsius.value)}\n\nUSER REQUEST:\n$basePromptForModel"
                } else {
                    basePromptForModel
                }

                val mediaPayload = attachmentsToSend.map { att ->
                    GeminiInlineMedia(
                        kind = att.kind,
                        mimeType = att.mimeType,
                        bytes = att.bytes
                    )
                }

                val result = if (isUsingOpenRouter) {
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        container.openRouterApiClient.streamChat(
                            modelName = defaultModelId.value,
                            systemInstruction = systemPrompt,
                            history = historySnapshot,
                            promptText = fullPromptText,
                            attachments = mediaPayload,
                            enableWeb = useWeb,
                            onUpdate = { update ->
                                if (update.text.isNotEmpty()) {
                                    _requestState.value = AiRequestState.Streaming(
                                        text = update.text,
                                        sources = update.sources,
                                        searchQueries = update.searchQueries,
                                        weather = weatherCard
                                    )
                                }
                            }
                        )
                    }
                } else {
                    runWithFallback { model ->
                        container.geminiApiClient.streamChat(
                            modelName = model.name,
                            thinkingLevel = model.thinkingLevel,
                            systemInstruction = systemPrompt,
                            history = historySnapshot,
                            promptText = fullPromptText,
                            attachments = mediaPayload,
                            enableWeb = useWeb,
                            onUpdate = { update ->
                                if (update.text.isNotEmpty()) {
                                    _requestState.value = AiRequestState.Streaming(
                                        text = update.text,
                                        sources = update.sources,
                                        searchQueries = update.searchQueries,
                                        weather = weatherCard
                                    )
                                }
                            }
                        )
                    }
                }

                if (result.text.isNotBlank()) {
                    container.chatRepository.addMessage(
                        role = "model",
                        content = result.text,
                        sourcesJson = AiMetadataCodec.encodeSources(result.sources),
                        searchQueriesJson = AiMetadataCodec.encodeQueries(result.searchQueries),
                        weatherJson = AiMetadataCodec.encodeWeather(weatherCard)
                    )
                    _requestState.value = AiRequestState.Idle
                } else {
                    _requestState.value = AiRequestState.Error(
                        message = "The AI returned an empty response. Please try again.",
                        lastPrompt = displayText
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI request timed out after fallback", e)
                _requestState.value = AiRequestState.Error(
                    message = "Request timed out. Please check your connection and try again.",
                    lastPrompt = displayText
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat request failed", e)
                val message = (e.localizedMessage ?: e.message.orEmpty())
                    .ifBlank { "AI request failed. Please try again." }
                _requestState.value = AiRequestState.Error(
                    message = message,
                    lastPrompt = displayText
                )
            } finally {
                activeJob = null
            }
        }
    }

    fun dismissError() {
        _requestState.value = AiRequestState.Idle
    }

    fun retryLastError() {
        val error = _requestState.value as? AiRequestState.Error ?: return
        _requestState.value = AiRequestState.Idle
        sendPrompt(overridePrompt = error.lastPrompt, isRetry = true)
    }

    fun clearChat() {
        activeJob?.cancel()
        activeJob = null
        _pendingAttachments.value = emptyList()
        _attachedWeather.value = null
        _mediaNotice.value = null
        viewModelScope.launch {
            container.chatRepository.clearAll()
            _requestState.value = AiRequestState.Idle
        }
    }

    override fun onCleared() {
        activeJob?.cancel()
        super.onCleared()
    }

    companion object {
        fun factory(application: Application, container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AiAssistantViewModel(application, container) as T
                }
            }
    }
}
