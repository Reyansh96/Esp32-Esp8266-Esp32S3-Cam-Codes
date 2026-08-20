package com.studywithai.app.ui.diagram

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.studywithai.app.data.model.DiagramNode
import com.studywithai.app.data.model.DiagramSpec
import com.studywithai.app.data.model.DiagramType

/**
 * Renders a [DiagramSpec] as real, themed, scrollable UI — never as a bitmap.
 * Each diagram type gets a layout that matches its meaning, so the shape itself
 * carries information: a cycle loops, a hierarchy indents, a comparison splits.
 */
@Composable
fun DiagramView(spec: DiagramSpec, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TypeBadge(spec.type)
                Spacer(Modifier.width(10.dp))
                Text(
                    spec.title.ifBlank { spec.type.name.lowercase().replaceFirstChar { it.uppercase() } },
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
            }
            if (spec.caption.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    spec.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(16.dp))

            when (spec.type) {
                DiagramType.FLOW -> FlowDiagram(spec, accent)
                DiagramType.CYCLE -> CycleDiagram(spec, accent)
                DiagramType.HIERARCHY -> HierarchyDiagram(spec, accent)
                DiagramType.COMPARISON -> ComparisonDiagram(spec)
                DiagramType.TIMELINE -> TimelineDiagram(spec, accent)
            }
        }
    }
}

@Composable
private fun TypeBadge(type: DiagramType) {
    val label = type.name.lowercase()
    Box(
        Modifier
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

// ---------------------------------------------------------------- FLOW

@Composable
private fun FlowDiagram(spec: DiagramSpec, accent: Color) {
    val ordered = orderByEdges(spec)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        ordered.forEachIndexed { i, node ->
            NodeCard(node, accent, Modifier.fillMaxWidth())
            if (i < ordered.lastIndex) {
                Connector(edgeLabel(spec, ordered[i], ordered[i + 1]))
            }
        }
    }
}

@Composable
private fun Connector(label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            Icons.Filled.ArrowDownward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(vertical = 4.dp)
        )
        if (label.isNotBlank()) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(4.dp))
        }
    }
}

// ---------------------------------------------------------------- CYCLE

@Composable
private fun CycleDiagram(spec: DiagramSpec, accent: Color) {
    val ordered = orderByEdges(spec)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        ordered.forEachIndexed { i, node ->
            NodeCard(node, accent, Modifier.fillMaxWidth())
            Connector(edgeLabel(spec, node, ordered[(i + 1) % ordered.size]))
        }
        // Close the loop visually.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Autorenew, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "repeats back to \"${ordered.first().label}\"",
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
    }
}

// ---------------------------------------------------------------- HIERARCHY

@Composable
private fun HierarchyDiagram(spec: DiagramSpec, accent: Color) {
    val roots = spec.nodes.filter { node -> spec.edges.none { it.to == node.id } }
        .ifEmpty { spec.nodes.take(1) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        roots.forEach { root -> HierarchyBranch(spec, root, accent, depth = 0) }
    }
}

@Composable
private fun HierarchyBranch(spec: DiagramSpec, node: DiagramNode, accent: Color, depth: Int) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (depth > 0) {
                Box(
                    Modifier
                        .padding(start = (depth * 16).dp)
                        .width(14.dp)
                        .height(2.dp)
                        .background(accent.copy(alpha = 0.5f))
                )
                Spacer(Modifier.width(6.dp))
            }
            NodeCard(node, accent, Modifier.weight(1f), compact = depth > 0)
        }
        val children = spec.edges.filter { it.from == node.id }
            .mapNotNull { edge -> spec.nodes.firstOrNull { it.id == edge.to } }
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            children.forEach { child -> HierarchyBranch(spec, child, accent, depth + 1) }
        }
    }
}

// ---------------------------------------------------------------- COMPARISON

@Composable
private fun ComparisonDiagram(spec: DiagramSpec) {
    val groups = spec.nodes.groupBy { it.group.ifBlank { "—" } }
    val sides = groups.keys.toList().take(2).ifEmpty { listOf("—") }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        sides.forEach { side ->
            val color = if (side == sides.first()) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.secondary
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    side,
                    style = MaterialTheme.typography.titleSmall,
                    color = color,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                groups[side].orEmpty().forEach { node ->
                    NodeCard(node, color, Modifier.fillMaxWidth(), compact = true)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- TIMELINE

@Composable
private fun TimelineDiagram(spec: DiagramSpec, accent: Color) {
    val ordered = orderByEdges(spec)
    Column(Modifier.fillMaxWidth()) {
        ordered.forEachIndexed { i, node ->
            Row(verticalAlignment = Alignment.Top) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(14.dp).background(accent, CircleShape))
                    if (i < ordered.lastIndex) {
                        Box(Modifier.width(2.dp).height(52.dp).background(accent.copy(alpha = 0.4f)))
                    }
                }
                Spacer(Modifier.width(12.dp))
                NodeCard(node, accent, Modifier.weight(1f).padding(bottom = 12.dp), compact = true)
            }
        }
    }
}

// ---------------------------------------------------------------- shared

@Composable
private fun NodeCard(
    node: DiagramNode,
    accent: Color,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.10f),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = if (compact) 8.dp else 12.dp)) {
            Text(
                node.label,
                style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (node.detail.isNotBlank()) {
                Text(
                    node.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Orders nodes into a chain by following edges from the node nothing points to.
 * Falls back to declaration order for diagrams whose edges don't form a line.
 */
private fun orderByEdges(spec: DiagramSpec): List<DiagramNode> {
    if (spec.edges.isEmpty()) return spec.nodes
    val byId = spec.nodes.associateBy { it.id }
    val hasIncoming = spec.edges.map { it.to }.toSet()
    val start = spec.nodes.firstOrNull { it.id !in hasIncoming } ?: spec.nodes.firstOrNull() ?: return spec.nodes

    val ordered = mutableListOf<DiagramNode>()
    val seen = mutableSetOf<String>()
    var current: DiagramNode? = start
    while (current != null && current.id !in seen) {
        ordered += current
        seen += current.id
        val next = spec.edges.firstOrNull { it.from == current!!.id && it.to !in seen }?.to
        current = next?.let { byId[it] }
    }
    // Append any nodes the walk missed, so nothing silently disappears.
    spec.nodes.forEach { if (it.id !in seen) ordered += it }
    return ordered
}

private fun edgeLabel(spec: DiagramSpec, from: DiagramNode, to: DiagramNode): String =
    spec.edges.firstOrNull { it.from == from.id && it.to == to.id }?.label.orEmpty()
