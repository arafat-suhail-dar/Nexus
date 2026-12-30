package com.example

import com.example.data.remote.GeminiApiClient
import com.example.data.remote.GeminiApiException
import com.example.data.remote.GeminiChatMessage
import com.example.data.remote.GeminiInlineMedia
import com.example.data.remote.OpenRouterApiClient
import com.example.data.remote.OpenRouterSseAccumulator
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
class OpenRouterApiClientTest {

    @Test
    fun keyDetection_distinguishesOpenRouterFromGemini() {
        assertTrue(OpenRouterApiClient.isOpenRouterKey("sk-or-v1-abc123"))
        assertFalse(OpenRouterApiClient.isOpenRouterKey("AIzaSyExampleKey"))

        val client = OkHttpClient()
        assertFalse(GeminiApiClient(client, apiKeyProvider = { "sk-or-v1-abc123" }).hasApiKey())
        assertTrue(OpenRouterApiClient(client, apiKeyProvider = { "sk-or-v1-abc123" }).hasApiKey())
        assertFalse(OpenRouterApiClient(client, apiKeyProvider = { "MY_OPENROUTER_API_KEY" }).hasApiKey())
    }

    @Test
    fun buildRequestBody_formatsTextHistoryMediaAndWebTool() {
        val body = OpenRouterApiClient.buildRequestBody(
            modelName = "openrouter/free",
            systemInstruction = "Be concise.",
            history = listOf(
                GeminiChatMessage(role = "user", text = "Hi"),
                GeminiChatMessage(role = "model", text = "Hello!")
            ),
            promptText = "What is in this photo?",
            attachments = listOf(
                GeminiInlineMedia(kind = "image", mimeType = "image/png", bytes = byteArrayOf(1, 2, 3))
            ),
            enableWebTool = true,
            base64Encoder = { Base64.getEncoder().encodeToString(it) }
        )

        val root = JSONObject(body)
        assertEquals("openrouter/free", root.getString("model"))
        assertTrue(root.getBoolean("stream"))
        assertEquals("openrouter:web_search", root.getJSONArray("tools").getJSONObject(0).getString("type"))

        val messages = root.getJSONArray("messages")
        assertEquals(4, messages.length())
        assertEquals("system", messages.getJSONObject(0).getString("role"))
        assertEquals("user", messages.getJSONObject(1).getString("role"))
        assertEquals("assistant", messages.getJSONObject(2).getString("role"))

        val parts = messages.getJSONObject(3).getJSONArray("content")
        assertEquals(2, parts.length())
        assertEquals("text", parts.getJSONObject(0).getString("type"))
        assertEquals("image_url", parts.getJSONObject(1).getString("type"))
        assertEquals(
            "data:image/png;base64,AQID",
            parts.getJSONObject(1).getJSONObject("image_url").getString("url")
        )
    }

    @Test
    fun parseSseStream_handlesKeepAlivesDeltasCitationsAndDone() = runTest {
        val sse = """
            : OPENROUTER PROCESSING

            data: {"model":"nvidia/nemotron-3.5-super-vl:free","choices":[{"index":0,"delta":{"role":"assistant","content":"Hello "}}]}

            data: {"choices":[{"index":0,"delta":{"content":"OpenRouter!"}}]}

            data: {"choices":[{"index":0,"delta":{"annotations":[{"type":"url_citation","url_citation":{"title":"OpenRouter Docs","url":"https://openrouter.ai/docs"}}]}}]}

            data: [DONE]

        """.trimIndent()

        val acc = OpenRouterSseAccumulator()
        var updates = 0
        OpenRouterApiClient.parseSseStream(
            reader = BufferedReader(StringReader(sse)),
            accumulator = acc,
            onEventApplied = { updates++ }
        )

        assertEquals(3, updates)
        assertEquals("Hello OpenRouter!", acc.textBuffer.toString())
        assertEquals("nvidia/nemotron-3.5-super-vl:free", acc.activeModel)
        assertEquals("OpenRouter Docs", acc.sourcesMap["https://openrouter.ai/docs"]?.title)
    }

    @Test(expected = GeminiApiException::class)
    fun applyDataLine_throwsOnMidStreamError() {
        OpenRouterSseAccumulator().applyDataLine(
            """{"error":{"code":429,"message":"Rate limit exceeded"}}"""
        )
    }

    @Test
    fun isTransientStatus_handlesCreditsAndRateLimits() {
        assertTrue(OpenRouterApiClient.isTransientStatus(429, "Rate limit"))
        assertTrue(OpenRouterApiClient.isTransientStatus(503, "Unavailable"))
        assertFalse(OpenRouterApiClient.isTransientStatus(401, "Invalid key"))
        assertFalse(OpenRouterApiClient.isTransientStatus(402, "Insufficient credits"))
        assertFalse(OpenRouterApiClient.isTransientStatus(400, "Bad request"))
    }
}
