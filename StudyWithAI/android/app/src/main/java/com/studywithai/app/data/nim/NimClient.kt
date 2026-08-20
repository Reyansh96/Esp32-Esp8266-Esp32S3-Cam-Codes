package com.studywithai.app.data.nim

import com.studywithai.app.data.settings.NimConfig
import com.studywithai.app.data.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/**
 * The single door to NVIDIA NIM.
 *
 * Nothing above this class knows about HTTP, bearer tokens or SSE — callers get
 * strings and floats back, or a [NimException] they can show the user.
 */
class NimClient(
    private val settings: SettingsRepository,
    private val json: Json
) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)   // long chapters take a while to reason over
        .writeTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    // ------------------------------------------------------------ chat

    /** One-shot completion. [temperature] overrides the configured default when set. */
    suspend fun chat(
        messages: List<NimMessage>,
        temperature: Double? = null,
        maxTokens: Int = 3000
    ): String = withContext(Dispatchers.IO) {
        val cfg = requireConfig()
        val body = ChatRequest(
            model = cfg.chatModel,
            messages = messages,
            temperature = temperature ?: cfg.temperature,
            maxTokens = maxTokens,
            stream = false
        )
        val response = post("${cfg.baseUrl}/chat/completions", json.encodeToString(ChatRequest.serializer(), body), cfg.apiKey)
        val parsed = json.decodeFromString(ChatResponse.serializer(), response)
        parsed.text().ifBlank {
            throw NimException(0, "The model returned an empty response. Try again or lower the chapter size.")
        }
    }

    /**
     * Streaming completion — emits incremental text deltas so the tutor can type
     * its answer out instead of making the student stare at a spinner.
     */
    fun chatStream(
        messages: List<NimMessage>,
        temperature: Double? = null,
        maxTokens: Int = 3000
    ): Flow<String> = callbackFlow {
        val cfg = requireConfig()
        val payload = ChatRequest(
            model = cfg.chatModel,
            messages = messages,
            temperature = temperature ?: cfg.temperature,
            maxTokens = maxTokens,
            stream = true
        )
        val request = Request.Builder()
            .url("${cfg.baseUrl}/chat/completions")
            .addHeader("Authorization", "Bearer ${cfg.apiKey}")
            .addHeader("Accept", "text/event-stream")
            .post(json.encodeToString(ChatRequest.serializer(), payload).toRequestBody(jsonMedia))
            .build()

        val call = http.newCall(request)
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                close(e.toNimException())
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { res ->
                    val source = res.body?.source()
                    if (!res.isSuccessful || source == null) {
                        close(NimException(res.code, res.body?.string().orEmpty().errorDetail(res.code)))
                        return
                    }
                    try {
                        while (!source.exhausted()) {
                            val line = source.readUtf8Line() ?: break
                            if (!line.startsWith("data:")) continue
                            val data = line.removePrefix("data:").trim()
                            if (data.isEmpty() || data == "[DONE]") continue
                            val delta = runCatching {
                                json.decodeFromString(ChatResponse.serializer(), data)
                                    .choices.firstOrNull()?.delta?.content
                            }.getOrNull()
                            if (!delta.isNullOrEmpty()) trySend(delta)
                        }
                        close()
                    } catch (e: IOException) {
                        close(e.toNimException())
                    }
                }
            }
        })

        awaitClose { call.cancel() }
    }.flowOn(Dispatchers.IO)

    // ------------------------------------------------------------ embeddings

    /**
     * Embeds a batch of texts. [inputType] must be `passage` when indexing chapter
     * chunks and `query` when embedding the student's question — NIM's retrieval
     * models are asymmetric and give noticeably worse hits if this is wrong.
     */
    suspend fun embed(
        texts: List<String>,
        inputType: String = "passage"
    ): List<List<Float>> = withContext(Dispatchers.IO) {
        if (texts.isEmpty()) return@withContext emptyList()
        val cfg = requireConfig()
        val body = EmbeddingRequest(
            input = texts,
            model = cfg.embeddingModel,
            inputType = inputType
        )
        val response = post("${cfg.baseUrl}/embeddings", json.encodeToString(EmbeddingRequest.serializer(), body), cfg.apiKey)
        json.decodeFromString(EmbeddingResponse.serializer(), response)
            .data.sortedBy { it.index }.map { it.embedding }
    }

    // ------------------------------------------------------------ diagnostics

    /** Used by Settings' "Test connection" button. Returns a short human summary. */
    suspend fun testConnection(): String = withContext(Dispatchers.IO) {
        val cfg = requireConfig()
        val reply = chat(
            listOf(
                NimMessage.system("You are a connectivity check. Reply with exactly: OK"),
                NimMessage.user("ping")
            ),
            temperature = 0.0,
            maxTokens = 16
        )
        "Connected to ${cfg.chatModel} — replied \"${reply.trim().take(40)}\""
    }

    suspend fun listModels(): List<String> = withContext(Dispatchers.IO) {
        val cfg = requireConfig()
        val request = Request.Builder()
            .url("${cfg.baseUrl}/models")
            .addHeader("Authorization", "Bearer ${cfg.apiKey}")
            .get()
            .build()
        val raw = execute(request)
        json.decodeFromString(ModelList.serializer(), raw).data.map { it.id }.sorted()
    }

    // ------------------------------------------------------------ plumbing

    private suspend fun requireConfig(): NimConfig {
        val cfg = settings.config.first()
        if (cfg.apiKey.isBlank()) {
            throw NimException(NimException.NO_KEY, "No NVIDIA NIM API key configured.")
        }
        return cfg
    }

    private fun post(url: String, body: String, apiKey: String): String {
        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Accept", "application/json")
            .post(body.toRequestBody(jsonMedia))
            .build()
        return execute(request)
    }

    private fun execute(request: Request): String {
        try {
            http.newCall(request).execute().use { response ->
                val payload = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw NimException(response.code, payload.errorDetail(response.code))
                }
                return payload
            }
        } catch (e: IOException) {
            throw e.toNimException()
        }
    }

    /** Pull NIM's `{"detail": "..."}` / `{"error": {"message": "..."}}` out of an error body. */
    private fun String.errorDetail(code: Int): String {
        val fallback = "NVIDIA NIM returned HTTP $code."
        if (isBlank()) return fallback
        val detail = Regex("\"(?:message|detail|title)\"\\s*:\\s*\"([^\"]{0,400})\"")
            .find(this)?.groupValues?.get(1)
        return detail ?: take(300).ifBlank { fallback }
    }

    private fun IOException.toNimException(): NimException =
        if (this is UnknownHostException) {
            NimException(NimException.OFFLINE, "No internet connection.")
        } else {
            NimException(NimException.OFFLINE, message ?: "Network error talking to NVIDIA NIM.")
        }
}
