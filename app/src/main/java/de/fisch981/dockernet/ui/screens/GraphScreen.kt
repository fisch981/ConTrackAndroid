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
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.LabelOff
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.fisch981.dockernet.data.ConnectionEdge
import de.fisch981.dockernet.data.WellKnownPorts
import de.fisch981.dockernet.ui.InspectorTarget
import de.fisch981.dockernet.ui.TopologyUiState
import de.fisch981.dockernet.ui.theme.DockerNetColors
import kotlin.math.abs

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

private data class GraphLayout(
    val groups: List<PositionedGroup>,
    val boxes: Map<String, PositionedBox>,
    val bounds: Rect,
    val nodeWidthPx: Float,
)

private data class RoutedEdge(
    val edge: ConnectionEdge,
    val path: Path,
    val start: Offset,
    val end: Offset,
    val mid: Offset,
    val color: Color,
    val isHighlighted: Boolean,
    val isDimmed: Boolean,
    val label: String,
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
    val density = LocalDensity.current
    val fontScale = density.fontScale.coerceIn(1f, 1.4f)
    val textMeasurer = rememberTextMeasurer()

    var scale by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var hasAutoFitted by remember { mutableStateOf(false) }
    var showAllLabels by remember { mutableStateOf(false) }

    val layout = remember(state.filtered, density) {
        with(density) {
            val groups = mutableListOf<PositionedGroup>()
            val boxes = mutableMapOf<String, PositionedBox>()

            val nodeW = 196.dp.toPx()
            val nodeH = (66f * fontScale).dp.toPx()
            val extW = 186.dp.toPx()
            val extH = (56f * fontScale).dp.toPx()
            val padX = 14.dp.toPx()
            val padTop = (34f * fontScale).dp.toPx()
            val padBottom = 14.dp.toPx()
            val colGap = 24.dp.toPx()
            val rowGap = 14.dp.toPx()
            val groupGap = 22.dp.toPx()
            val corridorW = 140.dp.toPx()
            val extGap = 12.dp.toPx()
            val startX = 16.dp.toPx()
            val startY = 20.dp.toPx()

            var cursorY = startY
            var maxRight = startX + nodeW

            state.filtered.groups.forEach { (groupName, members) ->
                val cols = if (members.size <= 2) members.size.coerceAtLeast(1) else 2
                val rows = (members.size + cols - 1) / cols
                val gW = padX * 2f + cols * nodeW + (cols - 1).coerceAtLeast(0) * colGap
                val gH = padTop + padBottom + rows * nodeH + (rows - 1).coerceAtLeast(0) * rowGap

                groups.add(
                    PositionedGroup(
                        name = groupName,
                        rect = Rect(startX, cursorY, startX + gW, cursorY + gH),
                        count = members.size,
                    )
                )
                maxRight = maxOf(maxRight, startX + gW)

                members.forEachIndexed { idx, c ->
                    val col = idx % cols
                    val row = idx / cols
                    val x = startX + padX + col * (nodeW + colGap)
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
                cursorY += gH + groupGap
            }

            // Barycenter sort external nodes by average Y of connected source containers
            val sortedExternals = state.filtered.externals.sortedWith(
                compareBy<de.fisch981.dockernet.data.ExternalNode> { ext ->
                    val connectedYs = state.filtered.edges
                        .filter { it.isExternal && it.target == ext.id }
                        .mapNotNull { boxes[it.source]?.rect?.center?.y }
                    if (connectedYs.isEmpty()) Float.MAX_VALUE else connectedYs.average().toFloat()
                }.thenBy { it.hostname ?: it.ip }
            )

            val extX = maxRight + corridorW
            var extY = startY
            sortedExternals.forEach { ext ->
                val formattedPorts = ext.ports.distinct().take(3).joinToString(", ") { port ->
                    val svc = WellKnownPorts.getServiceName("tcp", port)
                    if (svc != null) ":$port $svc" else ":$port"
                }
                val hasDistinctHost = !ext.hostname.isNullOrBlank() && ext.hostname != ext.ip
                val title = if (hasDistinctHost) ext.hostname!! else ext.ip
                val subtitle = if (hasDistinctHost) {
                    if (formattedPorts.isNotEmpty()) "${ext.ip} • $formattedPorts" else ext.ip
                } else {
                    formattedPorts.ifEmpty { if (ext.isPrivate) "LAN / Privat" else "Extern" }
                }

                boxes[ext.id] = PositionedBox(
                    id = ext.id,
                    rect = Rect(extX, extY, extX + extW, extY + extH),
                    title = title,
                    subtitle = subtitle,
                    isExternal = true,
                    isActive = ext.isActive,
                    isPrivate = ext.isPrivate,
                )
                extY += extH + extGap
            }

            var minLeft = Float.MAX_VALUE
            var minTop = Float.MAX_VALUE
            var boundsRight = Float.MIN_VALUE
            var boundsBottom = Float.MIN_VALUE

            groups.forEach { g ->
                minLeft = minOf(minLeft, g.rect.left)
                minTop = minOf(minTop, g.rect.top)
                boundsRight = maxOf(boundsRight, g.rect.right)
                boundsBottom = maxOf(boundsBottom, g.rect.bottom)
            }
            boxes.values.forEach { b ->
                minLeft = minOf(minLeft, b.rect.left)
                minTop = minOf(minTop, b.rect.top)
                boundsRight = maxOf(boundsRight, b.rect.right)
                boundsBottom = maxOf(boundsBottom, b.rect.bottom)
            }

            val bounds = if (minLeft == Float.MAX_VALUE) {
                Rect.Zero
            } else {
                Rect(minLeft, minTop, boundsRight, boundsBottom)
            }

            GraphLayout(
                groups = groups,
                boxes = boxes,
                bounds = bounds,
                nodeWidthPx = nodeW,
            )
        }
    }

    fun fitToScreen() {
        val bounds = layout.bounds
        if (canvasSize.width <= 0 || canvasSize.height <= 0 || bounds.isEmpty) return
        val padPx = with(density) { 16.dp.toPx() }
        val availW = (canvasSize.width - padPx * 2f).coerceAtLeast(1f)
        val newScale = (availW / bounds.width.coerceAtLeast(1f)).coerceIn(0.32f, 1.15f)
        val scaledW = bounds.width * newScale
        val offsetX = (canvasSize.width - scaledW) / 2f - bounds.left * newScale
        val offsetY = padPx - bounds.top * newScale
        scale = newScale
        pan = Offset(offsetX, offsetY)
    }

    LaunchedEffect(canvasSize, layout.bounds) {
        if (!hasAutoFitted && canvasSize.width > 0 && !layout.bounds.isEmpty) {
            fitToScreen()
            hasAutoFitted = true
        }
    }

    val highlightedNodeIds = remember(state.selectedNodeIds, state.filtered.searchMatchedIds, state.inspectorTarget) {
        buildSet {
            addAll(state.selectedNodeIds)
            addAll(state.filtered.searchMatchedIds)
            when (val target = state.inspectorTarget) {
                is InspectorTarget.Container -> add(target.node.id)
                is InspectorTarget.External -> add(target.node.id)
                else -> {}
            }
        }
    }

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
                .onSizeChanged { canvasSize = it }
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, panChange, zoomChange, _ ->
                        val newScale = (scale * zoomChange).coerceIn(0.22f, 2.5f)
                        val ratio = newScale / scale
                        pan = centroid - (centroid - pan) * ratio + panChange
                        scale = newScale
                    }
                }
                .pointerInput(layout, state.multiSelectMode) {
                    detectTapGestures { tapOffset ->
                        val world = Offset((tapOffset.x - pan.x) / scale, (tapOffset.y - pan.y) / scale)
                        val hitBox = layout.boxes.values.firstOrNull { it.rect.contains(world) }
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
            val groupCorner = CornerRadius(12.dp.toPx(), 12.dp.toPx())
            val cardCorner = CornerRadius(10.dp.toPx(), 10.dp.toPx())
            val groupHeaderPadX = 14.dp.toPx()
            val groupHeaderPadY = 10.dp.toPx()
            val dotRadius = 3.5.dp.toPx()
            val endpointRadius = 2.5.dp.toPx()
            val cardDotX = 12.dp.toPx()
            val cardTitleX = 22.dp.toPx()
            val cardSubtitleX = 12.dp.toPx()
            val cardTitlePadRight = 10.dp.toPx()
            val cardSubPadRight = 10.dp.toPx()
            val containerDotY = (19f * fontScale).dp.toPx()
            val containerTitleY = (10f * fontScale).dp.toPx()
            val containerSubY = (36f * fontScale).dp.toPx()
            val extDotY = (17f * fontScale).dp.toPx()
            val extTitleY = (8f * fontScale).dp.toPx()
            val extSubY = (30f * fontScale).dp.toPx()
            val normalStrokePx = 1.1.dp.toPx()
            val highlightStrokePx = 2.2.dp.toPx()
            val borderStrokePx = 1.dp.toPx()
            val highlightBorderPx = 2.dp.toPx()
            val dashActive = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()), 0f)
            val dashHist = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()), 0f)
            val labelPadX = 5.dp.toPx()
            val labelPadY = 2.dp.toPx()
            val labelMarginPx = 4.dp.toPx()
            val labelBorderPx = 1.dp.toPx()
            val labelCorner = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            val maxLabelWidthPx = 140.dp.toPx().toInt()
            val bowOffsetBase = 36.dp.toPx()

            val hasHighlight = highlightedNodeIds.isNotEmpty()
            val routedEdges = buildList {
                state.filtered.edges.forEachIndexed { idx, edge ->
                    val src = layout.boxes[edge.source]?.rect ?: return@forEachIndexed
                    val dst = layout.boxes[edge.target]?.rect ?: return@forEachIndexed

                    val edgeColor = when {
                        edge.isActive && edge.isExternal -> DockerNetColors.PinkExternal
                        edge.isActive -> DockerNetColors.CyanInternal
                        edge.isExternal -> DockerNetColors.AmberAccent
                        else -> DockerNetColors.IndigoHist
                    }

                    val incident = edge.source in highlightedNodeIds || edge.target in highlightedNodeIds
                    val isHighlighted = hasHighlight && incident
                    val isDimmed = hasHighlight && !incident

                    val start: Offset
                    val end: Offset
                    val c1: Offset
                    val c2: Offset

                    if (edge.isExternal) {
                        start = Offset(src.right, src.center.y)
                        end = Offset(dst.left, dst.center.y)
                        val dx = abs(end.x - start.x) * 0.45f
                        c1 = Offset(start.x + dx, start.y)
                        c2 = Offset(end.x - dx, end.y)
                    } else {
                        when {
                            dst.left >= src.right -> {
                                start = Offset(src.right, src.center.y)
                                end = Offset(dst.left, dst.center.y)
                                val dx = abs(end.x - start.x) * 0.45f
                                c1 = Offset(start.x + dx, start.y)
                                c2 = Offset(end.x - dx, end.y)
                            }
                            src.left >= dst.right -> {
                                start = Offset(src.left, src.center.y)
                                end = Offset(dst.right, dst.center.y)
                                val dx = abs(start.x - end.x) * 0.45f
                                c1 = Offset(start.x - dx, start.y)
                                c2 = Offset(end.x + dx, end.y)
                            }
                            abs(src.center.x - dst.center.x) < layout.nodeWidthPx * 0.6f -> {
                                val goDown = dst.center.y >= src.center.y
                                start = Offset(src.center.x, if (goDown) src.bottom else src.top)
                                end = Offset(dst.center.x, if (goDown) dst.top else dst.bottom)
                                val dy = abs(end.y - start.y) * 0.45f
                                c1 = Offset(start.x, start.y + if (goDown) dy else -dy)
                                c2 = Offset(end.x, end.y + if (goDown) -dy else dy)
                            }
                            else -> {
                                val useRight = src.center.x >= dst.center.x
                                val bow = bowOffsetBase + (idx % 3) * 12.dp.toPx()
                                if (useRight) {
                                    start = Offset(src.right, src.center.y)
                                    end = Offset(dst.right, dst.center.y)
                                    c1 = Offset(start.x + bow, start.y)
                                    c2 = Offset(end.x + bow, end.y)
                                } else {
                                    start = Offset(src.left, src.center.y)
                                    end = Offset(dst.left, dst.center.y)
                                    c1 = Offset(start.x - bow, start.y)
                                    c2 = Offset(end.x - bow, end.y)
                                }
                            }
                        }
                    }

                    val path = Path().apply {
                        moveTo(start.x, start.y)
                        cubicTo(c1.x, c1.y, c2.x, c2.y, end.x, end.y)
                    }
                    val mid = Offset(
                        x = 0.125f * start.x + 0.375f * c1.x + 0.375f * c2.x + 0.125f * end.x,
                        y = 0.125f * start.y + 0.375f * c1.y + 0.375f * c2.y + 0.125f * end.y,
                    )
                    val svc = WellKnownPorts.getServiceName(edge.protocol, edge.targetPort)
                    val label = "${edge.protocol.uppercase()} :${edge.targetPort}" + (if (svc != null) " $svc" else "")

                    add(
                        RoutedEdge(
                            edge = edge,
                            path = path,
                            start = start,
                            end = end,
                            mid = mid,
                            color = edgeColor,
                            isHighlighted = isHighlighted,
                            isDimmed = isDimmed,
                            label = label,
                        )
                    )
                }
            }

            withTransform({
                translate(pan.x, pan.y)
                scale(scale, scale, Offset.Zero)
            }) {
                // 1. Draw groups
                layout.groups.forEach { g ->
                    drawRoundRect(
                        color = DockerNetColors.Surface.copy(alpha = 0.65f),
                        topLeft = g.rect.topLeft,
                        size = g.rect.size,
                        cornerRadius = groupCorner,
                    )
                    drawRoundRect(
                        color = DockerNetColors.Border,
                        topLeft = g.rect.topLeft,
                        size = g.rect.size,
                        cornerRadius = groupCorner,
                        style = Stroke(width = borderStrokePx),
                    )
                    drawSafeText(
                        textMeasurer = textMeasurer,
                        text = "${g.name} (${g.count})",
                        topLeft = Offset(g.rect.left + groupHeaderPadX, g.rect.top + groupHeaderPadY),
                        maxWidthPx = (g.rect.width - groupHeaderPadX * 2f).toInt(),
                        style = TextStyle(
                            color = DockerNetColors.CyanInternal,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        ),
                    )
                }

                // 2. Draw non-highlighted edges before nodes
                routedEdges.filter { !it.isHighlighted }.forEach { re ->
                    val alpha = when {
                        re.isDimmed -> 0.12f
                        re.edge.isExternal && re.edge.isActive -> 0.42f
                        re.edge.isExternal -> 0.24f
                        re.edge.isActive -> 0.70f
                        else -> 0.40f
                    }
                    val effect = if (re.edge.isActive) dashActive else dashHist
                    drawPath(
                        path = re.path,
                        color = re.color.copy(alpha = alpha),
                        style = Stroke(width = normalStrokePx, cap = StrokeCap.Round, pathEffect = effect),
                    )
                    drawCircle(color = re.color.copy(alpha = alpha), radius = endpointRadius, center = re.start)
                    drawCircle(color = re.color.copy(alpha = alpha), radius = endpointRadius, center = re.end)
                }

                // 3. Draw highlighted/incident edges
                routedEdges.filter { it.isHighlighted }.forEach { re ->
                    val effect = if (re.edge.isActive) dashActive else dashHist
                    drawPath(
                        path = re.path,
                        color = re.color.copy(alpha = 0.95f),
                        style = Stroke(width = highlightStrokePx, cap = StrokeCap.Round, pathEffect = effect),
                    )
                    drawCircle(color = re.color.copy(alpha = 0.95f), radius = endpointRadius * 1.25f, center = re.start)
                    drawCircle(color = re.color.copy(alpha = 0.95f), radius = endpointRadius * 1.25f, center = re.end)
                }

                // 4. Draw container & external nodes
                layout.boxes.values.forEach { box ->
                    val isSelected = box.id in state.selectedNodeIds
                    val isSearchMatch = box.id in state.filtered.searchMatchedIds
                    val isInspected = when (val target = state.inspectorTarget) {
                        is InspectorTarget.Container -> target.node.id == box.id
                        is InspectorTarget.External -> target.node.id == box.id
                        else -> false
                    }
                    val dimmed = (isIsolating && !isSelected) || (hasSearch && !isSearchMatch)
                    val alpha = if (dimmed) 0.25f else 1f

                    val borderColor = when {
                        isSearchMatch -> DockerNetColors.AmberAccent
                        isSelected || isInspected -> DockerNetColors.CyanInternal
                        box.isExternal && !box.isActive -> DockerNetColors.AmberAccent.copy(alpha = 0.6f)
                        box.isExternal && box.isPrivate -> DockerNetColors.AmberAccent
                        box.isExternal -> DockerNetColors.PinkExternal
                        else -> DockerNetColors.Border
                    }

                    drawRoundRect(
                        color = DockerNetColors.Card.copy(alpha = alpha),
                        topLeft = box.rect.topLeft,
                        size = box.rect.size,
                        cornerRadius = cardCorner,
                    )
                    drawRoundRect(
                        color = borderColor.copy(alpha = alpha),
                        topLeft = box.rect.topLeft,
                        size = box.rect.size,
                        cornerRadius = cardCorner,
                        style = Stroke(width = if (isSearchMatch || isSelected || isInspected) highlightBorderPx else borderStrokePx),
                    )

                    val dotColor = when {
                        box.isExternal -> DockerNetColors.PinkExternal
                        box.isActive -> DockerNetColors.EmeraldLive
                        else -> DockerNetColors.AmberAccent
                    }

                    val dotY = if (box.isExternal) extDotY else containerDotY
                    val titleY = if (box.isExternal) extTitleY else containerTitleY
                    val subY = if (box.isExternal) extSubY else containerSubY

                    drawCircle(
                        color = dotColor.copy(alpha = alpha),
                        radius = dotRadius,
                        center = Offset(box.rect.left + cardDotX, box.rect.top + dotY),
                    )

                    drawSafeText(
                        textMeasurer = textMeasurer,
                        text = box.title,
                        topLeft = Offset(box.rect.left + cardTitleX, box.rect.top + titleY),
                        maxWidthPx = (box.rect.width - cardTitleX - cardTitlePadRight).toInt(),
                        style = TextStyle(
                            color = DockerNetColors.TextPrimary.copy(alpha = alpha),
                            fontSize = if (box.isExternal) 11.5.sp else 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )

                    drawSafeText(
                        textMeasurer = textMeasurer,
                        text = box.subtitle,
                        topLeft = Offset(box.rect.left + cardSubtitleX, box.rect.top + subY),
                        maxWidthPx = (box.rect.width - cardSubtitleX - cardSubPadRight).toInt(),
                        style = TextStyle(
                            color = DockerNetColors.TextSecondary.copy(alpha = alpha),
                            fontSize = if (box.isExternal) 9.5.sp else 10.sp,
                            fontFamily = FontFamily.Monospace,
                        ),
                    )
                }

                // 5. Draw collision-free edge label pills after nodes
                val placedLabelRects = mutableListOf<Rect>()
                val orderedForLabels = routedEdges.sortedByDescending { it.isHighlighted }
                orderedForLabels.forEach { re ->
                    val shouldShow = re.isHighlighted ||
                        showAllLabels ||
                        (!re.edge.isExternal && scale >= 0.65f) ||
                        (re.edge.isExternal && scale >= 1.05f)
                    if (!shouldShow || re.isDimmed) return@forEach

                    val labelStyle = TextStyle(
                        color = re.color,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = FontFamily.Monospace,
                    )
                    val measured = textMeasurer.measure(
                        text = re.label,
                        style = labelStyle,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1,
                        constraints = Constraints(maxWidth = maxLabelWidthPx.coerceAtLeast(1)),
                    )
                    val pillW = measured.size.width + labelPadX * 2f
                    val pillH = measured.size.height + labelPadY * 2f
                    val pillRect = Rect(
                        left = re.mid.x - pillW / 2f,
                        top = re.mid.y - pillH / 2f,
                        right = re.mid.x + pillW / 2f,
                        bottom = re.mid.y + pillH / 2f,
                    )

                    val inflated = pillRect.inflate(labelMarginPx)
                    if (placedLabelRects.any { it.overlaps(inflated) }) {
                        return@forEach
                    }
                    placedLabelRects.add(pillRect)

                    drawRoundRect(
                        color = DockerNetColors.CanvasBg.copy(alpha = 0.92f),
                        topLeft = pillRect.topLeft,
                        size = pillRect.size,
                        cornerRadius = labelCorner,
                    )
                    drawRoundRect(
                        color = re.color.copy(alpha = 0.55f),
                        topLeft = pillRect.topLeft,
                        size = pillRect.size,
                        cornerRadius = labelCorner,
                        style = Stroke(width = labelBorderPx),
                    )
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(pillRect.left + labelPadX, pillRect.top + labelPadY),
                    )
                }
            }
        }

        // Top-left subtle stats pill
        Text(
            text = "${state.filtered.containers.size} Container • ${state.filtered.externals.size} Extern • ${state.filtered.edges.size} Links",
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            color = DockerNetColors.TextSecondary,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(DockerNetColors.Surface.copy(alpha = 0.85f))
                .border(1.dp, DockerNetColors.Border, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )

        // Multi-Select Isolation Banner
        if (state.selectedNodeIds.size >= 2) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 40.dp)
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

        // Bottom-right controls: Labels Toggle + Touch Multi-Select + Fit to Screen
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SmallFloatingActionButton(
                onClick = { showAllLabels = !showAllLabels },
                containerColor = if (showAllLabels) DockerNetColors.CyanInternal.copy(alpha = 0.25f) else DockerNetColors.Surface,
                contentColor = if (showAllLabels) DockerNetColors.CyanInternal else DockerNetColors.TextSecondary,
            ) {
                Icon(
                    imageVector = if (showAllLabels) Icons.Default.Label else Icons.Default.LabelOff,
                    contentDescription = "Verbindungs-Labels ein/aus",
                )
            }
            SmallFloatingActionButton(
                onClick = onToggleMultiSelect,
                containerColor = if (state.multiSelectMode) DockerNetColors.CyanInternal.copy(alpha = 0.25f) else DockerNetColors.Surface,
                contentColor = if (state.multiSelectMode) DockerNetColors.CyanInternal else DockerNetColors.TextPrimary,
            ) {
                Icon(Icons.Default.Layers, contentDescription = "Mehrfachauswahl")
            }
            SmallFloatingActionButton(
                onClick = { fitToScreen() },
                containerColor = DockerNetColors.Surface,
                contentColor = DockerNetColors.CyanInternal,
            ) {
                Icon(Icons.Default.CenterFocusStrong, contentDescription = "Ansicht einpassen")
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
