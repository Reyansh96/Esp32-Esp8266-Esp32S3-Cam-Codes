package com.studywithai.app.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "study_settings")

/**
 * How this build talks to NVIDIA NIM.
 *
 * The key lives in app-private storage. That is fine for a personal build; see
 * PROJECT.md §5 before shipping this to other people.
 */
data class NimConfig(
    val apiKey: String = "",
    val baseUrl: String = DEFAULT_BASE_URL,
    val chatModel: String = DEFAULT_CHAT_MODEL,
    val embeddingModel: String = DEFAULT_EMBEDDING_MODEL,
    val temperature: Double = 0.2,
    val useEmbeddings: Boolean = true
) {
    val isConfigured: Boolean get() = apiKey.isNotBlank()

    companion object {
        const val DEFAULT_BASE_URL = "https://integrate.api.nvidia.com/v1"
        const val DEFAULT_CHAT_MODEL = "meta/llama-3.3-70b-instruct"
        const val DEFAULT_EMBEDDING_MODEL = "nvidia/nv-embedqa-e5-v5"

        /** Models known to be good at the strict-JSON work this app does. */
        val SUGGESTED_CHAT_MODELS = listOf(
            "meta/llama-3.3-70b-instruct",
            "meta/llama-3.1-70b-instruct",
            "meta/llama-3.1-8b-instruct",
            "mistralai/mixtral-8x22b-instruct-v0.1",
            "microsoft/phi-3.5-mini-instruct",
            "nvidia/llama-3.1-nemotron-70b-instruct",
            "qwen/qwen2.5-7b-instruct"
        )

        val SUGGESTED_EMBEDDING_MODELS = listOf(
            "nvidia/nv-embedqa-e5-v5",
            "nvidia/nv-embed-v1",
            "baai/bge-m3"
        )
    }
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val API_KEY = stringPreferencesKey("nim_api_key")
        val BASE_URL = stringPreferencesKey("nim_base_url")
        val CHAT_MODEL = stringPreferencesKey("nim_chat_model")
        val EMBEDDING_MODEL = stringPreferencesKey("nim_embedding_model")
        val TEMPERATURE = doublePreferencesKey("nim_temperature")
        val USE_EMBEDDINGS = booleanPreferencesKey("nim_use_embeddings")
    }

    val config: Flow<NimConfig> = context.dataStore.data.map { prefs ->
        NimConfig(
            apiKey = prefs[Keys.API_KEY].orEmpty(),
            baseUrl = prefs[Keys.BASE_URL]?.takeIf { it.isNotBlank() } ?: NimConfig.DEFAULT_BASE_URL,
            chatModel = prefs[Keys.CHAT_MODEL]?.takeIf { it.isNotBlank() } ?: NimConfig.DEFAULT_CHAT_MODEL,
            embeddingModel = prefs[Keys.EMBEDDING_MODEL]?.takeIf { it.isNotBlank() }
                ?: NimConfig.DEFAULT_EMBEDDING_MODEL,
            temperature = prefs[Keys.TEMPERATURE] ?: 0.2,
            useEmbeddings = prefs[Keys.USE_EMBEDDINGS] ?: true
        )
    }

    suspend fun setApiKey(value: String) = put { it[Keys.API_KEY] = value.trim() }

    suspend fun setBaseUrl(value: String) = put {
        it[Keys.BASE_URL] = value.trim().trimEnd('/').ifBlank { NimConfig.DEFAULT_BASE_URL }
    }

    suspend fun setChatModel(value: String) = put { it[Keys.CHAT_MODEL] = value.trim() }

    suspend fun setEmbeddingModel(value: String) = put { it[Keys.EMBEDDING_MODEL] = value.trim() }

    suspend fun setTemperature(value: Double) = put {
        it[Keys.TEMPERATURE] = value.coerceIn(0.0, 1.0)
    }

    suspend fun setUseEmbeddings(value: Boolean) = put { it[Keys.USE_EMBEDDINGS] = value }

    private suspend fun put(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }
}
