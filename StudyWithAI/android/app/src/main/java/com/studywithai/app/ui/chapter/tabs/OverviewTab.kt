package com.studywithai.app.ui.chapter.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.studywithai.app.data.model.Chapter
import com.studywithai.app.data.model.KeyTerm
import com.studywithai.app.data.model.Overview
import com.studywithai.app.ui.chapter.ChapterUiState
import com.studywithai.app.ui.chapter.ChapterViewModel
import com.studywithai.app.ui.common.SectionTitle

@Composable
fun OverviewTab(
    chapter: Chapter,
    ui: ChapterUiState,
    vm: ChapterViewModel,
    onOpenSettings: () -> Unit
) {
    GenerativeTab(
        ui = ui,
        isGenerating = ui.generating.overview,
        hasContent = ui.pack.overview != null,
        emptyIcon = Icons.Default.Description,
        emptyTitle = "Understand the chapter first",
        emptyMessage = "Get a plain-language summary, the learning objectives, the key terms " +
            "and how long this chapter should take to study.",
        generateLabel = "Generate overview",
        generatingLabel = "Reading the chapter…",
        onGenerate = vm::generateOverview,
        onOpenSettings = onOpenSettings,
        onDismissError = vm::dismissError
    ) {
        ui.pack.overview?.let { OverviewContent(it) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverviewContent(overview: Overview) {
    Column {
        // At-a-glance stats.
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (overview.difficulty.isNotBlank()) {
                StatPill(Icons.Default.TrendingUp, "Difficulty", overview.difficulty.replaceFirstChar { it.uppercase() }, Modifier.weight(1f))
            }
            if (overview.estimatedMinutes > 0) {
                StatPill(Icons.Default.Schedule, "Study time", "${overview.estimatedMinutes} min", Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(20.dp))

        if (overview.summary.isNotBlank()) {
            SectionTitle("Summary")
            Text(overview.summary, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(20.dp))
        }

        if (overview.objectives.isNotEmpty()) {
            SectionTitle("What you'll be able to do")
            overview.objectives.forEach { Bullet(it, numberedMarker = "✓") }
            Spacer(Modifier.height(20.dp))
        }

        if (overview.keyPoints.isNotEmpty()) {
            SectionTitle("Key points")
            overview.keyPoints.forEachIndexed { i, point -> Bullet(point, numberedMarker = "${i + 1}") }
            Spacer(Modifier.height(20.dp))
        }

        if (overview.keyTerms.isNotEmpty()) {
            SectionTitle("Key terms")
            overview.keyTerms.forEach { TermCard(it) }
        }
    }
}

@Composable
private fun StatPill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, modifier: Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun Bullet(text: String, numberedMarker: String) {
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.width(26.dp).height(26.dp)
        ) {
            Text(
                numberedMarker,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 5.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun TermCard(term: KeyTerm) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(term.term, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(2.dp))
            Text(term.definition, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
