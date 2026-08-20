package com.studywithai.app.ui.quiz

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.studywithai.app.AppContainer
import com.studywithai.app.data.model.Attempt
import com.studywithai.app.data.model.GradedAnswer
import com.studywithai.app.data.model.Question
import com.studywithai.app.data.model.Quiz
import com.studywithai.app.ui.common.Chip
import com.studywithai.app.ui.common.EmptyState
import com.studywithai.app.ui.theme.MarkColors

@Composable
fun ResultScreen(
    container: AppContainer,
    chapterId: String,
    attemptId: String,
    onDone: () -> Unit
) {
    val pack = remember { container.chapters.pack(chapterId) }
    val attempt = remember { pack.attempts.firstOrNull { it.id == attemptId } }
    val quiz = remember(attempt) { attempt?.let { pack.quiz(it.quizId) } }

    if (attempt == null || quiz == null) {
        EmptyState(
            icon = Icons.Default.Cancel,
            title = "Result not found",
            message = "This attempt is no longer available.",
            actionLabel = "Back to chapter",
            onAction = onDone
        )
        return
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { ScoreHeader(attempt, quiz) }
        if (attempt.topicScores.isNotEmpty()) {
            item { TopicBreakdown(attempt) }
        }
        if (attempt.advice.isNotBlank()) {
            item { AdviceCard(attempt.advice) }
        }
        item {
            Text(
                "Question review",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        items(quizItems(quiz, attempt)) { (question, grade) ->
            QuestionReview(question, grade, attempt)
        }
        item {
            Spacer(Modifier.height(8.dp))
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
                Text("Back to chapter")
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

private fun quizItems(quiz: Quiz, attempt: Attempt): List<Pair<Question, GradedAnswer?>> =
    quiz.questions.map { q -> q to attempt.gradeFor(q.id) }

@Composable
private fun ScoreHeader(attempt: Attempt, quiz: Quiz) {
    val percent = attempt.percent ?: 0
    val color = scoreColorFor(percent)
    Card(shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ScoreRing(percent, color)
            Spacer(Modifier.height(16.dp))
            Text(verdict(percent), style = MaterialTheme.typography.headlineSmall, color = color, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "${trimScore(attempt.score)} / ${trimScore(attempt.maxScore)} marks" +
                    if (attempt.durationMinutes > 0) " · ${attempt.durationMinutes} min" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ScoreRing(percent: Int, color: androidx.compose.ui.graphics.Color) {
    val sweep by animateFloatAsState(
        targetValue = percent / 100f,
        animationSpec = tween(900),
        label = "score"
    )
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(140.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 16.dp.toPx()
            drawArc(
                color = track,
                startAngle = -90f, sweepAngle = 360f, useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = -90f, sweepAngle = 360f * sweep, useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Text("$percent%", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TopicBreakdown(attempt: Attempt) {
    Card(shape = RoundedCornerShape(16.dp), elevation = CardDefaults.cardElevation(1.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("How you did by topic", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            attempt.topicScores.entries.sortedBy { it.value }.forEach { (topic, score) ->
                val pct = (score * 100).toInt()
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 5.dp)) {
                    Text(topic, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Box(Modifier.width(120.dp)) {
                        LinearProgressIndicator(
                            progress = { score },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = scoreColorFor(pct)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("$pct%", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(38.dp), textAlign = TextAlign.End)
                }
            }
            val weak = attempt.weakTopics()
            if (weak.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Revisit: ${weak.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MarkColors.wrong
                )
            }
        }
    }
}

@Composable
private fun AdviceCard(advice: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp)) {
            Icon(Icons.Default.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("What to study next", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Spacer(Modifier.height(4.dp))
                Text(advice, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
    }
}

@Composable
private fun QuestionReview(question: Question, grade: GradedAnswer?, attempt: Attempt) {
    val correct = grade?.correct == true
    val partial = grade != null && !correct && grade.score > 0
    val statusColor = when {
        correct -> MarkColors.correct
        partial -> MarkColors.partial
        else -> MarkColors.wrong
    }
    val response = attempt.responseFor(question.id)

    Card(shape = RoundedCornerShape(14.dp), elevation = CardDefaults.cardElevation(1.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    if (correct) Icons.Default.CheckCircle else if (partial) Icons.Default.RadioButtonChecked else Icons.Default.Cancel,
                    contentDescription = null,
                    tint = statusColor
                )
                Spacer(Modifier.width(10.dp))
                Text(question.stem, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    "${trimScore(grade?.score ?: 0.0)}/${question.marks}",
                    style = MaterialTheme.typography.labelLarge,
                    color = statusColor,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(12.dp))

            if (question.options.isNotEmpty()) {
                question.options.forEachIndexed { i, option ->
                    val isCorrect = i == question.correctIndex
                    val isChosen = i == response.selectedIndex
                    if (isCorrect || isChosen) {
                        Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Chip(
                                if (isCorrect) "Correct" else "Your answer",
                                color = if (isCorrect) MarkColors.correctContainer else MarkColors.wrongContainer,
                                contentColor = if (isCorrect) MarkColors.correct else MarkColors.wrong
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(option, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            } else {
                // Short answer: show what they wrote and the reference answer.
                LabeledBlock("Your answer", response.text.ifBlank { "(left blank)" })
                Spacer(Modifier.height(8.dp))
                LabeledBlock("Model answer", question.modelAnswer)
            }

            grade?.feedback?.takeIf { it.isNotBlank() }?.let { feedback ->
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusColor.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        feedback,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            if (grade?.missedPoints?.isNotEmpty() == true) {
                Spacer(Modifier.height(8.dp))
                Text("Missing from your answer:", style = MaterialTheme.typography.labelSmall, color = MarkColors.partial)
                grade.missedPoints.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            }
            if (question.explanation.isNotBlank() && question.options.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(question.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LabeledBlock(label: String, text: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun scoreColorFor(percent: Int) = when {
    percent >= 80 -> MarkColors.correct
    percent >= 50 -> MarkColors.partial
    else -> MarkColors.wrong
}

private fun verdict(percent: Int) = when {
    percent >= 90 -> "Outstanding"
    percent >= 80 -> "Strong grasp"
    percent >= 65 -> "Good progress"
    percent >= 50 -> "Getting there"
    else -> "Keep studying"
}

private fun trimScore(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else "%.1f".format(value)
