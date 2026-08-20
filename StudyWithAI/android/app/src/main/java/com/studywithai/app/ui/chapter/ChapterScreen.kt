package com.studywithai.app.ui.chapter

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schema
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.studywithai.app.AppContainer
import com.studywithai.app.ui.chapter.tabs.DiagramsTab
import com.studywithai.app.ui.chapter.tabs.MindMapTab
import com.studywithai.app.ui.chapter.tabs.OverviewTab
import com.studywithai.app.ui.chapter.tabs.TestsTab
import com.studywithai.app.ui.chapter.tabs.TutorTab

private enum class ChapterTab(val label: String, val icon: ImageVector) {
    OVERVIEW("Overview", Icons.Default.Description),
    MIND_MAP("Mind map", Icons.Default.AccountTree),
    DIAGRAMS("Diagrams", Icons.Default.Schema),
    TUTOR("Tutor", Icons.Default.Chat),
    TESTS("Tests", Icons.Default.Quiz)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChapterScreen(
    container: AppContainer,
    chapterId: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onStartQuiz: (String) -> Unit,
    onOpenResult: (String) -> Unit
) {
    val vm: ChapterViewModel = viewModel(factory = ChapterViewModel.factory(container, chapterId))
    val ui by vm.ui.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val chapter = ui.chapter
    if (chapter == null) {
        // The chapter was deleted from under us, or the id is stale.
        Scaffold(topBar = {
            TopAppBar(
                title = { Text("Chapter") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding))
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            chapter.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${chapter.pageCount} pages" +
                                if (chapter.subject.isNotBlank()) " · ${chapter.subject}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 12.dp
            ) {
                ChapterTab.entries.forEachIndexed { index, tab ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(tab.label) },
                        icon = { Icon(tab.icon, contentDescription = null) }
                    )
                }
            }

            Box(Modifier.fillMaxSize()) {
                when (ChapterTab.entries[selectedTab]) {
                    ChapterTab.OVERVIEW -> OverviewTab(chapter, ui, vm, onOpenSettings)
                    ChapterTab.MIND_MAP -> MindMapTab(chapter, ui, vm, onOpenSettings)
                    ChapterTab.DIAGRAMS -> DiagramsTab(chapter, ui, vm, onOpenSettings)
                    ChapterTab.TUTOR -> TutorTab(chapter, ui, vm, onOpenSettings)
                    ChapterTab.TESTS -> TestsTab(chapter, ui, vm, onStartQuiz, onOpenResult)
                }
            }
        }
    }
}
