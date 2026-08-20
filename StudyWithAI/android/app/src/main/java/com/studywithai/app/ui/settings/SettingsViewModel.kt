package com.studywithai.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.studywithai.app.AppContainer
import com.studywithai.app.data.nim.NimException
import com.studywithai.app.data.settings.NimConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Result of the "Test connection" button. */
sealed interface ConnectionTest {
    data object Idle : ConnectionTest
    data object Running : ConnectionTest
    data class Ok(val message: String) : ConnectionTest
    data class Failed(val message: String) : ConnectionTest
}

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    val config: StateFlow<NimConfig> =
        container.settings.config.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NimConfig())

    private val _test = MutableStateFlow<ConnectionTest>(ConnectionTest.Idle)
    val test: StateFlow<ConnectionTest> = _test.asStateFlow()

    private val _availableModels = MutableStateFlow<List<String>>(emptyList())
    val availableModels: StateFlow<List<String>> = _availableModels.asStateFlow()

    fun setApiKey(value: String) = launch { container.settings.setApiKey(value) }
    fun setBaseUrl(value: String) = launch { container.settings.setBaseUrl(value) }
    fun setChatModel(value: String) = launch { container.settings.setChatModel(value) }
    fun setEmbeddingModel(value: String) = launch { container.settings.setEmbeddingModel(value) }
    fun setTemperature(value: Double) = launch { container.settings.setTemperature(value) }
    fun setUseEmbeddings(value: Boolean) = launch { container.settings.setUseEmbeddings(value) }

    fun testConnection() {
        viewModelScope.launch {
            _test.value = ConnectionTest.Running
            _test.value = try {
                ConnectionTest.Ok(container.nim.testConnection())
            } catch (e: NimException) {
                ConnectionTest.Failed(e.userMessage())
            } catch (e: Exception) {
                ConnectionTest.Failed(e.message ?: "Connection failed.")
            }
        }
    }

    /** Pulls the model list the key can actually see, to populate the pickers. */
    fun loadModels() {
        viewModelScope.launch {
            _availableModels.value = runCatching { container.nim.listModels() }.getOrDefault(emptyList())
        }
    }

    fun clearTest() { _test.value = ConnectionTest.Idle }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    companion object {
        fun factory(container: AppContainer) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SettingsViewModel(container) as T
        }
    }
}
