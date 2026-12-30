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

private const val GEMINI_INTERACTIONS_ENDPOINT =
    "https://generativelanguage.googleapis.com/v1beta/interactions"
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
private val TRANSIENT_STATUS_CODES = setOf(429, 500, 502, 503, 504)
private val NON_TRANSIENT_STATUS_CODES = setOf(400, 401, 403, 404)

data class GeminiChatMessage(
    val role: String, // "user" or "model"
    val text: String
)

data class GeminiInlineMedia(
    val kind: String, // "image" or "video"
    val mimeType: String,
    val bytes: ByteArray
)

data class GeminiStreamUpdate(
    val text: String,
    val sources: List<AiWebSource>,
    val searchQueries: List<String>
)

data class GeminiChatResult(
    val text: String,
    val sources: List<AiWebSource>,
    val searchQueries: List<String>
)

class GeminiApiException(
    message: String,
    val statusCode: Int? = null,
    val isTransient: Boolean = false,
    cause: Throwable? = null
) : IOException(message, cause)

internal class GeminiSseAccumulator {
    val textBuffer = StringBuilder()
    val sourcesMap = linkedMapOf<String, AiWebSource>()
    val queriesSet = linkedSetOf<String>()

    fun applyEvent(eventType: String?, dataJson: String): Boolean {
        val trimmed = dataJson.trim()
        if (trimmed.isEmpty() || trimmed == "[DONE]") return false

        val root = runCatching { JSONObject(trimmed) }.getOrNull() ?: return false
        val type = root.optString("event_type").ifBlank { eventType.orEmpty() }
        var changed = false

        when (type) {
            "error" -> {
                val errObj = root.optJSONObject("error")
                val code = errObj?.optInt("code")?.takeIf { it > 0 }
                val message = errObj?.optString("message").orEmpty()
                    .ifBlank { root.optString("message") }
                    .ifBlank { "Gemini API returned a streaming error." }
                throw GeminiApiException(
                    message = message,
                    statusCode = code,
                    isTransient = GeminiApiClient.isTransientStatus(code, message)
                )
            }

            "step.delta" -> {
                val delta = root.optJSONObject("delta") ?: return false
                when (delta.optString("type")) {
                    "text" -> {
                        val text = delta.optString("text")
                        if (text.isNotEmpty()) {
                            textBuffer.append(text)
                            changed = true
                        }
                    }

                    "text_annotation_delta" -> {
                        if (collectAnnotations(delta.optJSONArray("annotations"))) {
                            changed = true
                        }
                    }

                    "google_search_call" -> {
                        if (collectQueries(delta.optJSONObject("arguments"))) {
                            changed = true
                        }
                    }
                }
            }

            "step.start" -> {
                val step = root.optJSONObject("step") ?: return false
                if (collectStepMetadata(step)) {
                    changed = true
                }
            }

            "interaction.completed" -> {
                val steps = root.optJSONObject("interaction")?.optJSONArray("steps") ?: return false
                for (i in 0 until steps.length()) {
                    val step = steps.optJSONObject(i) ?: continue
                    if (collectStepMetadata(step, appendTextIfEmpty = textBuffer.isEmpty())) {
                        changed = true
                    }
                }
            }
        }

        return changed
    }

    private fun collectStepMetadata(step: JSONObject, appendTextIfEmpty: Boolean = false): Boolean {
        var changed = false
        when (step.optString("type")) {
            "google_search_call" -> {
                if (collectQueries(step.optJSONObject("arguments"))) changed = true
                val content = step.optJSONArray("content")
                if (content != null) {
                    for (i in 0 until content.length()) {
                        val q = content.optJSONObject(i)?.optString("text")?.trim().orEmpty()
                        if (q.isNotEmpty() && queriesSet.add(q)) changed = true
                    }
                }
            }

            "model_output" -> {
                val content = step.optJSONArray("content")
                if (content != null) {
                    for (i in 0 until content.length()) {
                        val block = content.optJSONObject(i) ?: continue
                        if (collectAnnotations(block.optJSONArray("annotations"))) {
                            changed = true
                        }
                        if (appendTextIfEmpty && block.optString("type") == "text") {
                            val text = block.optString("text")
                            if (text.isNotEmpty()) {
                                textBuffer.append(text)
                                changed = true
                            }
                        }
                    }
                }
            }
        }
        return changed
    }

