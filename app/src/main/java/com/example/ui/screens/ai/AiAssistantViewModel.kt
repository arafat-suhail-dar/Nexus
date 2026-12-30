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
import com.example.core.getLocalAppCheckDebugToken
import com.example.data.local.ChatMessageEntity
import com.example.data.remote.WeatherFetchResult
import com.example.data.remote.WeatherSnapshot
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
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
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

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
        val lastPrompt: String,
        val appCheckDebugToken: String? = null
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

    private val systemPrompt = content {
        text(
            "You are NEXUS AI Studio, a fast, versatile assistant inside the NEXUS Android utility app. " +
                "You can search the live web, read public URLs when provided, analyze attached photos and videos, " +
                "and incorporate live weather context when supplied. Use clean Markdown formatting with short paragraphs, " +
                "bullet lists, and clear headings when helpful. Cite factual web findings naturally."
        )
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        enableWeb: Boolean
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        tools = if (enableWeb) listOf(Tool.googleSearch(), Tool.urlContext()) else null,
        systemInstruction = systemPrompt
    )

    private val flashLiteModel by lazy { createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, enableWeb = false) }
    private val hydrogenModel by lazy { createModel("gemini-4-hydrogen", ThinkingLevel.LOW, enableWeb = false) }
    private val flashLiteWebModel by lazy { createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, enableWeb = true) }
    private val hydrogenWebModel by lazy { createModel("gemini-4-hydrogen", ThinkingLevel.LOW, enableWeb = true) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        enableWeb: Boolean,
        block: suspend (GenerativeModel) -> T
    ): T {
        val preferHydrogen = defaultModelId.value == "gemini-4-hydrogen"
        val primary = when {
            preferHydrogen && enableWeb -> hydrogenWebModel
            preferHydrogen -> hydrogenModel
            enableWeb -> flashLiteWebModel
            else -> flashLiteModel
        }
        val fallback = when {
            preferHydrogen && enableWeb -> flashLiteWebModel
            preferHydrogen -> flashLiteModel
            enableWeb -> hydrogenWebModel
            else -> hydrogenModel
        }
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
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

        if (FirebaseApp.getApps(getApplication()).isEmpty()) {
            _requestState.value = AiRequestState.Error(
                message = "Firebase is not configured in this build (google-services.json missing). Add GOOGLE_SERVICES_JSON to your build secrets.",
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
        val historySnapshot: List<Content> = trimmedHistory
            .takeLast(8)
            .map { msg ->
                content(role = if (msg.role == "user") "user" else "model") {
                    text(msg.content)
                }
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

                val outgoingContent = content("user") {
                    attachmentsToSend.forEach { att ->
                        inlineData(att.bytes, att.mimeType)
                    }
                    text(fullPromptText)
                }

                var collectedSources = emptyList<AiWebSource>()
                var collectedQueries = emptyList<String>()

                val reply = runWithFallback(enableWeb = useWeb) { model ->
                    val chat = model.startChat(history = historySnapshot)
                    val buffer = StringBuilder()
                    val sourcesMap = linkedMapOf<String, AiWebSource>()
                    val queriesSet = linkedSetOf<String>()

                    chat.sendMessageStream(outgoingContent).collect { chunk ->
                        val meta = chunk.candidates.firstOrNull()?.groundingMetadata
                        if (meta != null) {
                            meta.webSearchQueries.forEach { q ->
                                if (q.isNotBlank()) queriesSet.add(q.trim())
                            }
                            meta.groundingChunks.forEach { gc ->
                                val web = gc.web
                                val uri = web?.uri?.trim().orEmpty()
                                if (uri.isNotEmpty()) {
                                    val title = web?.title?.trim().orEmpty().ifEmpty { uri }
                                    sourcesMap[uri] = AiWebSource(title = title, uri = uri)
                                }
                            }
                        }
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            collectedSources = sourcesMap.values.toList()
                            collectedQueries = queriesSet.toList()
                            _requestState.value = AiRequestState.Streaming(
                                text = buffer.toString(),
                                sources = collectedSources,
                                searchQueries = collectedQueries,
                                weather = weatherCard
                            )
                        }
                    }
                    collectedSources = sourcesMap.values.toList()
                    collectedQueries = queriesSet.toList()
                    buffer.toString()
                }

                if (reply.isNotBlank()) {
                    container.chatRepository.addMessage(
                        role = "model",
                        content = reply,
                        sourcesJson = AiMetadataCodec.encodeSources(collectedSources),
                        searchQueriesJson = AiMetadataCodec.encodeQueries(collectedQueries),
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
                Log.e(TAG, "Firebase AI chat failed", e)
                val rawMessage = e.localizedMessage ?: e.message.orEmpty()
                val isAppCheckError = rawMessage.contains("app check", ignoreCase = true)
                val debugToken = if (isAppCheckError) {
                    getLocalAppCheckDebugToken(getApplication())
                } else {
                    null
                }
                val friendlyMessage = if (isAppCheckError && debugToken != null) {
                    "Firebase App Check rejected this debug build's token. Tap \"Copy token\" below and add it under Firebase Console → App Check → Apps → com.nexus.app → Manage debug tokens."
                } else {
                    rawMessage.ifBlank { "AI request failed. Please try again." }
                }
                _requestState.value = AiRequestState.Error(
                    message = friendlyMessage,
                    lastPrompt = displayText,
                    appCheckDebugToken = debugToken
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
