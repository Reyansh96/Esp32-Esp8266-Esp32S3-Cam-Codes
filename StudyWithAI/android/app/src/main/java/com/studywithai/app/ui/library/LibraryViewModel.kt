package com.studywithai.app.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.studywithai.app.AppContainer
import com.studywithai.app.data.model.Chapter
import com.studywithai.app.data.model.StudyPack
import com.studywithai.app.data.nim.NimException
import com.studywithai.app.data.pdf.PdfImporter
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What the import sheet is doing right now. */
sealed interface ImportState {
    data object Idle : ImportState
    data class Reading(val page: Int, val totalPages: Int) : ImportState
    data class Indexing(val done: Int, val total: Int) : ImportState
    data class Failed(val message: String) : ImportState
    data class Done(val chapterId: String, val title: String, val indexed: Boolean) : ImportState
}

data class LibraryUiState(
    val chapters: List<Chapter> = emptyList(),
    val packs: Map<String, StudyPack> = emptyMap(),
    val loading: Boolean = true,
    val apiKeyMissing: Boolean = false
) {
    fun pack(id: String): StudyPack = packs[id] ?: StudyPack(id)
}

class LibraryViewModel(private val container: AppContainer) : ViewModel() {

    private val _import = MutableStateFlow<ImportState>(ImportState.Idle)
    val importState: StateFlow<ImportState> = _import.asStateFlow()

    private val _ui = MutableStateFlow(LibraryUiState())
    val ui: StateFlow<LibraryUiState> = _ui.asStateFlow()

    private var importJob: Job? = null

    init {
        viewModelScope.launch {
            container.chapters.load()
        }
        viewModelScope.launch {
            combine(
                container.chapters.chapters,
                container.chapters.packs,
                container.settings.config
            ) { chapters, packs, config ->
                LibraryUiState(
                    chapters = chapters,
                    packs = packs,
                    loading = false,
                    apiKeyMissing = !config.isConfigured
                )
            }.collect { _ui.value = it }
        }
    }

    /**
     * Import is deliberately two-phased: extraction always succeeds offline, and the
     * embedding pass is best-effort on top. A chapter with no embeddings is still a
     * usable chapter — retrieval just falls back to keyword matching.
     */
    fun import(uri: Uri, title: String? = null) {
        importJob?.cancel()
        importJob = viewModelScope.launch {
            _import.value = ImportState.Reading(0, 0)
            try {
                val chapter = container.pdfImporter.import(uri, title) { page, total ->
                    _import.value = ImportState.Reading(page, total)
                }
                container.chapters.save(chapter)

                val config = container.settings.config.first()

                var indexed = false
                if (config.isConfigured && config.useEmbeddings) {
                    _import.value = ImportState.Indexing(0, chapter.chunks.size)
                    runCatching {
                        val embedded = container.retriever.embedChapter(chapter) { done, total ->
                            _import.value = ImportState.Indexing(done.coerceAtMost(total), total)
                        }
                        container.chapters.save(embedded)
                        indexed = true
                    }
                }

                _import.value = ImportState.Done(chapter.id, chapter.title, indexed)
            } catch (e: PdfImporter.EmptyPdfException) {
                _import.value = ImportState.Failed(e.message.orEmpty())
            } catch (e: NimException) {
                _import.value = ImportState.Failed(e.userMessage())
            } catch (e: Exception) {
                _import.value = ImportState.Failed(e.message ?: "Could not read that PDF.")
            }
        }
    }

    fun cancelImport() {
        importJob?.cancel()
        _import.value = ImportState.Idle
    }

    fun clearImportState() {
        _import.value = ImportState.Idle
    }

    fun delete(chapterId: String) {
        viewModelScope.launch { container.chapters.delete(chapterId) }
    }

    fun rename(chapterId: String, title: String, subject: String) {
        viewModelScope.launch { container.chapters.rename(chapterId, title, subject) }
    }

    companion object {
        fun factory(container: AppContainer) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                LibraryViewModel(container) as T
        }
    }
}
