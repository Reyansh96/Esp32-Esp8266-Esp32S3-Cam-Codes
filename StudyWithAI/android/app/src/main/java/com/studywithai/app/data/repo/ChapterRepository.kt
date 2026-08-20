package com.studywithai.app.data.repo

import android.content.Context
import com.studywithai.app.data.model.Attempt
import com.studywithai.app.data.model.Chapter
import com.studywithai.app.data.model.ChatTurn
import com.studywithai.app.data.model.DiagramSpec
import com.studywithai.app.data.model.MindMapNode
import com.studywithai.app.data.model.Overview
import com.studywithai.app.data.model.Quiz
import com.studywithai.app.data.model.StudyPack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Chapters are documents, not rows — so they are stored as documents.
 *
 *   files/chapters/<id>.json   the imported text (written once)
 *   files/packs/<id>.json      everything the AI made from it (rewritten often)
 *
 * Splitting them means regenerating a mind map never risks the extracted text, and
 * the (large) chapter chunks aren't rewritten every time a chat turn is appended.
 */
class ChapterRepository(
    context: Context,
    private val json: Json
) {

    private val chaptersDir = File(context.filesDir, "chapters").apply { mkdirs() }
    private val packsDir = File(context.filesDir, "packs").apply { mkdirs() }
    private val writeLock = Mutex()

    private val _chapters = MutableStateFlow<List<Chapter>>(emptyList())
    val chapters: StateFlow<List<Chapter>> = _chapters.asStateFlow()

    private val _packs = MutableStateFlow<Map<String, StudyPack>>(emptyMap())
    val packs: StateFlow<Map<String, StudyPack>> = _packs.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        val loadedChapters = chaptersDir.listFiles { f -> f.extension == "json" }
            ?.mapNotNull { file -> file.decode(Chapter.serializer()) }
            ?.sortedByDescending { it.importedAt }
            .orEmpty()

        val loadedPacks = packsDir.listFiles { f -> f.extension == "json" }
            ?.mapNotNull { file -> file.decode(StudyPack.serializer()) }
            ?.associateBy { it.chapterId }
            .orEmpty()

        _chapters.value = loadedChapters
        _packs.value = loadedPacks
    }

    fun chapter(id: String): Chapter? = _chapters.value.firstOrNull { it.id == id }

    fun pack(chapterId: String): StudyPack = _packs.value[chapterId] ?: StudyPack(chapterId)

    // ------------------------------------------------------------ chapters

    suspend fun save(chapter: Chapter) = withContext(Dispatchers.IO) {
        writeLock.withLock {
            File(chaptersDir, "${chapter.id}.json").writeText(
                json.encodeToString(Chapter.serializer(), chapter)
            )
            _chapters.value = (_chapters.value.filterNot { it.id == chapter.id } + chapter)
                .sortedByDescending { it.importedAt }
        }
    }

    suspend fun rename(chapterId: String, title: String, subject: String) {
        chapter(chapterId)?.let { save(it.copy(title = title.trim(), subject = subject.trim())) }
    }

    suspend fun delete(chapterId: String) = withContext(Dispatchers.IO) {
        writeLock.withLock {
            File(chaptersDir, "$chapterId.json").delete()
            File(packsDir, "$chapterId.json").delete()
            _chapters.value = _chapters.value.filterNot { it.id == chapterId }
            _packs.value = _packs.value - chapterId
        }
    }

    // ------------------------------------------------------------ study packs

    private suspend fun mutatePack(chapterId: String, block: (StudyPack) -> StudyPack) =
        withContext(Dispatchers.IO) {
            writeLock.withLock {
                val updated = block(_packs.value[chapterId] ?: StudyPack(chapterId))
                File(packsDir, "$chapterId.json").writeText(
                    json.encodeToString(StudyPack.serializer(), updated)
                )
                _packs.value = _packs.value + (chapterId to updated)
            }
        }

    suspend fun putOverview(chapterId: String, overview: Overview) =
        mutatePack(chapterId) { it.copy(overview = overview) }

    suspend fun putMindMap(chapterId: String, mindMap: MindMapNode) =
        mutatePack(chapterId) { it.copy(mindMap = mindMap) }

    suspend fun putDiagrams(chapterId: String, diagrams: List<DiagramSpec>) =
        mutatePack(chapterId) { it.copy(diagrams = diagrams) }

    /** Newest test first — the student almost always wants the one just generated. */
    suspend fun putQuiz(chapterId: String, quiz: Quiz) =
        mutatePack(chapterId) { pack ->
            pack.copy(quizzes = listOf(quiz) + pack.quizzes.filterNot { it.id == quiz.id })
        }

    suspend fun deleteQuiz(chapterId: String, quizId: String) =
        mutatePack(chapterId) { pack ->
            pack.copy(
                quizzes = pack.quizzes.filterNot { it.id == quizId },
                attempts = pack.attempts.filterNot { it.quizId == quizId }
            )
        }

    suspend fun putAttempt(chapterId: String, attempt: Attempt) =
        mutatePack(chapterId) { pack ->
            pack.copy(attempts = pack.attempts.filterNot { it.id == attempt.id } + attempt)
        }

    suspend fun appendChat(chapterId: String, vararg turns: ChatTurn) =
        mutatePack(chapterId) { it.copy(chat = it.chat + turns) }

    /** Replaces the last assistant turn — used while a streamed reply is still growing. */
    suspend fun replaceLastChat(chapterId: String, turn: ChatTurn) =
        mutatePack(chapterId) { pack ->
            val trimmed = pack.chat.dropLastWhile { !it.isUser }
            pack.copy(chat = trimmed + turn)
        }

    suspend fun clearChat(chapterId: String) = mutatePack(chapterId) { it.copy(chat = emptyList()) }

    // ------------------------------------------------------------ helpers

    private fun <T> File.decode(serializer: kotlinx.serialization.KSerializer<T>): T? =
        runCatching { json.decodeFromString(serializer, readText()) }.getOrNull()
}
