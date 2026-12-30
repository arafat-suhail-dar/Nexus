package com.example.data.remote

import android.util.Base64
import com.example.BuildConfig
import com.example.ui.screens.ai.AiWebSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InterruptedIOException

private const val OPENROUTER_CHAT_ENDPOINT = "https://openrouter.ai/api/v1/chat/completions"
private const val OPENROUTER_FREE_MODEL = "openrouter/free"
private const val OPENROUTER_REFERER = "https://github.com/arafat-suhail-dar/Nexus"
private const val OPENROUTER_APP_TITLE = "NEXUS"
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
private val OPENROUTER_TRANSIENT_CODES = setOf(408, 429, 500, 502, 503, 504)
private val OPENROUTER_NON_TRANSIENT_CODES = setOf(400, 401, 402, 403, 404)

internal class OpenRouterSseAccumulator {
    val textBuffer = StringBuilder()
    val sourcesMap = linkedMapOf<String, AiWebSource>()
    var activeModel: String? = null

    fun applyDataLine(dataJson: String): Boolean {
        val trimmed = dataJson.trim()
        if (trimmed.isEmpty() || trimmed == "[DONE]") return false

        val root = runCatching { JSONObject(trimmed) }.getOrNull() ?: return false
        root.optString("model").takeIf { it.isNotBlank() }?.let { activeModel = it }

        val errObj = root.optJSONObject("error")
        if (errObj != null) {
            val code = errObj.optInt("code").takeIf { it > 0 }
            val message = errObj.optString("message").ifBlank { "OpenRouter returned a streaming error." }
            throw GeminiApiException(
                message = message,
                statusCode = code,
                isTransient = OpenRouterApiClient.isTransientStatus(code, message)
            )
        }

        val choices = root.optJSONArray("choices") ?: return false
        if (choices.length() == 0) return false
        val choice = choices.optJSONObject(0) ?: return false

        var changed = false
        val delta = choice.optJSONObject("delta")
        if (delta != null) {
            if (!delta.isNull("content")) {
                val content = delta.optString("content")
                if (content.isNotEmpty()) {
                    textBuffer.append(content)
                    changed = true
                }
            }
            if (collectAnnotations(delta.optJSONArray("annotations"))) {
                changed = true
            }
        }

        val message = choice.optJSONObject("message")
        if (message != null) {
            if (textBuffer.isEmpty() && !message.isNull("content")) {
                val content = message.optString("content")
                if (content.isNotEmpty()) {
                    textBuffer.append(content)
                    changed = true
                }
            }
            if (collectAnnotations(message.optJSONArray("annotations"))) {
                changed = true
            }
        }

        return changed
    }

    private fun collectAnnotations(annotations: JSONArray?): Boolean {
        if (annotations == null) return false
        var changed = false
        for (i in 0 until annotations.length()) {
            val ann = annotations.optJSONObject(i) ?: continue
            val type = ann.optString("type")
            if (type.isNotEmpty() && type != "url_citation") continue
            val nested = ann.optJSONObject("url_citation") ?: ann
            val uri = nested.optString("url").ifBlank { nested.optString("uri") }.trim()
            if (uri.isNotEmpty()) {
                val title = nested.optString("title").trim().ifEmpty { uri }
                val source = AiWebSource(title = title, uri = uri)
                if (sourcesMap[uri] != source) {
                    sourcesMap[uri] = source
                    changed = true
                }
            }
        }
        return changed
    }

    fun snapshot(): GeminiStreamUpdate = GeminiStreamUpdate(
        text = textBuffer.toString(),
        sources = sourcesMap.values.toList(),
        searchQueries = emptyList()
    )
}

