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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "AiAssistantVM"
private const val PRIMARY_TIMEOUT_MS = 15_000L
private const val FALLBACK_TIMEOUT_MS = 25_000L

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

    private val _requestState = MutableStateFlow<AiRequestState>(AiRequestState.Idle)
    val requestState: StateFlow<AiRequestState> = _requestState.asStateFlow()

    private val _draft = MutableStateFlow("")
    val draft: StateFlow<String> = _draft.asStateFlow()

    private var activeJob: Job? = null

    private val systemPrompt = content {
        text(
            "You are NEXUS Assistant, a fast, concise, and helpful everyday utility assistant " +
                "inside the NEXUS Android app. Answer directly with short paragraphs and bullet " +
                "lists when helpful. Keep formatting clean."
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

    // Use ultra-fast gemini-3.5-flash-lite with MINIMAL thinking for low-latency chat UX.
    private val primaryModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    // Automatic fallback to gemini-4-hydrogen with LOW thinking on transient errors or timeouts.
    private val fallbackModel by lazy {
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
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Fast model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Fast model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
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

    fun sendPrompt(overridePrompt: String? = null, isRetry: Boolean = false) {
        val text = (overridePrompt ?: _draft.value).trim()
        if (text.isEmpty() || _requestState.value is AiRequestState.Loading || _requestState.value is AiRequestState.Streaming) {
            return
        }
        if (overridePrompt == null) {
            _draft.value = ""
        }

        if (FirebaseApp.getApps(getApplication()).isEmpty()) {
            _requestState.value = AiRequestState.Error(
                message = "Firebase is not configured in this build (google-services.json missing). Add GOOGLE_SERVICES_JSON to your build secrets.",
                lastPrompt = text
            )
            return
        }

        if (!NetworkUtils.isNetworkAvailable(getApplication())) {
            _requestState.value = AiRequestState.Error(
                message = "You appear to be offline. Connect to the internet to chat with NEXUS AI.",
                lastPrompt = text
            )
            return
        }

        // Keep history concise for fast responses, and avoid duplicating the trailing user turn on retry.
        val rawHistory = messages.value.filter { !it.isError }
        val trimmedHistory = if (isRetry && rawHistory.lastOrNull()?.role == "user" && rawHistory.lastOrNull()?.content == text) {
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
                container.chatRepository.addMessage(role = "user", content = text)
            }
            _requestState.value = AiRequestState.Loading

            try {
                val reply = runWithFallback { model ->
                    val chat = model.startChat(history = historySnapshot)
                    val buffer = StringBuilder()
                    chat.sendMessageStream(text).collect { chunk ->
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
                        lastPrompt = text
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI request timed out after fallback", e)
                _requestState.value = AiRequestState.Error(
                    message = "Request timed out. Please check your connection and try again.",
                    lastPrompt = text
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
                    lastPrompt = text,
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
