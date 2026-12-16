package de.fisch981.dockernet.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.fisch981.dockernet.data.WellKnownPorts
import de.fisch981.dockernet.ui.InspectorTarget
import de.fisch981.dockernet.ui.TopologyUiState
import de.fisch981.dockernet.ui.theme.DockerNetColors

private data class PositionedBox(
    val id: String,
    val rect: Rect,
    val title: String,
    val subtitle: String,
    val isExternal: Boolean,
    val isActive: Boolean,
    val isPrivate: Boolean,
)

private data class PositionedGroup(
    val name: String,
    val rect: Rect,
    val count: Int,
)

@Composable
fun GraphScreen(
    state: TopologyUiState,
    onToggleMultiSelect: () -> Unit,
    onToggleNodeSelect: (String) -> Unit,
    onToggleIsolate: () -> Unit,
    onClearSelection: () -> Unit,
    onInspect: (InspectorTarget) -> Unit,
) {
    val textMeasurer = rememberTextMeasurer()
    var scale by remember { mutableFloatStateOf(0.55f) }
    var pan by remember { mutableStateOf(Offset(32f, 48f)) }

    val layout = remember(state.filtered) {
        val groups = mutableListOf<PositionedGroup>()
        val boxes = mutableMapOf<String, PositionedBox>()

        val nodeW = 240f
        val nodeH = 92f
        val colGap = 72f
        val rowGap = 28f
        val padX = 22f
        val padTop = 44f
        val padBottom = 18f

        var cursorY = 20f
        var maxRight = 540f

        state.filtered.groups.forEach { (groupName, members) ->
            val cols = if (members.size <= 2) members.size.coerceAtLeast(1) else 2
            val rows = (members.size + cols - 1) / cols
            val gW = padX * 2 + cols * nodeW + (cols - 1).coerceAtLeast(0) * colGap
            val gH = padTop + padBottom + rows * nodeH + (rows - 1).coerceAtLeast(0) * rowGap

            groups.add(PositionedGroup(groupName, Rect(24f, cursorY, 24f + gW, cursorY + gH), members.size))
            maxRight = maxOf(maxRight, 24f + gW)

            members.forEachIndexed { idx, c ->
                val col = idx % cols
                val row = idx / cols
                val x = 24f + padX + col * (nodeW + colGap)
                val y = cursorY + padTop + row * (nodeH + rowGap)
                val ip = c.networks.firstOrNull { it.networkName == c.primaryNetwork }?.ipAddress
                    ?: c.networks.firstOrNull()?.ipAddress
                    ?: "host"
                boxes[c.id] = PositionedBox(
                    id = c.id,
                    rect = Rect(x, y, x + nodeW, y + nodeH),
                    title = c.name,
                    subtitle = "$ip • ${"%.1f".format(c.stats.cpuPercent)}%",
                    isExternal = false,
                    isActive = c.state.equals("running", ignoreCase = true),
                    isPrivate = false,
                )
            }
            cursorY += gH + 34f
        }

        val extX = maxRight + 130f
        var extY = 36f
        state.filtered.externals.forEach { ext ->
            boxes[ext.id] = PositionedBox(
                id = ext.id,
                rect = Rect(extX, extY, extX + 230f, extY + 76f),
                title = ext.hostname ?: ext.ip,
                subtitle = "${ext.ip} (${ext.ports.joinToString(",") { ":$it" }})",
                isExternal = true,
                isActive = ext.isActive,
                isPrivate = ext.isPrivate,
            )
            extY += 102f
        }

        Pair(groups, boxes)
    }

    val (groups, boxes) = layout
    val hasSearch = state.searchQuery.isNotBlank()
    val isIsolating = state.isolateSelected && state.selectedNodeIds.size >= 2

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DockerNetColors.CanvasBg),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, panChange, zoomChange, _ ->
                        scale = (scale * zoomChange).coerceIn(0.25f, 2.2f)
                        pan += panChange
                    }
                }
                .pointerInput(state.filtered, state.multiSelectMode, scale, pan) {
                    detectTapGestures { tapOffset ->
                        val world = Offset((tapOffset.x - pan.x) / scale, (tapOffset.y - pan.y) / scale)
                        val hitBox = boxes.values.firstOrNull { it.rect.contains(world) }
                        if (hitBox != null) {
                            if (state.multiSelectMode) {
                                onToggleNodeSelect(hitBox.id)
                            } else {
                                val container = state.filtered.containers.firstOrNull { it.id == hitBox.id }
                                if (container != null) {
                                    onInspect(InspectorTarget.Container(container))
                                } else {
                                    val ext = state.filtered.externals.firstOrNull { it.id == hitBox.id }
                                    if (ext != null) onInspect(InspectorTarget.External(ext))
                                }
                            }
                        }
                    }
                },
        ) {
            withTransform({
                translate(pan.x, pan.y)
                scale(scale, scale, Offset.Zero)
            }) {
                // Draw groups
                groups.forEach { g ->
                    drawRoundRect(
                        color = DockerNetColors.Surface.copy(alpha = 0.65f),
                        topLeft = g.rect.topLeft,
                        size = g.rect.size,
                        cornerRadius = CornerRadius(18f, 18f),
                    )
                    drawRoundRect(
                        color = DockerNetColors.Border,
                        topLeft = g.rect.topLeft,
                        size = g.rect.size,
                        cornerRadius = CornerRadius(18f, 18f),
                        style = Stroke(width = 1.5f),
                    )
                    drawSafeText(
                        textMeasurer = textMeasurer,
                        text = "${g.name} (${g.count})",
                        topLeft = Offset(g.rect.left + 16f, g.rect.top + 12f),
                        maxWidthPx = (g.rect.width - 28f).toInt(),
                        style = TextStyle(color = DockerNetColors.CyanInternal, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace),
                    )
                }

                // Draw orthogonal corridor edges
                state.filtered.edges.forEachIndexed { idx, edge ->
                    val src = boxes[edge.source]?.rect ?: return@forEachIndexed
                    val dst = boxes[edge.target]?.rect ?: return@forEachIndexed

                    val edgeColor = when {
                        edge.isActive && edge.isExternal -> DockerNetColors.PinkExternal
                        edge.isActive -> DockerNetColors.CyanInternal
                        edge.isExternal -> DockerNetColors.AmberAccent
                        else -> DockerNetColors.IndigoHist
                    }

                    val start = Offset(src.right, src.center.y)
                    val end = Offset(dst.left, dst.center.y)
                    val midX = (start.x + end.x) / 2f + ((idx % 4) - 1.5f) * 14f

                    val path = Path().apply {
                        moveTo(start.x, start.y)
                        lineTo(midX, start.y)
                        lineTo(midX, end.y)
                        lineTo(end.x, end.y)
                    }

                    val effect = if (edge.isActive) {
                        PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    } else {
                        PathEffect.dashPathEffect(floatArrayOf(4f, 6f), 0f)
                    }

                    drawPath(
                        path = path,
                        color = edgeColor.copy(alpha = if (edge.isActive) 0.9f else 0.72f),
                        style = Stroke(width = if (edge.isActive) 2.2f else 1.7f, pathEffect = effect),
                    )

                    val svc = WellKnownPorts.getServiceName(edge.protocol, edge.targetPort)
                    val label = "${edge.protocol.uppercase()} :${edge.targetPort}" + (if (svc != null) " $svc" else "")
                    drawSafeText(
                        textMeasurer = textMeasurer,
                        text = label,
                        topLeft = Offset(midX - 30f, (start.y + end.y) / 2f - 10f),
                        maxWidthPx = 180,
                        style = TextStyle(color = edgeColor, fontSize = 9.sp, fontFamily = FontFamily.Monospace, background = DockerNetColors.CanvasBg.copy(alpha = 0.85f)),
                    )
                }

                // Draw container & external nodes
                boxes.values.forEach { box ->
                    val isSelected = box.id in state.selectedNodeIds
                    val isSearchMatch = box.id in state.filtered.searchMatchedIds
                    val dimmed = (isIsolating && !isSelected) || (hasSearch && !isSearchMatch)
                    val alpha = if (dimmed) 0.25f else 1f

                    val borderColor = when {
                        isSearchMatch -> DockerNetColors.AmberAccent
                        isSelected -> DockerNetColors.CyanInternal
                        box.isExternal && !box.isActive -> DockerNetColors.AmberAccent.copy(alpha = 0.6f)
                        box.isExternal && box.isPrivate -> DockerNetColors.AmberAccent
                        box.isExternal -> DockerNetColors.PinkExternal
                        else -> DockerNetColors.Border
                    }

                    drawRoundRect(
                        color = DockerNetColors.Card.copy(alpha = alpha),
                        topLeft = box.rect.topLeft,
                        size = box.rect.size,
                        cornerRadius = CornerRadius(14f, 14f),
                    )
                    drawRoundRect(
                        color = borderColor.copy(alpha = alpha),
                        topLeft = box.rect.topLeft,
                        size = box.rect.size,
                        cornerRadius = CornerRadius(14f, 14f),
                        style = Stroke(width = if (isSearchMatch || isSelected) 3f else 1.5f),
                    )

                    drawCircle(
                        color = (if (box.isExternal) DockerNetColors.PinkExternal else if (box.isActive) DockerNetColors.EmeraldLive else DockerNetColors.AmberAccent).copy(alpha = alpha),
                        radius = 5f,
                        center = Offset(box.rect.left + 16f, box.rect.top + 22f),
                    )

                    drawSafeText(
                        textMeasurer = textMeasurer,
                        text = box.title,
                        topLeft = Offset(box.rect.left + 28f, box.rect.top + 13f),
                        maxWidthPx = (box.rect.width - 36f).toInt(),
                        style = TextStyle(color = DockerNetColors.TextPrimary.copy(alpha = alpha), fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    )

                    drawSafeText(
                        textMeasurer = textMeasurer,
                        text = box.subtitle,
                        topLeft = Offset(box.rect.left + 14f, box.rect.top + 44f),
                        maxWidthPx = (box.rect.width - 24f).toInt(),
                        style = TextStyle(color = DockerNetColors.TextSecondary.copy(alpha = alpha), fontSize = 11.sp, fontFamily = FontFamily.Monospace),
                    )
                }
            }
        }

        // Multi-Select Isolation Banner
        if (state.selectedNodeIds.size >= 2) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(DockerNetColors.Surface.copy(alpha = 0.95f))
                    .border(1.dp, DockerNetColors.CyanInternal.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${state.selectedNodeIds.size} gewählt", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = DockerNetColors.CyanInternal)
                Text(
                    text = if (state.isolateSelected) "Isoliert" else "Alle Links",
                    fontSize = 12.sp,
                    color = DockerNetColors.TextPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(DockerNetColors.CyanInternal.copy(alpha = 0.2f))
                        .clickable(onClick = onToggleIsolate)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Auswahl aufheben",
                    tint = DockerNetColors.RoseError,
                    modifier = Modifier.clickable(onClick = onClearSelection),
                )
            }
        }

        // Bottom-right controls: Fit + Touch Multi-Select
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SmallFloatingActionButton(
                onClick = onToggleMultiSelect,
                containerColor = if (state.multiSelectMode) DockerNetColors.CyanInternal.copy(alpha = 0.25f) else DockerNetColors.Surface,
                contentColor = if (state.multiSelectMode) DockerNetColors.CyanInternal else DockerNetColors.TextPrimary,
            ) {
                Icon(Icons.Default.Layers, contentDescription = "Mehrfachauswahl")
            }
            SmallFloatingActionButton(
                onClick = {
                    scale = 0.55f
                    pan = Offset(32f, 48f)
                },
                containerColor = DockerNetColors.Surface,
                contentColor = DockerNetColors.CyanInternal,
            ) {
                Icon(Icons.Default.CenterFocusStrong, contentDescription = "Ansicht zurücksetzen")
            }
        }
    }
}

private fun DrawScope.drawSafeText(
    textMeasurer: TextMeasurer,
    text: String,
    topLeft: Offset,
    maxWidthPx: Int,
    style: TextStyle,
) {
    val layoutResult = textMeasurer.measure(
        text = text,
        style = style,
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
        constraints = Constraints(maxWidth = maxWidthPx.coerceAtLeast(1)),
    )
    drawText(
        textLayoutResult = layoutResult,
        topLeft = topLeft,
    )
}