class OpenRouterApiClient(
    private val okHttpClient: OkHttpClient,
    private val apiKeyProvider: () -> String = { resolveOpenRouterKey() },
    private val endpointUrl: String = OPENROUTER_CHAT_ENDPOINT,
    private val base64Encoder: (ByteArray) -> String = { Base64.encodeToString(it, Base64.NO_WRAP) }
) {
    fun hasApiKey(): Boolean {
        val key = apiKeyProvider().trim()
        return isUsableKey(key)
    }

    suspend fun streamChat(
        modelName: String,
        systemInstruction: String,
        history: List<GeminiChatMessage>,
        promptText: String,
        attachments: List<GeminiInlineMedia>,
        enableWeb: Boolean,
        onUpdate: (GeminiStreamUpdate) -> Unit
    ): GeminiChatResult = withContext(Dispatchers.IO) {
        val apiKey = apiKeyProvider().trim()
        if (!isUsableKey(apiKey)) {
            throw GeminiApiException(
                message = "OPENROUTER_API_KEY is not configured in this build. Add OPENROUTER_API_KEY (or GEMINI_API_KEY) to GitHub Actions Secrets and rebuild.",
                isTransient = false
            )
        }

        val resolvedModel = resolveModelSlug(modelName)

        // Attempt with OpenRouter web search server tool when enabled; gracefully retry without
        // it if the account has $0 credits (HTTP 402) or the chosen free model rejects tools (HTTP 400).
        if (enableWeb) {
            try {
                return@withContext executeStreamRequest(
                    apiKey = apiKey,
                    modelName = resolvedModel,
                    systemInstruction = systemInstruction,
                    history = history,
                    promptText = promptText,
                    attachments = attachments,
                    includeWebTool = true,
                    onUpdate = onUpdate
                )
            } catch (e: GeminiApiException) {
                if (e.statusCode == 400 || e.statusCode == 402 || e.statusCode == 404) {
                    return@withContext executeStreamRequest(
                        apiKey = apiKey,
                        modelName = resolvedModel,
                        systemInstruction = systemInstruction,
                        history = history,
                        promptText = promptText,
                        attachments = attachments,
                        includeWebTool = false,
                        onUpdate = onUpdate
                    )
                }
                throw e
            }
        }

        return@withContext executeStreamRequest(
            apiKey = apiKey,
            modelName = resolvedModel,
            systemInstruction = systemInstruction,
            history = history,
            promptText = promptText,
            attachments = attachments,
            includeWebTool = false,
            onUpdate = onUpdate
        )
    }

    private suspend fun executeStreamRequest(
        apiKey: String,
        modelName: String,
        systemInstruction: String,
        history: List<GeminiChatMessage>,
        promptText: String,
        attachments: List<GeminiInlineMedia>,
        includeWebTool: Boolean,
        onUpdate: (GeminiStreamUpdate) -> Unit
    ): GeminiChatResult {
        val payload = buildRequestBody(
            modelName = modelName,
            systemInstruction = systemInstruction,
            history = history,
            promptText = promptText,
            attachments = attachments,
            enableWebTool = includeWebTool,
            base64Encoder = base64Encoder
        )

        val request = Request.Builder()
            .url(endpointUrl)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("HTTP-Referer", OPENROUTER_REFERER)
            .addHeader("X-Title", OPENROUTER_APP_TITLE)
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "text/event-stream")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val call: Call = okHttpClient.newCall(request)
        try {
            val response = call.execute()
            response.use { res ->
                if (!res.isSuccessful) {
                    val errorBody = runCatching { res.body?.string().orEmpty() }.getOrDefault("")
                    val message = formatHttpError(res.code, errorBody)
                    throw GeminiApiException(
                        message = message,
                        statusCode = res.code,
                        isTransient = isTransientStatus(res.code, message)
                    )
                }

                val body = res.body ?: throw GeminiApiException(
                    message = "OpenRouter returned an empty response body.",
                    isTransient = true
                )

                val accumulator = OpenRouterSseAccumulator()
                parseSseStream(
                    reader = body.charStream().buffered(),
                    accumulator = accumulator,
                    onEventApplied = {
                        currentCoroutineContext().ensureActive()
                        onUpdate(accumulator.snapshot())
                    }
                )

                return GeminiChatResult(
                    text = accumulator.textBuffer.toString(),
                    sources = accumulator.sourcesMap.values.toList(),
                    searchQueries = emptyList()
                )
            }
        } catch (e: CancellationException) {
            call.cancel()
            throw e
        } catch (e: GeminiApiException) {
            throw e
        } catch (e: InterruptedIOException) {
            currentCoroutineContext().ensureActive()
            throw GeminiApiException(
                message = "Request to OpenRouter timed out.",
                isTransient = true,
                cause = e
            )
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            throw GeminiApiException(
                message = e.message?.takeIf { it.isNotBlank() } ?: "Network error contacting OpenRouter.",
                isTransient = true,
                cause = e
            )
        }
    }

    companion object {
        fun isOpenRouterKey(key: String): Boolean {
            val trimmed = key.trim()
            return trimmed.startsWith("sk-or-", ignoreCase = true)
        }

        private fun isUsableKey(raw: String): Boolean {
            val key = raw.trim()
            return key.isNotEmpty() &&
                key != "MY_OPENROUTER_API_KEY" &&
                key != "MY_GEMINI_API_KEY" &&
                !key.startsWith("YOUR_")
        }

        fun resolveOpenRouterKey(): String {
            val dedicated = BuildConfig.OPENROUTER_API_KEY.trim()
            if (isUsableKey(dedicated)) return dedicated
            val legacy = BuildConfig.GEMINI_API_KEY.trim()
            if (isUsableKey(legacy) && isOpenRouterKey(legacy)) return legacy
            return ""
        }

        internal fun resolveModelSlug(modelName: String): String = when {
            modelName.contains("/") -> modelName
            else -> OPENROUTER_FREE_MODEL
        }

        internal fun buildRequestBody(
            modelName: String,
            systemInstruction: String,
            history: List<GeminiChatMessage>,
            promptText: String,
            attachments: List<GeminiInlineMedia>,
            enableWebTool: Boolean,
            base64Encoder: (ByteArray) -> String
        ): String {
            val messages = JSONArray()
            if (systemInstruction.isNotBlank()) {
                messages.put(
                    JSONObject()
                        .put("role", "system")
                        .put("content", systemInstruction)
                )
            }

            history.forEach { msg ->
                if (msg.text.isBlank()) return@forEach
                val role = if (msg.role == "user") "user" else "assistant"
                messages.put(
                    JSONObject()
                        .put("role", role)
                        .put("content", msg.text)
                )
            }

            val userMsg = JSONObject().put("role", "user")
            if (attachments.isEmpty()) {
                userMsg.put("content", promptText)
            } else {
                val parts = JSONArray()
                parts.put(
                    JSONObject()
                        .put("type", "text")
                        .put("text", promptText)
                )
                attachments.forEach { att ->
                    val dataUrl = "data:${att.mimeType};base64,${base64Encoder(att.bytes)}"
                    if (att.kind == "video") {
                        parts.put(
                            JSONObject()
                                .put("type", "video_url")
                                .put("video_url", JSONObject().put("url", dataUrl))
                        )
                    } else {
                        parts.put(
                            JSONObject()
                                .put("type", "image_url")
                                .put("image_url", JSONObject().put("url", dataUrl))
                        )
                    }
                }
                userMsg.put("content", parts)
            }
            messages.put(userMsg)

            val root = JSONObject()
                .put("model", modelName)
                .put("messages", messages)
                .put("stream", true)

            if (enableWebTool) {
                root.put(
                    "tools",
                    JSONArray().put(JSONObject().put("type", "openrouter:web_search"))
                )
            }

            return root.toString()
        }

        internal suspend fun parseSseStream(
            reader: BufferedReader,
            accumulator: OpenRouterSseAccumulator,
            onEventApplied: suspend () -> Unit
        ) {
            val dataLines = mutableListOf<String>()

            suspend fun dispatchIfPresent() {
                if (dataLines.isNotEmpty()) {
                    val data = dataLines.joinToString("\n")
                    dataLines.clear()
                    val changed = accumulator.applyDataLine(data)
                    if (changed) {
                        onEventApplied()
                    }
                }
            }

            while (true) {
                val line = reader.readLine() ?: break
                when {
                    line.isEmpty() -> dispatchIfPresent()
                    line.startsWith(":") -> Unit // SSE keepalive comment
                    line.startsWith("data:") -> dataLines.add(line.substringAfter("data:").trimStart())
                }
            }
            dispatchIfPresent()
        }

        internal fun formatHttpError(code: Int, rawBody: String): String {
            val parsedMessage = runCatching {
                val json = JSONObject(rawBody)
                json.optJSONObject("error")?.optString("message").orEmpty()
                    .ifBlank { json.optString("message") }
            }.getOrDefault("").trim()

            return when (code) {
                401, 403 -> parsedMessage.ifBlank {
                    "OpenRouter API key was rejected (HTTP $code). Verify your key in GitHub Actions Secrets and rebuild."
                }
                402 -> parsedMessage.ifBlank {
                    "OpenRouter reported insufficient credits (HTTP 402). Add credits or use a free model."
                }
                429 -> parsedMessage.ifBlank {
                    "OpenRouter rate limit reached (HTTP 429). Please wait a moment and try again."
                }
                else -> parsedMessage.ifBlank { "OpenRouter request failed (HTTP $code)." }
            }
        }

        internal fun isTransientStatus(code: Int?, message: String): Boolean {
            if (code != null) {
                if (code in OPENROUTER_NON_TRANSIENT_CODES) return false
                if (code in OPENROUTER_TRANSIENT_CODES) return true
            }
            val lower = message.lowercase()
            return listOf(
                "unavailable",
                "overloaded",
                "high demand",
                "rate limit",
                "too many requests",
                "temporarily",
                "timed out"
            ).any { it in lower }
        }
    }
}
