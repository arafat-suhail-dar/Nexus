package com.example.ui.screens.ai

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.core.NetworkUtils
import com.example.core.getLocalAppCheckDebugToken
import com.example.data.local.ChatMessageEntity
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "AiAssistantVM"
private const val PRIMARY_TIMEOUT_MS = 20_000L
private const val FALLBACK_TIMEOUT_MS = 30_000L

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
    CHAT("Chat", "Ask NEXUS AI...", ""),
    SUMMARIZE("Summarize", "Paste text to summarize...", "Summarize the following text clearly into concise bullet points highlighting the key takeaways:\n\n"),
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
    data object Loading : AiRequestState
    data class Streaming(val text: String) : AiRequestState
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

    private val _selectedMode = MutableStateFlow(AiStudioMode.CHAT)
    val selectedMode: StateFlow<AiStudioMode> = _selectedMode.asStateFlow()

    private val _translateLanguage = MutableStateFlow("Spanish")
    val translateLanguage: StateFlow<String> = _translateLanguage.asStateFlow()

    private val _requestState = MutableStateFlow<AiRequestState>(AiRequestState.Idle)
    val requestState: StateFlow<AiRequestState> = _requestState.asStateFlow()

    private val _draft = MutableStateFlow("")
    val draft: StateFlow<String> = _draft.asStateFlow()

    private var activeJob: Job? = null

    private val systemPrompt = content {
        text(
            "You are NEXUS AI Studio, a fast, concise, and versatile assistant inside the " +
                "NEXUS Android utility ecosystem. Answer directly with clean formatting, short " +
                "paragraphs, and bullet lists when helpful."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val flashLiteModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val hydrogenModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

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

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        val preferHydrogen = defaultModelId.value == "gemini-4-hydrogen"
        val primary = if (preferHydrogen) hydrogenModel else flashLiteModel
        val fallback = if (preferHydrogen) flashLiteModel else hydrogenModel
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

    fun updateDraft(text: String) {
        _draft.value = text
    }

    fun stopGenerating() {
        val job = activeJob ?: return
        activeJob = null
        val partial = (_requestState.value as? AiRequestState.Streaming)?.text
        job.cancel()
        if (!partial.isNullOrBlank()) {
            viewModelScope.launch {
                container.chatRepository.addMessage(role = "model", content = partial)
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

    fun sendPrompt(overridePrompt: String? = null, isRetry: Boolean = false) {
        val rawText = (overridePrompt ?: _draft.value).trim()
        if (rawText.isEmpty() || _requestState.value is AiRequestState.Loading || _requestState.value is AiRequestState.Streaming) {
            return
        }
        val mode = _selectedMode.value
        val displayText = if (isRetry || mode == AiStudioMode.CHAT || overridePrompt != null) {
            rawText
        } else {
            "[${mode.label}] $rawText"
        }
        val promptForModel = if (isRetry) rawText else buildFormattedPrompt(rawText, mode)

        if (overridePrompt == null) {
            _draft.value = ""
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
            if (!isRetry) {
                container.chatRepository.addMessage(role = "user", content = displayText)
            }
            _requestState.value = AiRequestState.Loading

            try {
                val reply = runWithFallback { model ->
                    val chat = model.startChat(history = historySnapshot)
                    val buffer = StringBuilder()
                    chat.sendMessageStream(promptForModel).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            _requestState.value = AiRequestState.Streaming(buffer.toString())
                        }
                    }
                    buffer.toString()
                }

                if (reply.isNotBlank()) {
                    container.chatRepository.addMessage(role = "model", content = reply)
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
