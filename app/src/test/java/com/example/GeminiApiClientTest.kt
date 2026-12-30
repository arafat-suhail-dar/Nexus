package com.example

import com.example.data.remote.GeminiApiClient
import com.example.data.remote.GeminiApiException
import com.example.data.remote.GeminiChatMessage
import com.example.data.remote.GeminiInlineMedia
import com.example.data.remote.GeminiSseAccumulator
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedReader
import java.io.StringReader
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GeminiApiClientTest {

    @Test
    fun hasApiKey_rejectsEmptyAndPlaceholders() {
        val client = OkHttpClient()
        assertFalse(GeminiApiClient(client, apiKeyProvider = { "" }).hasApiKey())
        assertFalse(GeminiApiClient(client, apiKeyProvider = { "   " }).hasApiKey())
        assertFalse(GeminiApiClient(client, apiKeyProvider = { "MY_GEMINI_API_KEY" }).hasApiKey())
        assertFalse(GeminiApiClient(client, apiKeyProvider = { "YOUR_KEY_HERE" }).hasApiKey())
        assertTrue(GeminiApiClient(client, apiKeyProvider = { "AIzaSyExampleRealKey123" }).hasApiKey())
    }

    @Test
    fun buildRequestBody_includesHistoryMediaToolsAndThinkingLevel() {
        val jsonText = GeminiApiClient.buildRequestBody(
            modelName = "gemini-3.5-flash-lite",
            thinkingLevel = "minimal",
            systemInstruction = "You are NEXUS.",
            history = listOf(
                GeminiChatMessage(role = "user", text = "Hello"),
                GeminiChatMessage(role = "model", text = "Hi there!")
            ),
            promptText = "Describe this image",
            attachments = listOf(
                GeminiInlineMedia(kind = "image", mimeType = "image/jpeg", bytes = byteArrayOf(1, 2, 3))
            ),
            enableWeb = true,
            base64Encoder = { Base64.getEncoder().encodeToString(it) }
        )

        val root = JSONObject(jsonText)
        assertEquals("gemini-3.5-flash-lite", root.getString("model"))
        assertEquals("You are NEXUS.", root.getString("system_instruction"))
        assertFalse(root.getBoolean("store"))
        assertTrue(root.getBoolean("stream"))
        assertEquals("minimal", root.getJSONObject("generation_config").getString("thinking_level"))
        assertFalse(root.getJSONObject("generation_config").has("temperature"))

        val tools = root.getJSONArray("tools")
        assertEquals(2, tools.length())
        assertEquals("google_search", tools.getJSONObject(0).getString("type"))
        assertEquals("url_context", tools.getJSONObject(1).getString("type"))

        val input = root.getJSONArray("input")
        assertEquals(3, input.length())
        assertEquals("user_input", input.getJSONObject(0).getString("type"))
        assertEquals("model_output", input.getJSONObject(1).getString("type"))

        val currentContent = input.getJSONObject(2).getJSONArray("content")
        assertEquals(2, currentContent.length())
        assertEquals("image", currentContent.getJSONObject(0).getString("type"))
        assertEquals("image/jpeg", currentContent.getJSONObject(0).getString("mime_type"))
        assertEquals("AQID", currentContent.getJSONObject(0).getString("data"))
        assertEquals("text", currentContent.getJSONObject(1).getString("type"))
        assertEquals("Describe this image", currentContent.getJSONObject(1).getString("text"))
    }

    @Test
    fun buildRequestBody_omitsToolsWhenWebSearchDisabled() {
        val jsonText = GeminiApiClient.buildRequestBody(
            modelName = "gemini-4-hydrogen",
            thinkingLevel = "low",
            systemInstruction = "System",
            history = emptyList(),
            promptText = "2+2",
            attachments = emptyList(),
            enableWeb = false,
            base64Encoder = { "" }
        )
        val root = JSONObject(jsonText)
        assertFalse(root.has("tools"))
        assertEquals("low", root.getJSONObject("generation_config").getString("thinking_level"))
    }

    @Test
    fun parseSseStream_accumulatesTextQueriesAndCitations() = runTest {
        val sse = """
            event: interaction.created
            data: {"event_type":"interaction.created","interaction":{"id":"i1","status":"in_progress"}}

            event: step.delta
            data: {"event_type":"step.delta","delta":{"type":"google_search_call","arguments":{"queries":["android news today"]}}}

            event: step.delta
            data: {"event_type":"step.delta","delta":{"type":"text","text":"Hello "}}

            event: step.delta
            data: {"event_type":"step.delta","delta":{"type":"text","text":"world!"}}

            event: step.delta
            data: {"event_type":"step.delta","delta":{"type":"text_annotation_delta","annotations":[{"type":"url_citation","title":"Example","url":"https://example.com"}]}}

            event: interaction.completed
            data: {"event_type":"interaction.completed","interaction":{"id":"i1","status":"completed"}}

        """.trimIndent()

        val accumulator = GeminiSseAccumulator()
        var updates = 0
        GeminiApiClient.parseSseStream(
            reader = BufferedReader(StringReader(sse)),
            accumulator = accumulator,
            onEventApplied = { updates++ }
        )

        assertEquals(4, updates)
        assertEquals("Hello world!", accumulator.textBuffer.toString())
        assertEquals(listOf("android news today"), accumulator.queriesSet.toList())
        assertEquals(1, accumulator.sourcesMap.size)
        assertEquals("Example", accumulator.sourcesMap["https://example.com"]?.title)
    }

    @Test(expected = GeminiApiException::class)
    fun applyEvent_throwsOnErrorEvent() {
        val accumulator = GeminiSseAccumulator()
        accumulator.applyEvent(
            "error",
            """{"event_type":"error","error":{"code":403,"message":"API key invalid"}}"""
        )
    }

    @Test
    fun isTransientStatus_classifiesRetryableAndFatalErrors() {
        assertTrue(GeminiApiClient.isTransientStatus(429, "Too many requests"))
        assertTrue(GeminiApiClient.isTransientStatus(503, "Unavailable"))
        assertFalse(GeminiApiClient.isTransientStatus(400, "Bad request"))
        assertFalse(GeminiApiClient.isTransientStatus(401, "Unauthorized"))
        assertFalse(GeminiApiClient.isTransientStatus(403, "Forbidden"))
        assertTrue(GeminiApiClient.isTransientStatus(null, "Rate limit exceeded"))
    }
}
