package com.studywithai.app.ui.chapter.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.studywithai.app.ui.chapter.ChapterUiState
import com.studywithai.app.ui.common.EmptyState
import com.studywithai.app.ui.common.ErrorCard
import com.studywithai.app.ui.common.GeneratingCard

/**
 * Every generative tab shares the same three states: no key → empty prompt →
 * generating → content. This centralises them so each tab only writes its content.
 */
@Composable
fun GenerativeTab(
    ui: ChapterUiState,
    isGenerating: Boolean,
    hasContent: Boolean,
    emptyIcon: ImageVector,
    emptyTitle: String,
    emptyMessage: String,
    generateLabel: String,
    generatingLabel: String,
    onGenerate: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissError: () -> Unit,
    content: @Composable () -> Unit
) {
    when {
        ui.apiKeyMissing -> EmptyState(
            icon = Icons.Default.Key,
            title = "Connect NVIDIA NIM first",
            message = "This uses the AI to read your chapter. Add your NVIDIA NIM API key in Settings to switch it on.",
            actionLabel = "Open Settings",
            onAction = onOpenSettings
        )

        isGenerating && !hasContent -> Column(
            Modifier.fillMaxSize().padding(16.dp)
        ) {
            GeneratingCard(generatingLabel)
        }

        !hasContent -> Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            ui.error?.let {
                ErrorCard(it, onRetry = onGenerate, onDismiss = onDismissError)
                Spacer(Modifier.height(16.dp))
            }
            EmptyState(
                icon = emptyIcon,
                title = emptyTitle,
                message = emptyMessage,
                actionLabel = generateLabel,
                onAction = onGenerate
            )
        }

        else -> Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
        ) {
            ui.error?.let {
                ErrorCard(it, onRetry = onGenerate, onDismiss = onDismissError)
                Spacer(Modifier.height(12.dp))
            }
            content()
            Spacer(Modifier.height(16.dp))
            RegenerateButton(isGenerating, generatingLabel, onGenerate)
            Spacer(Modifier.height(80.dp))
        }
    }
}

@Composable
fun RegenerateButton(isGenerating: Boolean, busyLabel: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = !isGenerating) {
        Icon(
            if (isGenerating) Icons.Default.AutoAwesome else Icons.Default.Refresh,
            contentDescription = null,
            modifier = Modifier.height(18.dp)
        )
        Spacer(Modifier.height(0.dp))
        Text(
            if (isGenerating) busyLabel else "Regenerate",
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
fun PrimaryGenerate(label: String, enabled: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled) {
        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.height(18.dp))
        Text(label, modifier = Modifier.padding(start = 8.dp))
    }
}
