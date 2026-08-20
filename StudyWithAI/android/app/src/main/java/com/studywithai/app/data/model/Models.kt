package com.studywithai.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Everything the app knows about a chapter is one of these two documents:
 *
 *  - [Chapter]   the imported PDF: its text, split into retrievable chunks. Never regenerated.
 *  - [StudyPack] everything the AI produced from that chapter. Freely regenerated.
 *
 * Both are stored as JSON files in app-private storage, keyed by [Chapter.id].
 */

@Serializable
data class Chapter(
    val id: String,
    val title: String,
    val subject: String = "",
    val sourceFileName: String,
    val pageCount: Int,
    val wordCount: Int,
    val importedAt: Long,
    val chunks: List<Chunk> = emptyList()
) {
    /** Full chapter text, used when the chapter is small enough to send whole. */
    fun fullText(): String = chunks.joinToString("\n\n") { it.text }

    val isEmbedded: Boolean get() = chunks.isNotEmpty() && chunks.all { it.embedding != null }
}

@Serializable
data class Chunk(
    val index: Int,
    /** 1-based page the chunk starts on, so the tutor can cite "page 7". */
    val page: Int,
    val text: String,
    val embedding: List<Float>? = null
)

@Serializable
data class StudyPack(
    val chapterId: String,
    val overview: Overview? = null,
    val mindMap: MindMapNode? = null,
    val diagrams: List<DiagramSpec> = emptyList(),
    val quizzes: List<Quiz> = emptyList(),
    val attempts: List<Attempt> = emptyList(),
    val chat: List<ChatTurn> = emptyList()
) {
    val bestScorePercent: Int?
        get() = attempts.mapNotNull { it.percent }.maxOrNull()

    val lastAttempt: Attempt? get() = attempts.maxByOrNull { it.finishedAt }

    fun quiz(id: String): Quiz? = quizzes.firstOrNull { it.id == id }

    fun attemptsFor(quizId: String): List<Attempt> = attempts.filter { it.quizId == quizId }
}

// ---------------------------------------------------------------- overview

@Serializable
data class Overview(
    val summary: String = "",
    val objectives: List<String> = emptyList(),
    val keyPoints: List<String> = emptyList(),
    val keyTerms: List<KeyTerm> = emptyList(),
    val difficulty: String = "",
    val estimatedMinutes: Int = 0
)

@Serializable
data class KeyTerm(
    val term: String = "",
    val definition: String = ""
)

// ---------------------------------------------------------------- mock tests

@Serializable
enum class QuestionType {
    @SerialName("mcq") MCQ,
    @SerialName("true_false") TRUE_FALSE,
    @SerialName("short") SHORT_ANSWER
}

@Serializable
data class Question(
    val id: String,
    val type: QuestionType = QuestionType.MCQ,
    val stem: String = "",
    val options: List<String> = emptyList(),
    /** Index into [options]. -1 for short answers. */
    val correctIndex: Int = -1,
    /** Reference answer used to grade short answers and to show in review. */
    val modelAnswer: String = "",
    val explanation: String = "",
    /** Section/idea this question tests — drives weak-topic analysis. */
    val topic: String = "",
    val difficulty: String = "medium",
    val marks: Int = 1
) {
    val isObjective: Boolean get() = type != QuestionType.SHORT_ANSWER
}

@Serializable
data class Quiz(
    val id: String,
    val chapterId: String,
    val title: String = "Mock test",
    val createdAt: Long = 0L,
    val minutes: Int = 0,
    val questions: List<Question> = emptyList()
) {
    val totalMarks: Int get() = questions.sumOf { it.marks }
}

@Serializable
data class Response(
    val questionId: String,
    /** Chosen option index for objective questions, -1 if unanswered. */
    val selectedIndex: Int = -1,
    /** Typed answer for short-answer questions. */
    val text: String = "",
    val flagged: Boolean = false
) {
    val isAnswered: Boolean get() = selectedIndex >= 0 || text.isNotBlank()
}

@Serializable
data class GradedAnswer(
    val questionId: String,
    val score: Double = 0.0,
    val maxScore: Double = 1.0,
    val correct: Boolean = false,
    val feedback: String = "",
    val missedPoints: List<String> = emptyList()
)

@Serializable
data class Attempt(
    val id: String,
    val quizId: String,
    val chapterId: String,
    val startedAt: Long = 0L,
    val finishedAt: Long = 0L,
    val responses: List<Response> = emptyList(),
    val graded: List<GradedAnswer> = emptyList(),
    /** topic -> fraction of marks earned, 0f..1f */
    val topicScores: Map<String, Float> = emptyMap(),
    val advice: String = ""
) {
    val score: Double get() = graded.sumOf { it.score }
    val maxScore: Double get() = graded.sumOf { it.maxScore }
    val percent: Int? get() = if (maxScore <= 0.0) null else Math.round(score / maxScore * 100).toInt()
    val durationMinutes: Int get() = (((finishedAt - startedAt) / 60_000L).toInt()).coerceAtLeast(0)

    fun weakTopics(threshold: Float = 0.6f): List<String> =
        topicScores.filterValues { it < threshold }.keys.sorted()

    fun gradeFor(questionId: String): GradedAnswer? = graded.firstOrNull { it.questionId == questionId }
    fun responseFor(questionId: String): Response? = responses.firstOrNull { it.questionId == questionId }
}

// ---------------------------------------------------------------- visual aids

@Serializable
data class MindMapNode(
    val label: String = "",
    val note: String = "",
    val children: List<MindMapNode> = emptyList()
) {
    fun countNodes(): Int = 1 + children.sumOf { it.countNodes() }
    fun depth(): Int = 1 + (children.maxOfOrNull { it.depth() } ?: 0)
}

@Serializable
enum class DiagramType {
    @SerialName("flow") FLOW,
    @SerialName("cycle") CYCLE,
    @SerialName("hierarchy") HIERARCHY,
    @SerialName("comparison") COMPARISON,
    @SerialName("timeline") TIMELINE
}

@Serializable
data class DiagramNode(
    val id: String = "",
    val label: String = "",
    val detail: String = "",
    /** COMPARISON only: which side of the comparison this node belongs to. */
    val group: String = ""
)

@Serializable
data class DiagramEdge(
    val from: String = "",
    val to: String = "",
    val label: String = ""
)

@Serializable
data class DiagramSpec(
    val id: String = "",
    val type: DiagramType = DiagramType.FLOW,
    val title: String = "",
    val caption: String = "",
    val nodes: List<DiagramNode> = emptyList(),
    val edges: List<DiagramEdge> = emptyList()
)

// ---------------------------------------------------------------- tutor chat

@Serializable
data class ChatTurn(
    val role: String,
    val content: String,
    val at: Long = 0L,
    /** Pages the answer was grounded in, shown as chips under the reply. */
    val citedPages: List<Int> = emptyList()
) {
    val isUser: Boolean get() = role == "user"
}
