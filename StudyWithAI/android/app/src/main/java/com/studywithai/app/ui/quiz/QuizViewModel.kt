package com.studywithai.app.ui.quiz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.studywithai.app.AppContainer
import com.studywithai.app.data.model.Chapter
import com.studywithai.app.data.model.Quiz
import com.studywithai.app.data.model.Response
import com.studywithai.app.data.nim.NimException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class QuizUiState(
    val loading: Boolean = true,
    val quiz: Quiz? = null,
    val chapter: Chapter? = null,
    val responses: Map<String, Response> = emptyMap(),
    val startedAt: Long = System.currentTimeMillis(),
    val submitting: Boolean = false,
    val error: String? = null
) {
    val answeredCount: Int get() = responses.values.count { it.isAnswered }
    fun responseFor(questionId: String): Response =
        responses[questionId] ?: Response(questionId)
}

class QuizViewModel(
    private val container: AppContainer,
    private val chapterId: String,
    private val quizId: String
) : ViewModel() {

    private val _ui = MutableStateFlow(QuizUiState())
    val ui: StateFlow<QuizUiState> = _ui.asStateFlow()

    init {
        val chapter = container.chapters.chapter(chapterId)
        val quiz = container.chapters.pack(chapterId).quiz(quizId)
        _ui.value = QuizUiState(loading = false, quiz = quiz, chapter = chapter)
    }

    fun select(questionId: String, index: Int) = update(questionId) { it.copy(selectedIndex = index) }

    fun answer(questionId: String, text: String) = update(questionId) { it.copy(text = text) }

    fun toggleFlag(questionId: String) = update(questionId) { it.copy(flagged = !it.flagged) }

    private fun update(questionId: String, block: (Response) -> Response) {
        val current = _ui.value.responses[questionId] ?: Response(questionId)
        _ui.value = _ui.value.copy(
            responses = _ui.value.responses + (questionId to block(current))
        )
    }

    /** Grades the attempt and reports the persisted attempt id, or an error. */
    fun submit(onGraded: (String) -> Unit) {
        val quiz = _ui.value.quiz ?: return
        val chapter = _ui.value.chapter ?: return
        viewModelScope.launch {
            _ui.value = _ui.value.copy(submitting = true, error = null)
            try {
                val responses = quiz.questions.map { _ui.value.responseFor(it.id) }
                val attempt = container.ai.grade(chapter, quiz, responses)
                    .copy(startedAt = _ui.value.startedAt, finishedAt = System.currentTimeMillis())
                container.chapters.putAttempt(chapterId, attempt)
                onGraded(attempt.id)
            } catch (e: NimException) {
                _ui.value = _ui.value.copy(submitting = false, error = e.userMessage())
            } catch (e: Exception) {
                _ui.value = _ui.value.copy(submitting = false, error = e.message ?: "Couldn't grade the test.")
            }
        }
    }

    fun dismissError() { _ui.value = _ui.value.copy(error = null) }

    companion object {
        fun factory(container: AppContainer, chapterId: String, quizId: String) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    QuizViewModel(container, chapterId, quizId) as T
            }
    }
}
