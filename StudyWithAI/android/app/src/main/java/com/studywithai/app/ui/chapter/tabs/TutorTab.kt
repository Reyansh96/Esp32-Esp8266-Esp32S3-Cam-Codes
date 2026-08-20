package com.studywithai.app.ui.chapter.tabs

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.studywithai.app.data.model.Chapter
import com.studywithai.app.data.model.ChatTurn
import com.studywithai.app.ui.chapter.ChapterUiState
import com.studywithai.app.ui.chapter.ChapterViewModel
import com.studywithai.app.ui.common.Chip
import com.studywithai.app.ui.common.EmptyState

/**
 * The tutor: a chat grounded strictly in this chapter. Replies stream in, and each
 * answer shows the pages it was drawn from so the student can go verify in the PDF.
 */
@Composable
fun TutorTab(
    chapter: Chapter,
    ui: ChapterUiState,
    vm: ChapterViewModel,
    onOpenSettings: () -> Unit
) {
    if (ui.apiKeyMissing) {
        EmptyState(
            icon = Icons.Default.Chat,
            title = "Connect NVIDIA NIM first",
            message = "The tutor answers your questions using only this chapter. Add your API key in Settings.",
            actionLabel = "Open Settings",
            onAction = onOpenSettings
        )
        return
    }

    var draft by remember { mutableStateOf("") }
    val turns = ui.pack.chat
    val streamingReply = ui.streamingReply
    val listState = rememberLazyListState()

    // Follow the conversation as it grows / streams.
    LaunchedEffect(turns.size, streamingReply) {
        val target = turns.size + if (streamingReply != null) 1 else 0
        if (target > 0) listState.animateScrollToItem(target - 1)
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            if (turns.isEmpty() && streamingReply == null) {
                TutorIntro(chapter) { draft = it }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(turns) { turn -> ChatBubble(turn) }
                    if (streamingReply != null) {
                        item {
                            ChatBubble(
                                ChatTurn("assistant", streamingReply, citedPages = ui.streamingPages),
                                streaming = true
                            )
                        }
                    }
                }
            }
        }

        ui.error?.let {
            Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        if (turns.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = vm::clearChat) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.height(16.dp))
                    Text("Clear chat", modifier = Modifier.padding(start = 6.dp))
                }
            }
        }

        Composer(
            draft = draft,
            onDraftChange = { draft = it },
            isStreaming = ui.generating.tutor,
            onSend = {
                if (draft.isNotBlank()) {
                    vm.ask(draft)
                    draft = ""
                }
            },
            onStop = vm::stopTutor
        )
    }
}

@Composable
private fun TutorIntro(chapter: Chapter, onPick: (String) -> Unit) {
    val prompts = listOf(
        "Explain the main idea of this chapter simply.",
        "What's the hardest concept here, and why?",
        "Give me a worked example from this chapter.",
        "What am I most likely to be tested on?"
    )
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.Chat,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.height(48.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text("Ask about \"${chapter.title}\"", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            "The tutor only uses this chapter, and tells you which pages each answer came from.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        prompts.forEach { prompt ->
            Surface(
                onClick = { onPick(prompt) },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                Text(prompt, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
            }
        }
    }
}

@Composable
private fun ChatBubble(turn: ChatTurn, streaming: Boolean = false) {
    val isUser = turn.isUser
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp, topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    turn.content.ifBlank { if (streaming) "…" else "" },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
                if (streaming) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.height(12.dp).width(12.dp), strokeWidth = 1.5.dp)
                        Text(
                            "  reading the chapter",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (!isUser && turn.citedPages.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        turn.citedPages.take(6).forEach { page -> Chip("p.$page") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Composer(
    draft: String,
    onDraftChange: (String) -> Unit,
    isStreaming: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit
) {
    Surface(tonalElevation = 3.dp) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ask about this chapter…") },
                maxLines = 4
            )
            Spacer(Modifier.width(8.dp))
            if (isStreaming) {
                IconButton(
                    onClick = onStop,
                    modifier = Modifier.background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(50))
                ) {
                    Icon(Icons.Default.Stop, contentDescription = "Stop", tint = MaterialTheme.colorScheme.onErrorContainer)
                }
            } else {
                IconButton(
                    onClick = onSend,
                    enabled = draft.isNotBlank(),
                    modifier = Modifier.background(
                        if (draft.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(50)
                    )
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = if (draft.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
