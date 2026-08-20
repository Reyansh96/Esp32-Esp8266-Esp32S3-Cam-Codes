package com.studywithai.app.data.nim

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Wire format for NVIDIA NIM, which speaks the OpenAI chat-completions dialect. */

@Serializable
data class NimMessage(
    val role: String,
    val content: String
) {
    companion object {
        fun system(text: String) = NimMessage("system", text)
        fun user(text: String) = NimMessage("user", text)
        fun assistant(text: String) = NimMessage("assistant", text)
    }
}

@Serializable
data class ChatRequest(
    val model: String,
    val messages: List<NimMessage>,
    val temperature: Double = 0.2,
    @SerialName("top_p") val topP: Double = 0.9,
    @SerialName("max_tokens") val maxTokens: Int = 2048,
    val stream: Boolean = false
)

@Serializable
data class ChatResponse(
    val id: String = "",
    val model: String = "",
    val choices: List<Choice> = emptyList(),
    val usage: Usage? = null
) {
    fun text(): String = choices.firstOrNull()?.message?.content.orEmpty()
}

@Serializable
data class Choice(
    val index: Int = 0,
    val message: NimMessage? = null,
    val delta: Delta? = null,
    @SerialName("finish_reason") val finishReason: String? = null
)

/**
 * Streaming chunks are *not* messages: after the first chunk NIM omits `role`, and
 * `content` is null on the final chunk. Decoding those into [NimMessage] would fail.
 */
@Serializable
data class Delta(
    val role: String? = null,
    val content: String? = null
)

@Serializable
data class Usage(
    @SerialName("prompt_tokens") val promptTokens: Int = 0,
    @SerialName("completion_tokens") val completionTokens: Int = 0,
    @SerialName("total_tokens") val totalTokens: Int = 0
)

@Serializable
data class EmbeddingRequest(
    val input: List<String>,
    val model: String,
    /** NIM's retrieval models need to know whether the text is a query or a passage. */
    @SerialName("input_type") val inputType: String = "passage",
    @SerialName("encoding_format") val encodingFormat: String = "float",
    val truncate: String = "END"
)

@Serializable
data class EmbeddingResponse(
    val data: List<EmbeddingData> = emptyList()
)

@Serializable
data class EmbeddingData(
    val index: Int = 0,
    val embedding: List<Float> = emptyList()
)

@Serializable
data class ModelList(
    val data: List<ModelInfo> = emptyList()
)

@Serializable
data class ModelInfo(
    val id: String = "",
    @SerialName("owned_by") val ownedBy: String = ""
)

/** Thrown for any non-2xx NIM response, carrying enough detail to show the user. */
class NimException(
    val code: Int,
    override val message: String
) : Exception(message) {

    /** A message worth putting in front of a student, not a stack trace. */
    fun userMessage(): String = when (code) {
        401, 403 -> "NVIDIA rejected the API key. Check it in Settings."
        404 -> "That model isn't available to your NVIDIA account. Pick another one in Settings."
        429 -> "NVIDIA is rate-limiting the key. Wait a moment and try again."
        in 500..599 -> "NVIDIA NIM is having trouble right now. Try again shortly."
        NO_KEY -> "Add your NVIDIA NIM API key in Settings to use the AI features."
        OFFLINE -> "No internet connection. Importing and taking tests still work offline."
        else -> message
    }

    companion object {
        const val NO_KEY = -1
        const val OFFLINE = -2
    }
}
