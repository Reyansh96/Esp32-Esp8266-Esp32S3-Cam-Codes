package com.studywithai.app.domain

import com.studywithai.app.data.model.Attempt
import com.studywithai.app.data.model.Chapter
import com.studywithai.app.data.model.ChatTurn
import com.studywithai.app.data.model.DiagramSpec
import com.studywithai.app.data.model.GradedAnswer
import com.studywithai.app.data.model.MindMapNode
import com.studywithai.app.data.model.Overview
import com.studywithai.app.data.model.Question
import com.studywithai.app.data.model.QuestionType
import com.studywithai.app.data.model.Quiz
import com.studywithai.app.data.model.Response
import com.studywithai.app.data.nim.NimClient
import com.studywithai.app.data.nim.NimMessage
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Turns a chapter into study material.
 *
 * Every method here is: build a grounded prompt → ask NIM → parse strict JSON →
 * hand back a domain object the UI can render. Errors surface as [NimException] or
 * [JsonExtract.MalformedJsonException]; nothing swallows them silently.
 */
class StudyAiService(
    private val nim: NimClient,
    private val retriever: Retriever,
    private val json: Json
) {

    // ------------------------------------------------------------ overview

    suspend fun generateOverview(chapter: Chapter): Overview {
        val text = retriever.evenSpread(chapter)
        val raw = nim.chat(
            listOf(
                NimMessage.system(Prompts.systemFor(chapter.title)),
                NimMessage.user(Prompts.overview(text))
            ),
            temperature = 0.3,
            maxTokens = 1800
        )
        return decode(raw, Overview.serializer())
    }

    // ------------------------------------------------------------ mock tests

    suspend fun generateQuiz(
        chapter: Chapter,
        mcqCount: Int = 6,
        trueFalseCount: Int = 2,
        shortCount: Int = 2,
        difficulty: String = "moderate",
        focusTopics: List<String> = emptyList()
    ): Quiz {
        // Questions must span the chapter, so a focused test still samples widely.
        val text = if (focusTopics.isEmpty()) {
            retriever.evenSpread(chapter)
        } else {
            val focused = retriever.retrieve(chapter, focusTopics.joinToString(", "), topK = 6)
            retriever.asExcerpts(focused).take(9_000) + "\n\n[…]\n\n" +
                retriever.evenSpread(chapter, budgetChars = 6_000)
        }

        val questionCount = mcqCount + trueFalseCount + shortCount
        val raw = nim.chat(
            listOf(
                NimMessage.system(Prompts.systemFor(chapter.title)),
                NimMessage.user(
                    Prompts.quiz(text, mcqCount, trueFalseCount, shortCount, difficulty, focusTopics)
                )
            ),
            temperature = 0.5,   // some variety, or every regenerated test is the same test
            maxTokens = (questionCount * 320).coerceIn(1500, 6000)
        )

        val parsed = decode(raw, RawQuiz.serializer())
        val questions = parsed.questions
            .filter { it.stem.isNotBlank() }
            .map { it.toQuestion() }
            .filter { it.isUsable() }

        if (questions.isEmpty()) throw JsonExtract.MalformedJsonException(raw)

        return Quiz(
            id = UUID.randomUUID().toString(),
            chapterId = chapter.id,
            title = parsed.title.ifBlank { "Mock test — ${chapter.title}" },
            createdAt = System.currentTimeMillis(),
            minutes = parsed.minutes.takeIf { it in 1..180 } ?: estimateMinutes(questions),
            questions = questions
        )
    }

    /**
     * Grades an attempt. Objective questions are marked on-device (instant, free,
     * and never wrong); short answers go to the model, which is the only part that
     * needs judgement. If that call fails the objective marks still stand.
     */
    suspend fun grade(chapter: Chapter, quiz: Quiz, responses: List<Response>): Attempt {
        val objective = quiz.questions.filter { it.isObjective }.map { question ->
            val response = responses.firstOrNull { it.questionId == question.id }
            val correct = response != null && response.selectedIndex == question.correctIndex
            GradedAnswer(
                questionId = question.id,
                score = if (correct) question.marks.toDouble() else 0.0,
                maxScore = question.marks.toDouble(),
                correct = correct,
                feedback = when {
                    correct -> "Correct."
                    response?.isAnswered != true -> "Not answered. ${question.explanation}"
                    else -> question.explanation.ifBlank {
                        "The correct answer is \"${question.options.getOrNull(question.correctIndex).orEmpty()}\"."
                    }
                }
            )
        }

        val shortQuestions = quiz.questions.filterNot { it.isObjective }
        val shortGrades = if (shortQuestions.isEmpty()) emptyList() else {
            runCatching { gradeShortAnswers(chapter, shortQuestions, responses) }
                .getOrElse { error ->
                    // Never lose the objective score because the AI marker was unreachable.
                    shortQuestions.map { question ->
                        GradedAnswer(
                            questionId = question.id,
                            score = 0.0,
                            maxScore = question.marks.toDouble(),
                            correct = false,
                            feedback = "Couldn't mark this automatically (${error.message}). " +
                                "Compare your answer with: ${question.modelAnswer}"
                        )
                    }
                }
        }

        val graded = (objective + shortGrades).sortedBy { g ->
            quiz.questions.indexOfFirst { it.id == g.questionId }
        }
        val topicScores = topicScores(quiz.questions, graded)

        val attempt = Attempt(
            id = UUID.randomUUID().toString(),
            quizId = quiz.id,
            chapterId = chapter.id,
            responses = responses,
            graded = graded,
            topicScores = topicScores
        )

        val advice = runCatching {
            nim.chat(
                listOf(
                    NimMessage.system("You are a supportive tutor. Reply in plain text only."),
                    NimMessage.user(Prompts.studyAdvice(attempt.percent ?: 0, topicScores))
                ),
                temperature = 0.6,
                maxTokens = 400
            ).trim()
        }.getOrDefault("")

        return attempt.copy(advice = advice)
    }

    private suspend fun gradeShortAnswers(
        chapter: Chapter,
        questions: List<Question>,
        responses: List<Response>
    ): List<GradedAnswer> {
        val query = questions.joinToString(" ") { it.stem }
        val excerpt = retriever.asExcerpts(retriever.retrieve(chapter, query, topK = 4))
        val raw = nim.chat(
            listOf(
                NimMessage.system(Prompts.systemFor(chapter.title)),
                NimMessage.user(Prompts.grade(questions, responses, excerpt))
            ),
            temperature = 0.1,   // marking should be as reproducible as we can make it
            maxTokens = 1600
        )
        val grades = decode(raw, RawGrades.serializer()).grades

        // Trust the marks, not the model's arithmetic: clamp to the question's own maximum.
        return questions.map { question ->
            val max = question.marks.toDouble()
            val g = grades.firstOrNull { it.questionId == question.id }
            GradedAnswer(
                questionId = question.id,
                score = (g?.score ?: 0.0).coerceIn(0.0, max),
                maxScore = max,
                correct = g?.correct ?: false,
                feedback = g?.feedback.orEmpty().ifBlank { "Compare with: ${question.modelAnswer}" },
                missedPoints = g?.missedPoints.orEmpty()
            )
        }
    }

    private fun topicScores(questions: List<Question>, graded: List<GradedAnswer>): Map<String, Float> =
        questions.groupBy { it.topic.ifBlank { "General" } }
            .mapValues { (_, qs) ->
                val earned = qs.sumOf { q -> graded.firstOrNull { it.questionId == q.id }?.score ?: 0.0 }
                val possible = qs.sumOf { it.marks.toDouble() }
                if (possible <= 0.0) 0f else (earned / possible).toFloat()
            }

    private fun estimateMinutes(questions: List<Question>): Int =
        questions.sumOf { if (it.isObjective) 1 else 4 }.coerceAtLeast(5)

    // ------------------------------------------------------------ visual aids

    suspend fun generateMindMap(chapter: Chapter): MindMapNode {
        val raw = nim.chat(
            listOf(
                NimMessage.system(Prompts.systemFor(chapter.title)),
                NimMessage.user(Prompts.mindMap(retriever.evenSpread(chapter)))
            ),
            temperature = 0.4,
            maxTokens = 2200
        )
        val node = decode(raw, MindMapNode.serializer())
        return if (node.label.isBlank()) node.copy(label = chapter.title) else node
    }

    suspend fun generateDiagrams(chapter: Chapter, count: Int = 3): List<DiagramSpec> {
        val raw = nim.chat(
            listOf(
                NimMessage.system(Prompts.systemFor(chapter.title)),
                NimMessage.user(Prompts.diagrams(retriever.evenSpread(chapter), count))
            ),
            temperature = 0.4,
            maxTokens = 2600
        )
        return decode(raw, RawDiagrams.serializer()).diagrams
            .filter { it.nodes.size >= 2 }
            .map { spec ->
                spec.copy(
                    id = spec.id.ifBlank { UUID.randomUUID().toString() },
                    // Drop edges pointing at nodes the model never defined.
                    edges = spec.edges.filter { edge ->
                        spec.nodes.any { it.id == edge.from } && spec.nodes.any { it.id == edge.to }
                    }
                )
            }
    }

    // ------------------------------------------------------------ tutor chat

    /** Streams the tutor's reply. The pages used are reported first via [onPages]. */
    suspend fun askTutor(
        chapter: Chapter,
        question: String,
        history: List<ChatTurn>,
        onPages: (List<Int>) -> Unit
    ): Flow<String> {
        val chunks = retriever.retrieve(chapter, question, topK = 5)
        onPages(chunks.map { it.page }.distinct().sorted())

        val messages = buildList {
            add(NimMessage.system(Prompts.tutorSystem(chapter.title)))
            // A short window of history keeps follow-ups ("why?") meaningful without
            // spending the whole budget on old turns.
            history.takeLast(6).forEach { turn ->
                add(if (turn.isUser) NimMessage.user(turn.content) else NimMessage.assistant(turn.content))
            }
            add(NimMessage.user(Prompts.tutorTurn(question, retriever.asExcerpts(chunks))))
        }
        return nim.chatStream(messages, temperature = 0.4, maxTokens = 1200)
    }

    // ------------------------------------------------------------ parsing

    private fun <T> decode(raw: String, serializer: kotlinx.serialization.KSerializer<T>): T =
        try {
            json.decodeFromString(serializer, JsonExtract.extract(raw))
        } catch (e: JsonExtract.MalformedJsonException) {
            throw e
        } catch (e: Exception) {
            throw JsonExtract.MalformedJsonException(raw)
        }

    // Wire shapes: what the model returns, before the app adds ids and defaults.

    @Serializable
    private data class RawQuiz(
        val title: String = "",
        val minutes: Int = 0,
        val questions: List<RawQuestion> = emptyList()
    )

    @Serializable
    private data class RawQuestion(
        val type: String = "mcq",
        val stem: String = "",
        val options: List<String> = emptyList(),
        val correctIndex: Int = -1,
        val modelAnswer: String = "",
        val explanation: String = "",
        val topic: String = "",
        val difficulty: String = "medium",
        val marks: Int = 1
    ) {
        fun toQuestion(): Question {
            val questionType = when (type.lowercase().replace(" ", "_")) {
                "true_false", "truefalse", "tf", "boolean" -> QuestionType.TRUE_FALSE
                "short", "short_answer", "long", "descriptive" -> QuestionType.SHORT_ANSWER
                else -> QuestionType.MCQ
            }
            val resolvedOptions = when {
                questionType == QuestionType.TRUE_FALSE && options.size != 2 -> listOf("True", "False")
                questionType == QuestionType.SHORT_ANSWER -> emptyList()
                else -> options
            }
            return Question(
                id = UUID.randomUUID().toString(),
                type = questionType,
                stem = stem.trim(),
                options = resolvedOptions,
                correctIndex = if (questionType == QuestionType.SHORT_ANSWER) -1 else correctIndex,
                modelAnswer = modelAnswer.trim(),
                explanation = explanation.trim(),
                topic = topic.trim(),
                difficulty = difficulty.trim().ifBlank { "medium" },
                marks = marks.coerceIn(1, 10)
            )
        }
    }

    @Serializable
    private data class RawGrades(val grades: List<RawGrade> = emptyList())

    @Serializable
    private data class RawGrade(
        val questionId: String = "",
        val score: Double = 0.0,
        val maxScore: Double = 1.0,
        val correct: Boolean = false,
        val feedback: String = "",
        val missedPoints: List<String> = emptyList()
    )

    @Serializable
    private data class RawDiagrams(val diagrams: List<DiagramSpec> = emptyList())
}

/** A question the app can actually present and mark. */
private fun Question.isUsable(): Boolean = when (type) {
    QuestionType.SHORT_ANSWER -> modelAnswer.isNotBlank()
    else -> options.size >= 2 && correctIndex in options.indices
}
