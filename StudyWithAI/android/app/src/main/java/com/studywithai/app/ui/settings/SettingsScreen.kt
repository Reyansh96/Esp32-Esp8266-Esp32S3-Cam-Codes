package com.studywithai.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.studywithai.app.AppContainer
import com.studywithai.app.data.settings.NimConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(container))
    val config by vm.config.collectAsStateWithLifecycle()
    val test by vm.test.collectAsStateWithLifecycle()
    val models by vm.availableModels.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ApiKeySection(config, test, onKeyChange = vm::setApiKey, onTest = vm::testConnection, onClearTest = vm::clearTest)
            ModelSection(config, models, onLoadModels = vm::loadModels, onChatModel = vm::setChatModel, onEmbeddingModel = vm::setEmbeddingModel)
            GenerationSection(config, onTemperature = vm::setTemperature, onUseEmbeddings = vm::setUseEmbeddings)
            AdvancedSection(config, onBaseUrl = vm::setBaseUrl)
            AboutSection()
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun SettingCard(title: String, subtitle: String? = null, content: @Composable () -> Unit) {
    Card(shape = RoundedCornerShape(16.dp), elevation = CardDefaults.cardElevation(1.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun ApiKeySection(
    config: NimConfig,
    test: ConnectionTest,
    onKeyChange: (String) -> Unit,
    onTest: () -> Unit,
    onClearTest: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    var field by remember(config.apiKey) { mutableStateOf(config.apiKey) }

    SettingCard(
        title = "NVIDIA NIM API key",
        subtitle = "Get a free key at build.nvidia.com. Stored only on this device."
    ) {
        OutlinedTextField(
            value = field,
            onValueChange = { field = it; onClearTest() },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("nvapi-…") },
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (visible) "Hide" else "Show"
                    )
                }
            }
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { onKeyChange(field) }, enabled = field != config.apiKey) {
                Text("Save key")
            }
            OutlinedButton(
                onClick = onTest,
                enabled = config.apiKey.isNotBlank() && test != ConnectionTest.Running
            ) {
                if (test == ConnectionTest.Running) {
                    CircularProgressIndicator(Modifier.height(16.dp).width(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text("Test connection")
            }
        }

        when (test) {
            is ConnectionTest.Ok -> StatusLine(true, test.message)
            is ConnectionTest.Failed -> StatusLine(false, test.message)
            else -> {}
        }
    }
}

@Composable
private fun StatusLine(ok: Boolean, message: String) {
    Spacer(Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
        )
        Spacer(Modifier.width(8.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodySmall,
            color = if (ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
        )
    }
}

@Composable
private fun ModelSection(
    config: NimConfig,
    models: List<String>,
    onLoadModels: () -> Unit,
    onChatModel: (String) -> Unit,
    onEmbeddingModel: (String) -> Unit
) {
    LaunchedEffect(config.apiKey) {
        if (config.apiKey.isNotBlank()) onLoadModels()
    }
    SettingCard(
        title = "Models",
        subtitle = "The chat model does the teaching; the embedding model powers the tutor's search."
    ) {
        ModelPicker(
            label = "Chat model",
            value = config.chatModel,
            suggestions = (models.ifEmpty { NimConfig.SUGGESTED_CHAT_MODELS }),
            fallback = NimConfig.SUGGESTED_CHAT_MODELS,
            onPick = onChatModel
        )
        Spacer(Modifier.height(12.dp))
        ModelPicker(
            label = "Embedding model",
            value = config.embeddingModel,
            suggestions = models.filter { it.contains("embed", ignoreCase = true) }
                .ifEmpty { NimConfig.SUGGESTED_EMBEDDING_MODELS },
            fallback = NimConfig.SUGGESTED_EMBEDDING_MODELS,
            onPick = onEmbeddingModel
        )
    }
}

@Composable
private fun ModelPicker(
    label: String,
    value: String,
    suggestions: List<String>,
    fallback: List<String>,
    onPick: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var custom by remember(value) { mutableStateOf(value) }

    Text(label, style = MaterialTheme.typography.labelLarge)
    Spacer(Modifier.height(6.dp))
    Box {
        OutlinedTextField(
            value = custom,
            onValueChange = { custom = it; onPick(it) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            trailingIcon = {
                IconButton(onClick = { expanded = true }) {
                    Icon(Icons.Default.ExpandMore, contentDescription = "Choose from list")
                }
            }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            (suggestions + fallback).distinct().forEach { model ->
                DropdownMenuItem(
                    text = { Text(model, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) },
                    onClick = { custom = model; onPick(model); expanded = false }
                )
            }
        }
    }
}

@Composable
private fun GenerationSection(
    config: NimConfig,
    onTemperature: (Double) -> Unit,
    onUseEmbeddings: (Boolean) -> Unit
) {
    SettingCard(title = "Generation") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Creativity (temperature)", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Lower is more precise and repeatable; higher varies wording and questions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text("%.1f".format(config.temperature), style = MaterialTheme.typography.titleMedium)
        }
        Slider(
            value = config.temperature.toFloat(),
            onValueChange = { onTemperature(it.toDouble()) },
            valueRange = 0f..1f,
            steps = 9
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Index chapters for the tutor", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Uses the embedding model so the tutor finds the right pages. Turn off to skip it and save calls.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = config.useEmbeddings, onCheckedChange = onUseEmbeddings)
        }
    }
}

@Composable
private fun AdvancedSection(config: NimConfig, onBaseUrl: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var field by remember(config.baseUrl) { mutableStateOf(config.baseUrl) }

    SettingCard(title = "Advanced") {
        OutlinedButton(onClick = { expanded = !expanded }) {
            Text(if (expanded) "Hide" else "Show endpoint settings")
        }
        if (expanded) {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = field,
                onValueChange = { field = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Base URL") },
                keyboardOptions = KeyboardOptions.Default
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onBaseUrl(field) }, enabled = field != config.baseUrl) { Text("Save") }
                OutlinedButton(onClick = { field = NimConfig.DEFAULT_BASE_URL; onBaseUrl(NimConfig.DEFAULT_BASE_URL) }) {
                    Text("Reset to NVIDIA")
                }
            }
            Text(
                "Point this at a proxy if you're routing NIM through your own server (recommended before " +
                    "distributing the app — see PROJECT.md).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun AboutSection() {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Study with AI", style = MaterialTheme.typography.titleMedium)
            Text(
                "Import a chapter PDF, then learn it with AI-built mock tests, mind maps, diagrams and a " +
                    "tutor that only uses your chapter. Powered by NVIDIA NIM. Your PDF never leaves this device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
