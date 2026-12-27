package com.jack.agent.network

import com.jack.agent.model.AgentDecisionRequest
import com.jack.agent.model.AgentDecisionResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * HTTPS client communicating with JACK's secure backend proxy.
 * The Gemini API key lives strictly on the backend — NEVER inside the APK.
 */
class JackBackendClient(
    private val baseUrlProvider: () -> String
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun checkHealth(): Result<String> = withContext(Dispatchers.IO) {
        val baseUrl = baseUrlProvider()
        if (!baseUrl.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("Backend URL must use HTTPS."))
        }
        runCatching {
            val request = Request.Builder()
                .url("$baseUrl/api/health")
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Health check returned HTTP ${response.code}")
                }
                response.body?.string().orEmpty()
            }
        }
    }

    suspend fun decideNextStep(
        payload: AgentDecisionRequest
    ): Result<AgentDecisionResponse> = withContext(Dispatchers.IO) {
        val baseUrl = baseUrlProvider()
        if (!baseUrl.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("Backend URL must use HTTPS."))
        }
        runCatching {
            val bodyString = json.encodeToString(AgentDecisionRequest.serializer(), payload)
            val request = Request.Builder()
                .url("$baseUrl/api/agent/decide")
                .post(bodyString.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("Planner HTTP ${response.code}: ${raw.take(180)}")
                }
                json.decodeFromString(AgentDecisionResponse.serializer(), raw)
            }
        }
    }
}
