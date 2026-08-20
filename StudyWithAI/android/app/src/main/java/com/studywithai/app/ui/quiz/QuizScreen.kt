package com.studywithai.app.ui.quiz

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.studywithai.app.AppContainer
import com.studywithai.app.data.model.Question
import com.studywithai.app.data.model.QuestionType
import com.studywithai.app.ui.common.Chip
import com.studywithai.app.ui.common.EmptyState
import com.studywithai.app.ui.common.ErrorCard

/**
 * The mock test. One question at a time, so the student focuses; a progress bar and
 * flag-to-revisit; a review-before-submit summary so nothing is left blank by accident.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScreen(
    container: AppContainer,
    chapterId: String,
    quizId: String,
    onExit: () -> Unit,
    onSubmitted: (String) -> Unit
) {
    val vm: QuizViewModel = viewModel(factory = QuizViewModel.factory(container, chapterId, quizId))
    val ui by vm.ui.collectAsStateWithLifecycle()

    val quiz = ui.quiz
    if (quiz == null) {
        EmptyState(
            icon = Icons.Default.Close,
            title = "Test not found",
            message = "This mock test is no longer available.",
            actionLabel = "Go back",
            onAction = onExit
        )
        return
    }

    var index by remember { mutableIntStateOf(0) }
    var confirmExit by remember { mutableStateOf(false) }
    var reviewing by remember { mutableStateOf(false) }

    BackHandler(enabled = ui.answeredCount > 0) { confirmExit = true }

    val question = quiz.questions[index]
    val total = quiz.questions.size

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Question ${index + 1} of $total", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${ui.answeredCount}/$total answered",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { if (ui.answeredCount > 0) confirmExit = true else onExit() }) {
                        Icon(Icons.Default.Close, contentDescription = "Exit test")
                    }
                },
                actions = {
                    val response = ui.responseFor(question.id)
                    IconButton(onClick = { vm.toggleFlag(question.id) }) {
                        Icon(
                            if (response.flagged) Icons.Filled.Flag else Icons.Outlined.Flag,
                            contentDescription = "Flag for review",
                            tint = if (response.flagged) MaterialTheme.colorScheme.tertiary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        bottomBar = {
            QuizNavBar(
                index = index,
                total = total,
                onPrev = { if (index > 0) index-- },
                onNext = { if (index < total - 1) index++ },
                onReview = { reviewing = true }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LinearProgressIndicator(
                progress = { (index + 1f) / total },
                modifier = Modifier.fillMaxWidth()
            )
            AnimatedContent(
                targetState = index,
                transitionSpec = {
                    val forward = targetState > initialState
                    val dir = if (forward) 1 else -1
                    (slideInHorizontally { dir * it / 4 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -dir * it / 4 } + fadeOut())
                },
                label = "question"
            ) { i ->
                QuestionBody(
                    question = quiz.questions[i],
                    response = ui.responseFor(quiz.questions[i].id),
                    onSelect = { opt -> vm.select(quiz.questions[i].id, opt) },
                    onAnswer = { text -> vm.answer(quiz.questions[i].id, text) }
                )
            }
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Leave the test?") },
            text = { Text("Your answers so far won't be saved. You can restart the test later.") },
            confirmButton = { TextButton(onClick = onExit) { Text("Leave") } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Keep going") } }
        )
    }

    if (reviewing) {
        ReviewSheet(
            quiz = quiz,
            ui = ui,
            onJump = { target -> index = target; reviewing = false },
            onSubmit = { vm.submit(onSubmitted) },
            onDismiss = { reviewing = false }
        )
    }

    if (ui.submitting) {
        SubmittingOverlay()
    }
    ui.error?.let {
        AlertDialog(
            onDismissRequest = vm::dismissError,
            confirmButton = { TextButton(onClick = { vm.submit(onSubmitted) }) { Text("Retry") } },
            dismissButton = { TextButton(onClick = vm::dismissError) { Text("Close") } },
            title = { Text("Couldn't grade the test") },
            text = { Text(it) }
        )
    }
}

@Composable
private fun QuestionBody(
    question: Question,
    response: com.studywithai.app.data.model.Response,
    onSelect: (Int) -> Unit,
    onAnswer: (String) -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(question.type.display())
            if (question.topic.isNotBlank()) Chip(
                question.topic,
                color = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Chip("${question.marks} mark${if (question.marks == 1) "" else "s"}")
        }
        Spacer(Modifier.height(16.dp))
        Text(question.stem, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(24.dp))

        when (question.type) {
            QuestionType.SHORT_ANSWER -> OutlinedTextField(
                value = response.text,
                onValueChange = onAnswer,
                modifier = Modifier.fillMaxWidth().height(180.dp),
                placeholder = { Text("Write your answer in 2-4 sentences…") }
            )
            else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                question.options.forEachIndexed { i, option ->
                    OptionRow(
                        text = option,
                        selected = response.selectedIndex == i,
                        onClick = { onSelect(i) }
                    )
                }
            }
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun OptionRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            1.5.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = onClick)
            Spacer(Modifier.width(8.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

@Composable
private fun QuizNavBar(index: Int, total: Int, onPrev: () -> Unit, onNext: () -> Unit, onReview: () -> Unit) {
    Surface(tonalElevation = 3.dp) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onPrev, enabled = index > 0) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Text("Back", modifier = Modifier.padding(start = 6.dp))
            }
            if (index < total - 1) {
                Button(onClick = onNext, modifier = Modifier.weight(1f)) {
                    Text("Next")
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.padding(start = 6.dp))
                }
            } else {
                Button(onClick = onReview, modifier = Modifier.weight(1f)) {
                    Text("Review & submit")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewSheet(
    quiz: com.studywithai.app.data.model.Quiz,
    ui: QuizUiState,
    onJump: (Int) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(20.dp).fillMaxWidth()) {
            Text("Review before submitting", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            val unanswered = quiz.questions.count { !ui.responseFor(it.id).isAnswered }
            Text(
                if (unanswered == 0) "All ${quiz.questions.size} questions answered."
                else "$unanswered question${if (unanswered == 1) "" else "s"} still blank.",
                style = MaterialTheme.typography.bodyMedium,
                color = if (unanswered == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.height(16.dp))
            quiz.questions.forEachIndexed { i, q ->
                val response = ui.responseFor(q.id)
                Surface(
                    onClick = { onJump(i) },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp))
                        Text(
                            q.stem,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (response.flagged) Icon(Icons.Filled.Flag, contentDescription = "Flagged", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.height(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Chip(
                            if (response.isAnswered) "Answered" else "Blank",
                            color = if (response.isAnswered) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                            contentColor = if (response.isAnswered) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Button(onClick = onSubmit, modifier = Modifier.fillMaxWidth()) {
                Text("Submit for grading")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SubmittingOverlay() {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text("Marking your test…", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Grading short answers and finding your weak topics.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun QuestionType.display(): String = when (this) {
    QuestionType.MCQ -> "Multiple choice"
    QuestionType.TRUE_FALSE -> "True / false"
    QuestionType.SHORT_ANSWER -> "Short answer"
}
