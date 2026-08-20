package com.studywithai.app.ui.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.studywithai.app.AppContainer
import com.studywithai.app.data.model.Chapter
import com.studywithai.app.data.model.StudyPack
import com.studywithai.app.ui.common.Chip
import com.studywithai.app.ui.common.EmptyState
import com.studywithai.app.ui.common.ErrorCard
import java.text.DateFormat
import java.util.Date

/**
 * The library — every imported chapter, and the upload slot that adds a new one.
 * This is the app's home: import a chapter PDF here, then open it to study.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    container: AppContainer,
    incomingPdf: Uri?,
    onIncomingPdfHandled: () -> Unit,
    onOpenChapter: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val vm: LibraryViewModel = viewModel(factory = LibraryViewModel.factory(container))
    val ui by vm.ui.collectAsStateWithLifecycle()
    val importState by vm.importState.collectAsStateWithLifecycle()

    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var renaming by remember { mutableStateOf<Chapter?>(null) }
    var deleting by remember { mutableStateOf<Chapter?>(null) }

    // ACTION_OPEN_DOCUMENT rather than GetContent: we get a durable URI we can re-read.
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { pendingUri = it } }

    // A PDF opened from another app lands here too — same flow as picking one.
    LaunchedEffect(incomingPdf) {
        if (incomingPdf != null) {
            pendingUri = incomingPdf
            onIncomingPdfHandled()
        }
    }

    // Jump straight into a chapter once its import finishes.
    LaunchedEffect(importState) {
        (importState as? ImportState.Done)?.let { done ->
            pendingUri = null
            vm.clearImportState()
            onOpenChapter(done.chapterId)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Study with AI", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Upload a chapter. Learn it properly.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { picker.launch(arrayOf("application/pdf")) },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Import chapter PDF") }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                ui.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator()
                }

                ui.chapters.isEmpty() -> EmptyState(
                    icon = Icons.Default.MenuBook,
                    title = "No chapters yet",
                    message = "Import the PDF of a chapter you need to study. " +
                        "Study with AI reads it, then builds mock tests, mind maps and diagrams from it.",
                    actionLabel = "Import chapter PDF",
                    onAction = { picker.launch(arrayOf("application/pdf")) }
                )

                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (ui.apiKeyMissing) {
                        item { ApiKeyBanner(onOpenSettings) }
                    }
                    items(ui.chapters, key = { it.id }) { chapter ->
                        ChapterCard(
                            chapter = chapter,
                            pack = ui.pack(chapter.id),
                            onOpen = { onOpenChapter(chapter.id) },
                            onRename = { renaming = chapter },
                            onDelete = { deleting = chapter }
                        )
                    }
                }
            }
        }
    }

    pendingUri?.let { uri ->
        ImportDialog(
            state = importState,
            onConfirm = { title -> vm.import(uri, title) },
            onDismiss = {
                vm.cancelImport()
                pendingUri = null
            }
        )
    }

    renaming?.let { chapter ->
        RenameDialog(
            chapter = chapter,
            onConfirm = { title, subject ->
                vm.rename(chapter.id, title, subject)
                renaming = null
            },
            onDismiss = { renaming = null }
        )
    }

    deleting?.let { chapter ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete \"${chapter.title}\"?") },
            text = { Text("The chapter text and everything generated from it — tests, mind map, diagrams, chat — will be removed from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(chapter.id)
                    deleting = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Keep") } }
        )
    }
}

@Composable
private fun ApiKeyBanner(onOpenSettings: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenSettings)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Add your NVIDIA NIM API key",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    "Importing works without it, but tests, mind maps and the tutor need it. Tap to set it up.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }
    }
}

@Composable
private fun ChapterCard(
    chapter: Chapter,
    pack: StudyPack,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        onClick = onOpen,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        chapter.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (chapter.subject.isNotBlank()) {
                        Text(
                            chapter.subject,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(onClick = onRename, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Rename", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                "${chapter.pageCount} pages · ${"%,d".format(chapter.wordCount)} words · " +
                    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(chapter.importedAt)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (pack.overview != null) Chip("Overview")
                if (pack.mindMap != null) Chip("Mind map")
                if (pack.diagrams.isNotEmpty()) Chip("${pack.diagrams.size} diagrams")
                if (pack.quizzes.isNotEmpty()) Chip("${pack.quizzes.size} tests")
                if (pack.overview == null && pack.quizzes.isEmpty() && pack.mindMap == null) {
                    Chip(
                        "Not studied yet",
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            pack.bestScorePercent?.let { best ->
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LinearProgressIndicator(
                        progress = { best / 100f },
                        modifier = Modifier.weight(1f).height(6.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Best $best%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/** Confirm the title before reading, and show real page-by-page progress while reading. */
@Composable
private fun ImportDialog(
    state: ImportState,
    onConfirm: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    val busy = state is ImportState.Reading || state is ImportState.Indexing

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
        title = { Text(if (busy) "Reading your chapter" else "Import chapter") },
        text = {
            Column {
                when (state) {
                    is ImportState.Reading -> {
                        Text(
                            if (state.totalPages == 0) "Opening the PDF…"
                            else "Extracting text — page ${state.page} of ${state.totalPages}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(12.dp))
                        if (state.totalPages > 0) {
                            LinearProgressIndicator(
                                progress = { state.page.toFloat() / state.totalPages },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                    }

                    is ImportState.Indexing -> {
                        Text(
                            "Indexing for the tutor — ${state.done} of ${state.total} sections",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { if (state.total == 0) 0f else state.done.toFloat() / state.total },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    is ImportState.Failed -> ErrorCard(state.message)

                    else -> {
                        Text(
                            "Give this chapter a name you'll recognise. Leave it blank and " +
                                "Study with AI will take the title from the first page.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Chapter title (optional)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (!busy) {
                TextButton(onClick = { onConfirm(title.takeIf { it.isNotBlank() }) }) {
                    Text(if (state is ImportState.Failed) "Try again" else "Import")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (busy) "Cancel" else "Close") }
        }
    )
}

@Composable
private fun RenameDialog(
    chapter: Chapter,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(chapter.title) }
    var subject by remember { mutableStateOf(chapter.subject) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit chapter") },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject (e.g. Physics)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(title, subject) },
                enabled = title.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
