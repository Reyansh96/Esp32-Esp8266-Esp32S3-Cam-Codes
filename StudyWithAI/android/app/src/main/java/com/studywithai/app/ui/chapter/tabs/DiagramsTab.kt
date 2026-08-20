package com.studywithai.app.ui.chapter.tabs

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schema
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.studywithai.app.data.model.Chapter
import com.studywithai.app.ui.chapter.ChapterUiState
import com.studywithai.app.ui.chapter.ChapterViewModel
import com.studywithai.app.ui.diagram.DiagramView

@Composable
fun DiagramsTab(
    chapter: Chapter,
    ui: ChapterUiState,
    vm: ChapterViewModel,
    onOpenSettings: () -> Unit
) {
    GenerativeTab(
        ui = ui,
        isGenerating = ui.generating.diagrams,
        hasContent = ui.pack.diagrams.isNotEmpty(),
        emptyIcon = Icons.Default.Schema,
        emptyTitle = "Turn the chapter into pictures",
        emptyMessage = "The AI picks the right diagram for the material — a process flow, a cycle, " +
            "a hierarchy, a comparison or a timeline — and draws it as something you can read, not a blurry image.",
        generateLabel = "Generate diagrams",
        generatingLabel = "Designing diagrams…",
        onGenerate = { vm.generateDiagrams() },
        onOpenSettings = onOpenSettings,
        onDismissError = vm::dismissError
    ) {
        ui.pack.diagrams.forEach { spec ->
            DiagramView(spec, Modifier)
            Spacer(Modifier.height(16.dp))
        }
    }
}
