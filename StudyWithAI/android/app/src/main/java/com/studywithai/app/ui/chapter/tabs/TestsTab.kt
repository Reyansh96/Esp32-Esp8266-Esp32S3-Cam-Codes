package com.studywithai.app.ui.chapter.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.studywithai.app.data.model.Attempt
import com.studywithai.app.data.model.Chapter
import com.studywithai.app.data.model.Quiz
import com.studywithai.app.ui.chapter.ChapterUiState
import com.studywithai.app.ui.chapter.ChapterViewModel
import com.studywithai.app.ui.common.Chip
import com.studywithai.app.ui.common.EmptyState
import com.studywithai.app.ui.common.ErrorCard
import com.studywithai.app.ui.common.GeneratingCard
import com.studywithai.app.ui.theme.MarkColors

@Composable
fun TestsTab(
    chapter: Chapter,
    ui: ChapterUiState,
    vm: ChapterViewModel,
    onStartQuiz: (String) -> Unit,
    onOpenResult: (String) -> Unit
) {
    if (ui.apiKeyMissing) {
        EmptyState(
            icon = Icons.Default.Quiz,
            title = "Connect NVIDIA NIM first",
            message = "Mock tests are written by the AI from your chapter. Add your API key in Settings.",
            actionLabel = null
        )
        return
    }

    val pack = ui.pack
    // Topics the student was weak on last time, offered as focus for the next test.
    val weakTopics = remember(pack.attempts) {
        pack.lastAttempt?.weakTopics().orEmpty()
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GenerateTestCard(
                generating = ui.generating.quiz,
                weakTopics = weakTopics,
                onGenerate = { mcq, tf, short, difficulty, focus ->
                    vm.generateQuiz(mcq, tf, short, difficulty, focus) { quizId -> onStartQuiz(quizId) }
                }
            )
        }

        ui.error?.let { item { ErrorCard(it, onDismiss = vm::dismissError) } }

        if (ui.generating.quiz) {
            item { GeneratingCard("Writing your mock test…") }
        }

        if (pack.quizzes.isNotEmpty()) {
            item {
                Text(
                    "Your mock tests",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            items(pack.quizzes, key = { it.id }) { quiz ->
                QuizCard(
                    quiz = quiz,
                    attempts = pack.attemptsFor(quiz.id),
                    onStart = { onStartQuiz(quiz.id) },
                    onOpenResult = onOpenResult,
                    onDelete = { vm.deleteQuiz(quiz.id) }
                )
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }
}

@Composable
private fun GenerateTestCard(
    generating: Boolean,
    weakTopics: List<String>,
    onGenerate: (mcq: Int, tf: Int, short: Int, difficulty: String, focus: List<String>) -> Unit
) {
    var length by remember { mutableStateOf(Length.STANDARD) }
    var difficulty by remember { mutableStateOf("moderate") }
    var focusWeak by remember { mutableStateOf(weakTopics.isNotEmpty()) }

    Card(shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(1.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("New mock test", style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(14.dp))

            Text("Length", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Length.entries.forEach { option ->
                    FilterChip(
                        selected = length == option,
                        onClick = { length = option },
                        label = { Text(option.label) }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("Difficulty", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("easy", "moderate", "challenging").forEach { level ->
                    FilterChip(
                        selected = difficulty == level,
                        onClick = { difficulty = level },
                        label = { Text(level.replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            if (weakTopics.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                FilterChip(
                    selected = focusWeak,
                    onClick = { focusWeak = !focusWeak },
                    label = { Text("Focus on my weak topics (${weakTopics.size})") }
                )
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    onGenerate(
                        length.mcq, length.tf, length.short, difficulty,
                        if (focusWeak) weakTopics else emptyList()
                    )
                },
                enabled = !generating,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Text(
                    if (generating) "Generating…" else "Generate & start test",
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}

private enum class Length(val label: String, val mcq: Int, val tf: Int, val short: Int) {
    QUICK("Quick · 5", 4, 1, 0),
    STANDARD("Standard · 10", 6, 2, 2),
    THOROUGH("Thorough · 15", 9, 3, 3)
}

@Composable
private fun QuizCard(
    quiz: Quiz,
    attempts: List<Attempt>,
    onStart: () -> Unit,
    onOpenResult: (String) -> Unit,
    onDelete: () -> Unit
) {
    val best = attempts.mapNotNull { it.percent }.maxOrNull()
    Card(shape = RoundedCornerShape(16.dp), elevation = CardDefaults.cardElevation(1.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(quiz.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${quiz.questions.size} questions · ${quiz.totalMarks} marks" +
                            if (quiz.minutes > 0) " · ${quiz.minutes} min" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.height(32.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete test", modifier = Modifier.height(18.dp))
                }
            }

            if (attempts.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    best?.let {
                        Chip(
                            "Best $it%",
                            color = scoreColor(it).copy(alpha = 0.2f),
                            contentColor = scoreColor(it)
                        )
                    }
                    Chip("${attempts.size} attempt${if (attempts.size == 1) "" else "s"}")
                }
                Spacer(Modifier.height(8.dp))
                attempts.sortedByDescending { it.finishedAt }.take(3).forEach { attempt ->
                    AssistChip(
                        onClick = { onOpenResult(attempt.id) },
                        label = { Text("Review — ${attempt.percent ?: 0}%") },
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Text(
                    if (attempts.isEmpty()) "Start test" else "Retake test",
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}

private fun scoreColor(percent: Int) = when {
    percent >= 80 -> MarkColors.correct
    percent >= 50 -> MarkColors.partial
    else -> MarkColors.wrong
}