    private fun collectQueries(args: JSONObject?): Boolean {
        val queries = args?.optJSONArray("queries") ?: return false
        var changed = false
        for (i in 0 until queries.length()) {
            val q = queries.optString(i).trim()
            if (q.isNotEmpty() && queriesSet.add(q)) {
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
            val annType = ann.optString("type")
            if (annType.isNotEmpty() && annType != "url_citation") continue
            val uri = ann.optString("url").ifBlank { ann.optString("uri") }.trim()
            if (uri.isNotEmpty()) {
                val title = ann.optString("title").trim().ifEmpty { uri }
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
        searchQueries = queriesSet.toList()
    )
}

class GeminiApiClient(
    private val okHttpClient: OkHttpClient,
    private val apiKeyProvider: () -> String = { BuildConfig.GEMINI_API_KEY },
    private val endpointUrl: String = GEMINI_INTERACTIONS_ENDPOINT,
    private val base64Encoder: (ByteArray) -> String = { Base64.encodeToString(it, Base64.NO_WRAP) }
) {
    fun hasApiKey(): Boolean {
        val key = apiKeyProvider().trim()
        return key.isNotEmpty() &&
            key != "MY_GEMINI_API_KEY" &&
            !key.startsWith("YOUR_") &&
            !OpenRouterApiClient.isOpenRouterKey(key)
    }

    suspend fun streamChat(
        modelName: String,
        thinkingLevel: String,
        systemInstruction: String,
        history: List<GeminiChatMessage>,
        promptText: String,
        attachments: List<GeminiInlineMedia>,
        enableWeb: Boolean,
        onUpdate: (GeminiStreamUpdate) -> Unit
    ): GeminiChatResult = withContext(Dispatchers.IO) {
        val apiKey = apiKeyProvider().trim()
        if (!hasApiKey()) {
            throw GeminiApiException(
                message = "GEMINI_API_KEY is not configured in this build. Set GEMINI_API_KEY in GitHub Actions Secrets (or .env for local builds) and rebuild.",
                isTransient = false
            )
        }

        val payload = buildRequestBody(
            modelName = modelName,
            thinkingLevel = thinkingLevel,
            systemInstruction = systemInstruction,
            history = history,
            promptText = promptText,
            attachments = attachments,
            enableWeb = enableWeb,
            base64Encoder = base64Encoder
        )

        val request = Request.Builder()
            .url(endpointUrl)
            .addHeader("x-goog-api-key", apiKey)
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
                    message = "Gemini API returned an empty response body.",
                    isTransient = true
                )

                val accumulator = GeminiSseAccumulator()
                parseSseStream(
                    reader = body.charStream().buffered(),
                    accumulator = accumulator,
                    onEventApplied = {
                        currentCoroutineContext().ensureActive()
                        onUpdate(accumulator.snapshot())
                    }
                )

                return@withContext GeminiChatResult(
                    text = accumulator.textBuffer.toString(),
                    sources = accumulator.sourcesMap.values.toList(),
                    searchQueries = accumulator.queriesSet.toList()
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
                message = "Request to Gemini API timed out.",
                isTransient = true,
                cause = e
            )
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            throw GeminiApiException(
                message = e.message?.takeIf { it.isNotBlank() } ?: "Network error contacting Gemini API.",
                isTransient = true,
                cause = e
            )
        }
    }

    companion object {
        internal fun buildRequestBody(
            modelName: String,
            thinkingLevel: String,
            systemInstruction: String,
            history: List<GeminiChatMessage>,
            promptText: String,
            attachments: List<GeminiInlineMedia>,
            enableWeb: Boolean,
            base64Encoder: (ByteArray) -> String
        ): String {
            val inputSteps = JSONArray()
            history.forEach { msg ->
                if (msg.text.isBlank()) return@forEach
                val stepType = if (msg.role == "user") "user_input" else "model_output"
                inputSteps.put(
                    JSONObject()
                        .put("type", stepType)
                        .put(
                            "content",
                            JSONArray().put(
                                JSONObject()
                                    .put("type", "text")
                                    .put("text", msg.text)
                            )
                        )
                )
            }

            val currentContent = JSONArray()
            attachments.forEach { att ->
                val blockType = if (att.kind == "video") "video" else "image"
                currentContent.put(
                    JSONObject()
                        .put("type", blockType)
                        .put("mime_type", att.mimeType)
                        .put("data", base64Encoder(att.bytes))
                )
            }
            currentContent.put(
                JSONObject()
                    .put("type", "text")
                    .put("text", promptText)
            )
            inputSteps.put(
                JSONObject()
                    .put("type", "user_input")
                    .put("content", currentContent)
            )

            val root = JSONObject()
                .put("model", modelName)
                .put("system_instruction", systemInstruction)
                .put("input", inputSteps)
                .put("store", false)
                .put("stream", true)
                .put(
                    "generation_config",
                    JSONObject().put("thinking_level", thinkingLevel)
                )

            if (enableWeb) {
                root.put(
                    "tools",
                    JSONArray()
                        .put(JSONObject().put("type", "google_search"))
                        .put(JSONObject().put("type", "url_context"))
                )
            }

            return root.toString()
        }

        internal suspend fun parseSseStream(
            reader: BufferedReader,
            accumulator: GeminiSseAccumulator,
            onEventApplied: suspend () -> Unit
        ) {
            var currentEvent: String? = null
            val dataLines = mutableListOf<String>()

            suspend fun dispatchIfPresent() {
                if (dataLines.isNotEmpty()) {
                    val data = dataLines.joinToString("\n")
                    val changed = accumulator.applyEvent(currentEvent, data)
                    currentEvent = null
                    dataLines.clear()
                    if (changed) {
                        onEventApplied()
                    }
                } else {
                    currentEvent = null
                }
            }

            while (true) {
                val line = reader.readLine() ?: break
                when {
                    line.isEmpty() -> dispatchIfPresent()
                    line.startsWith(":") -> Unit // SSE comment / keep-alive
                    line.startsWith("event:") -> currentEvent = line.substringAfter("event:").trim()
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
                    "Gemini API key was rejected (HTTP $code). Verify GEMINI_API_KEY in GitHub Actions Secrets and rebuild."
                }
                429 -> parsedMessage.ifBlank {
                    "Gemini API rate limit or quota exceeded (HTTP 429). Please wait a moment and try again."
                }
                else -> parsedMessage.ifBlank { "Gemini API request failed (HTTP $code)." }
            }
        }

        internal fun isTransientStatus(code: Int?, message: String): Boolean {
            if (code != null) {
                if (code in NON_TRANSIENT_STATUS_CODES) return false
                if (code in TRANSIENT_STATUS_CODES) return true
            }
            val lower = message.lowercase()
            return listOf(
                "unavailable",
                "overloaded",
                "high demand",
                "resource exhausted",
                "resource_exhausted",
                "quota",
                "rate limit",
                "too many requests",
                "deadline exceeded",
                "timed out"
            ).any { it in lower }
        }
    }
}
