package com.studywithai.app.ui.chapter

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.studywithai.app.AppContainer
import com.studywithai.app.data.model.Chapter
import com.studywithai.app.data.model.ChatTurn
import com.studywithai.app.data.model.StudyPack
import com.studywithai.app.data.nim.NimException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Which generative jobs are running, so each tab can show its own spinner. */
data class Generating(
    val overview: Boolean = false,
    val mindMap: Boolean = false,
    val diagrams: Boolean = false,
    val quiz: Boolean = false,
    val tutor: Boolean = false
)

data class ChapterUiState(
    val chapter: Chapter? = null,
    val pack: StudyPack = StudyPack(""),
    val generating: Generating = Generating(),
    val apiKeyMissing: Boolean = true,
    val error: String? = null,
    /** The reply currently being streamed, shown live before it's committed. */
    val streamingReply: String? = null,
    val streamingPages: List<Int> = emptyList()
)

class ChapterViewModel(
    private val container: AppContainer,
    private val chapterId: String
) : ViewModel() {

    private val _generating = MutableStateFlow(Generating())
    private val _error = MutableStateFlow<String?>(null)
    private val _streaming = MutableStateFlow<String?>(null)
    private val _streamingPages = MutableStateFlow<List<Int>>(emptyList())

    private var tutorJob: Job? = null

    val ui: StateFlow<ChapterUiState> = combine(
        container.chapters.chapters,
        container.chapters.packs,
        container.settings.config,
        combine(_generating, _error, _streaming, _streamingPages) { gen, err, stream, pages ->
            Quad(gen, err, stream, pages)
        }
    ) { chapters, packs, config, local ->
        ChapterUiState(
            chapter = chapters.firstOrNull { it.id == chapterId },
            pack = packs[chapterId] ?: StudyPack(chapterId),
            generating = local.a,
            apiKeyMissing = !config.isConfigured,
            error = local.b,
            streamingReply = local.c,
            streamingPages = local.d
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChapterUiState())

    fun dismissError() { _error.value = null }

    // ------------------------------------------------------------ generation

    private inline fun launchGenerate(
        crossinline mark: (Generating, Boolean) -> Generating,
        crossinline block: suspend (Chapter) -> Unit
    ) {
        val chapter = container.chapters.chapter(chapterId) ?: return
        viewModelScope.launch {
            _error.value = null
            _generating.value = mark(_generating.value, true)
            try {
                block(chapter)
            } catch (e: NimException) {
                _error.value = e.userMessage()
            } catch (e: Exception) {
                _error.value = e.message ?: "Something went wrong. Try again."
            } finally {
                _generating.value = mark(_generating.value, false)
            }
        }
    }

    fun generateOverview() = launchGenerate({ g, v -> g.copy(overview = v) }) { chapter ->
        container.chapters.putOverview(chapterId, container.ai.generateOverview(chapter))
    }

    fun generateMindMap() = launchGenerate({ g, v -> g.copy(mindMap = v) }) { chapter ->
        container.chapters.putMindMap(chapterId, container.ai.generateMindMap(chapter))
    }

    fun generateDiagrams() = launchGenerate({ g, v -> g.copy(diagrams = v) }) { chapter ->
        container.chapters.putDiagrams(chapterId, container.ai.generateDiagrams(chapter))
    }

    /** Returns the new quiz id via [onReady] so the screen can navigate into it. */
    fun generateQuiz(
        mcq: Int,
        trueFalse: Int,
        short: Int,
        difficulty: String,
        focusTopics: List<String>,
        onReady: (String) -> Unit
    ) = launchGenerate({ g, v -> g.copy(quiz = v) }) { chapter ->
        val quiz = container.ai.generateQuiz(chapter, mcq, trueFalse, short, difficulty, focusTopics)
        container.chapters.putQuiz(chapterId, quiz)
        onReady(quiz.id)
    }

    fun deleteQuiz(quizId: String) {
        viewModelScope.launch { container.chapters.deleteQuiz(chapterId, quizId) }
    }

    // ------------------------------------------------------------ tutor chat

    fun ask(question: String) {
        val chapter = container.chapters.chapter(chapterId) ?: return
        if (question.isBlank()) return
        tutorJob?.cancel()
        tutorJob = viewModelScope.launch {
            _error.value = null
            _generating.value = _generating.value.copy(tutor = true)
            val now = System.currentTimeMillis()
            container.chapters.appendChat(chapterId, ChatTurn("user", question.trim(), now))

            val builder = StringBuilder()
            _streaming.value = ""
            try {
                val history = container.chapters.pack(chapterId).chat
                val flow = container.ai.askTutor(chapter, question, history.dropLast(1)) { pages ->
                    _streamingPages.value = pages
                }
                flow.collect { delta ->
                    builder.append(delta)
                    _streaming.value = builder.toString()
                }
                container.chapters.appendChat(
                    chapterId,
                    ChatTurn("assistant", builder.toString().trim(), System.currentTimeMillis(), _streamingPages.value)
                )
            } catch (e: NimException) {
                _error.value = e.userMessage()
                if (builder.isNotBlank()) {
                    container.chapters.appendChat(
                        chapterId,
                        ChatTurn("assistant", builder.toString().trim(), System.currentTimeMillis(), _streamingPages.value)
                    )
                }
            } catch (e: Exception) {
                _error.value = e.message
            } finally {
                _streaming.value = null
                _streamingPages.value = emptyList()
                _generating.value = _generating.value.copy(tutor = false)
            }
        }
    }

    fun stopTutor() {
        tutorJob?.cancel()
        _streaming.value = null
        _generating.value = _generating.value.copy(tutor = false)
    }

    fun clearChat() {
        viewModelScope.launch { container.chapters.clearChat(chapterId) }
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    companion object {
        fun factory(container: AppContainer, chapterId: String) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ChapterViewModel(container, chapterId) as T
        }
    }
}
