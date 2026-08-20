package com.studywithai.app.ui.chapter.tabs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.studywithai.app.data.model.Chapter
import com.studywithai.app.data.model.MindMapNode
import com.studywithai.app.ui.chapter.ChapterUiState
import com.studywithai.app.ui.chapter.ChapterViewModel
import com.studywithai.app.ui.common.EmptyState
import com.studywithai.app.ui.common.ErrorCard
import com.studywithai.app.ui.common.GeneratingCard
import com.studywithai.app.ui.mindmap.MindMapView

private val MindMapPalette = listOf(
    Color(0xFF3D5AFE), Color(0xFF00897B), Color(0xFFE8830C),
    Color(0xFF8E24AA), Color(0xFFC62828), Color(0xFF2E7D32),
    Color(0xFF00838F), Color(0xFFAD1457)
)

@Composable
fun MindMapTab(
    chapter: Chapter,
    ui: ChapterUiState,
    vm: ChapterViewModel,
    onOpenSettings: () -> Unit
) {
    val mindMap = ui.pack.mindMap
    var tappedNode by remember { mutableStateOf<MindMapNode?>(null) }

    when {
        ui.apiKeyMissing -> EmptyState(
            icon = Icons.Default.AccountTree,
            title = "Connect NVIDIA NIM first",
            message = "The mind map is built by the AI from your chapter. Add your API key in Settings.",
            actionLabel = "Open Settings",
            onAction = onOpenSettings
        )

        ui.generating.mindMap && mindMap == null ->
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                GeneratingCard("Mapping the chapter…")
            }

        mindMap == null -> Column(Modifier.fillMaxSize().padding(16.dp)) {
            ui.error?.let {
                ErrorCard(it, onRetry = vm::generateMindMap, onDismiss = vm::dismissError)
                Spacer(Modifier.height(16.dp))
            }
            EmptyState(
                icon = Icons.Default.AccountTree,
                title = "See the whole chapter at once",
                message = "A mind map lays out the chapter's structure — its central idea, main " +
                    "branches and the details under each. Pinch to zoom, drag to pan, tap a node for its note.",
                actionLabel = "Generate mind map",
                onAction = vm::generateMindMap
            )
        }

        else -> Box(Modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                MindMapView(
                    root = mindMap,
                    palette = MindMapPalette,
                    onNodeTap = { node -> if (node.note.isNotBlank()) tappedNode = node }
                )
            }

            // Floating hint + regenerate, so the canvas stays uncluttered.
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
                ) {
                    Text(
                        "${mindMap.countNodes()} nodes · pinch to zoom · tap a node for detail",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = vm::generateMindMap,
                    enabled = !ui.generating.mindMap
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.height(18.dp))
                    Text(
                        if (ui.generating.mindMap) "Regenerating…" else "Regenerate",
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        }
    }

    tappedNode?.let { node ->
        NoteSheet(node) { tappedNode = null }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun NoteSheet(node: MindMapNode, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.padding(24.dp).fillMaxWidth()) {
            Text(node.label, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Text(node.note, style = MaterialTheme.typography.bodyLarge)
            if (node.children.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("Branches from here", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(6.dp))
                node.children.forEach { child ->
                    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(6.dp).height(6.dp).padding(0.dp))
                        Text("•  ${child.label}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
