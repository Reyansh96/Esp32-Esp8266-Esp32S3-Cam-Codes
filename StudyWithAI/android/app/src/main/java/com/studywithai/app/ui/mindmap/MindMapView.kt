package com.studywithai.app.ui.mindmap

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studywithai.app.data.model.MindMapNode
import androidx.compose.foundation.Canvas
import kotlin.math.cos
import kotlin.math.sin

/**
 * A radial mind map the student can pan and zoom, drawn on a Canvas.
 *
 * Root sits at the centre; first-level branches fan out around it on a circle;
 * their children fan out again within the angular wedge their parent owns, so the
 * map never collapses into an unreadable knot. Tapping a node reveals its note.
 */

private data class LaidOutNode(
    val node: MindMapNode,
    val center: Offset,
    val depth: Int,
    val color: Color,
    val bounds: Rect
)

@Composable
fun MindMapView(
    root: MindMapNode,
    modifier: Modifier = Modifier,
    palette: List<Color>,
    onNodeTap: (MindMapNode) -> Unit
) {
    val measurer = rememberTextMeasurer()

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    // Recomputed only when the map itself changes, not on every pan frame.
    val layout = remember(root) { mutableStateOf<List<LaidOutNode>>(emptyList()) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(root) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(0.4f, 3.5f)
                    // Zoom around the pinch centroid so the map doesn't jump.
                    offset = (offset - centroid) * (newScale / scale) + centroid + pan
                    scale = newScale
                }
            }
            .pointerInput(layout.value, scale, offset) {
                detectTapGestures { tap ->
                    val world = (tap - offset) / scale
                    layout.value.firstOrNull { it.bounds.contains(world) }?.let { onNodeTap(it.node) }
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (layout.value.isEmpty() || layout.value.first().node != root) {
                layout.value = layoutRadial(root, size.width / 2f, size.height / 2f, palette)
            }
            val nodes = layout.value

            withTransform(offset, scale) {
                // Edges first, so nodes paint on top of their connectors.
                nodes.forEach { laid ->
                    laid.node.children.forEachIndexed { i, child ->
                        val childLaid = nodes.firstOrNull { it.node === child } ?: return@forEachIndexed
                        drawConnector(laid.center, childLaid.center, laid.color)
                    }
                }
                nodes.forEach { drawNode(it, measurer) }
            }
        }
    }
}

/** Applies pan/zoom without allocating a Matrix each frame. */
private inline fun DrawScope.withTransform(offset: Offset, scale: Float, block: DrawScope.() -> Unit) {
    drawContext.canvas.save()
    drawContext.canvas.translate(offset.x, offset.y)
    drawContext.canvas.scale(scale, scale)
    block()
    drawContext.canvas.restore()
}

private fun layoutRadial(
    root: MindMapNode,
    cx: Float,
    cy: Float,
    palette: List<Color>
): List<LaidOutNode> {
    val out = mutableListOf<LaidOutNode>()
    val center = Offset(cx, cy)
    out += LaidOutNode(root, center, 0, palette.first(), nodeBounds(root, center, 0))

    val branches = root.children
    val ringOne = 260f
    branches.forEachIndexed { i, branch ->
        val color = palette[(i % (palette.size - 1)) + 1]
        val angle = (2 * Math.PI * i / branches.size.coerceAtLeast(1)).toFloat() - (Math.PI / 2).toFloat()
        val pos = center + Offset(cos(angle) * ringOne, sin(angle) * ringOne)
        out += LaidOutNode(branch, pos, 1, color, nodeBounds(branch, pos, 1))

        // Children spread within a wedge centred on the branch's own direction.
        val kids = branch.children
        val spread = (Math.PI / 3).toFloat()
        val ringTwo = 170f
        kids.forEachIndexed { j, kid ->
            val frac = if (kids.size == 1) 0.5f else j.toFloat() / (kids.size - 1)
            val kidAngle = angle - spread / 2 + spread * frac
            val kpos = pos + Offset(cos(kidAngle) * ringTwo, sin(kidAngle) * ringTwo)
            out += LaidOutNode(kid, kpos, 2, color, nodeBounds(kid, kpos, 2))

            kid.children.forEachIndexed { k, leaf ->
                val lfrac = if (kid.children.size == 1) 0.5f else k.toFloat() / (kid.children.size - 1)
                val lAngle = kidAngle - 0.4f + 0.8f * lfrac
                val lpos = kpos + Offset(cos(lAngle) * 120f, sin(lAngle) * 120f)
                out += LaidOutNode(leaf, lpos, 3, color, nodeBounds(leaf, lpos, 3))
            }
        }
    }
    return out
}

private fun nodeBounds(node: MindMapNode, center: Offset, depth: Int): Rect {
    val width = (node.label.length * (if (depth == 0) 11f else 8f)).coerceIn(70f, 240f) + 28f
    val height = if (depth == 0) 64f else 44f
    return Rect(center.x - width / 2, center.y - height / 2, center.x + width / 2, center.y + height / 2)
}

private fun DrawScope.drawConnector(from: Offset, to: Offset, color: Color) {
    val path = Path().apply {
        moveTo(from.x, from.y)
        // Gentle S-curve rather than a straight line — reads as branches, not a spider.
        val midX = (from.x + to.x) / 2
        cubicTo(midX, from.y, midX, to.y, to.x, to.y)
    }
    drawPath(path, color.copy(alpha = 0.45f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f))
}

private fun DrawScope.drawNode(laid: LaidOutNode, measurer: TextMeasurer) {
    val r = laid.bounds
    val radius = if (laid.depth == 0) 22f else 14f
    val fill = if (laid.depth == 0) laid.color else laid.color.copy(alpha = 0.16f)

    drawRoundRect(
        color = fill,
        topLeft = r.topLeft,
        size = r.size,
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius)
    )
    drawRoundRect(
        color = laid.color,
        topLeft = r.topLeft,
        size = r.size,
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = if (laid.depth == 0) 3f else 2f)
    )

    val textColor = if (laid.depth == 0) Color.White else laid.color
    val style = TextStyle(
        color = textColor,
        fontSize = if (laid.depth == 0) 15.sp else 12.sp,
        fontWeight = if (laid.depth <= 1) FontWeight.Bold else FontWeight.Medium
    )
    val measured = measurer.measure(
        text = laid.node.label,
        style = style,
        maxLines = 2,
        constraints = androidx.compose.ui.unit.Constraints(maxWidth = (r.width - 20f).toInt().coerceAtLeast(40))
    )
    drawText(
        measured,
        topLeft = Offset(
            r.center.x - measured.size.width / 2f,
            r.center.y - measured.size.height / 2f
        )
    )

    // A dot hints there's a note to tap for.
    if (laid.node.note.isNotBlank()) {
        drawCircle(laid.color, radius = 4f, center = Offset(r.right - 10f, r.top + 10f))
    }
}
