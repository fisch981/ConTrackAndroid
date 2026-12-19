package de.fisch981.contrack.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.text.TextLayoutResult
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
import de.fisch981.contrack.data.ConnectionEdge
import de.fisch981.contrack.data.ContainerNode
import de.fisch981.contrack.data.GroupByMode
import de.fisch981.contrack.data.WellKnownPorts
import de.fisch981.contrack.ui.InspectorTarget
import de.fisch981.contrack.ui.TopologyFilterEngine
import de.fisch981.contrack.ui.TopologyUiState
import de.fisch981.contrack.ui.theme.ConTrackColors
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

private data class PositionedBox(
    val id: String,
    val rect: Rect,
    val title: String,
    val subtitle: String,
    val isExternal: Boolean,
    val isActive: Boolean,
    val isPrivate: Boolean,
    val isTailscale: Boolean = false,
)

private data class PositionedGroup(
    val name: String,
    val rect: Rect,
    val count: Int,
)

private data class GraphGeometry(
    val groups: List<PositionedGroup>,
    val boxRects: Map<String, Rect>,
    val bounds: Rect,
    val nodeWidthPx: Float,
    val maxContainerRightPx: Float,
    val extLeftPx: Float,
    val nodeGroupById: Map<String, String>,
    val groupColByName: Map<String, Int>,
    val corridorXAfterCol: Map<Int, Float>,
)

private data class GraphLayout(
    val groups: List<PositionedGroup>,
    val boxes: Map<String, PositionedBox>,
    val bounds: Rect,
    val nodeWidthPx: Float,
    val maxContainerRightPx: Float,
    val extLeftPx: Float,
)

private enum class HandleSide { LEFT, RIGHT, TOP, BOTTOM }

private data class EdgeSpec(
    val index: Int,
    val edge: ConnectionEdge,
    val srcRect: Rect,
    val dstRect: Rect,
    val srcSide: HandleSide,
    val dstSide: HandleSide,
    val color: Color,
    val isHighlighted: Boolean,
    val isDimmed: Boolean,
    val label: String,
)

private data class EdgeLabelVisual(
    val layoutResult: TextLayoutResult,
    val bg: Color,
    val border: Color,
)

private data class RoutedEdge(
    val edge: ConnectionEdge,
    val path: Path,
    val points: List<Offset>,
    val bounds: Rect,
    val start: Offset,
    val end: Offset,
    val mid: Offset,
    val color: Color,
    val isHighlighted: Boolean,
    val isDimmed: Boolean,
    val label: String,
)

private fun distancePointToSegment(p: Offset, a: Offset, b: Offset): Float {
    val abX = b.x - a.x
    val abY = b.y - a.y
    val lenSq = abX * abX + abY * abY
    if (lenSq <= 0.0001f) return hypot(p.x - a.x, p.y - a.y)
    val t = (((p.x - a.x) * abX + (p.y - a.y) * abY) / lenSq).coerceIn(0f, 1f)
    val projX = a.x + t * abX
    val projY = a.y + t * abY
    return hypot(p.x - projX, p.y - projY)
}

private fun distancePointToPolyline(p: Offset, points: List<Offset>): Float {
    if (points.isEmpty()) return Float.MAX_VALUE
    if (points.size == 1) return hypot(p.x - points[0].x, p.y - points[0].y)
    var best = Float.MAX_VALUE
    for (i in 0 until points.size - 1) {
        val d = distancePointToSegment(p, points[i], points[i + 1])
        if (d < best) best = d
    }
    return best
}

private data class LayerAssignment(
    val layers: Map<String, Int>,
    val isolated: Set<String>,
)

private fun assignTopologicalLayers(
    nodeIds: List<String>,
    edges: List<ConnectionEdge>,
): LayerAssignment {
    val idSet = nodeIds.toHashSet()
    val outMap = nodeIds.associateWith { linkedSetOf<String>() }
    val inMap = nodeIds.associateWith { linkedSetOf<String>() }

    for (e in edges) {
        if (e.isExternal || e.source == e.target) continue
        if (e.source !in idSet || e.target !in idSet) continue
        outMap[e.source]?.add(e.target)
        inMap[e.target]?.add(e.source)
    }

    val isolated = linkedSetOf<String>()
    val connected = mutableListOf<String>()
    for (id in nodeIds) {
        if (outMap[id].isNullOrEmpty() && inMap[id].isNullOrEmpty()) {
            isolated.add(id)
        } else {
            connected.add(id)
        }
    }

    val layers = linkedMapOf<String, Int>()
    val remaining = connected.toMutableSet()
    val resolvedIn = connected.associateWith { inMap[it]?.size ?: 0 }.toMutableMap()

    var safety = connected.size + 2
    while (remaining.isNotEmpty() && safety-- > 0) {
        var roots = remaining.filter { (resolvedIn[it] ?: 0) <= 0 }
        if (roots.isEmpty()) {
            val best = remaining.sortedWith(
                compareByDescending<String> { (outMap[it]?.size ?: 0) - (resolvedIn[it] ?: 0) }
                    .thenBy { it }
            ).first()
            roots = listOf(best)
        }

        for (r in roots) {
            remaining.remove(r)
            var maxParentLayer = -1
            for (p in inMap[r].orEmpty()) {
                val pl = layers[p]
                if (pl != null && pl > maxParentLayer) {
                    maxParentLayer = pl
                }
            }
            layers[r] = maxParentLayer + 1
            for (child in outMap[r].orEmpty()) {
                if (child in remaining) {
                    resolvedIn[child] = (resolvedIn[child] ?: 1) - 1
                }
            }
        }
    }

    return LayerAssignment(layers = layers, isolated = isolated)
}

private fun orderLayersByBarycenter(
    nodeIds: List<String>,
    layers: Map<String, Int>,
    edges: List<ConnectionEdge>,
): List<MutableList<String>> {
    val maxLayer = layers.values.maxOrNull() ?: 0
    val columns = List(maxLayer + 1) { mutableListOf<String>() }
    for (id in nodeIds) {
        val l = layers[id] ?: continue
        columns[l].add(id)
    }
    columns.forEach { it.sort() }

    val neighbors = nodeIds.associateWith { mutableListOf<String>() }
    for (e in edges) {
        if (e.isExternal) continue
        if (e.source in layers && e.target in layers) {
            neighbors[e.source]?.add(e.target)
            neighbors[e.target]?.add(e.source)
        }
    }

    val indexOf = mutableMapOf<String, Int>()
    fun refreshIndices() {
        indexOf.clear()
        columns.forEach { col ->
            col.forEachIndexed { idx, id -> indexOf[id] = idx }
        }
    }
    refreshIndices()

    for (sweep in 0 until 4) {
        val forward = sweep % 2 == 0
        val layerRange = if (forward) 1 until columns.size else (columns.size - 2) downTo 0
        val step = if (forward) 1 else -1

        for (l in layerRange) {
            val adjLayer = l - step
            val col = columns[l]
            if (col.size <= 1) continue

            col.sortWith { a, b ->
                fun avg(id: String): Float {
                    val adj = neighbors[id].orEmpty().filter { layers[it] == adjLayer }
                    if (adj.isEmpty()) return (indexOf[id] ?: 0).toFloat()
                    return adj.sumOf { indexOf[it] ?: 0 }.toFloat() / adj.size
                }
                val diff = avg(a) - avg(b)
                if (abs(diff) > 0.001f) diff.compareTo(0f) else a.compareTo(b)
            }
            refreshIndices()
        }
    }

    return columns
}

private fun buildRoundedOrthogonalPath(
    rawPoints: List<Offset>,
    cornerRadius: Float,
): Pair<Path, Offset> {
    val points = mutableListOf<Offset>()
    for (p in rawPoints) {
        val prev = points.lastOrNull()
        if (prev == null || abs(prev.x - p.x) > 0.5f || abs(prev.y - p.y) > 0.5f) {
            points.add(p)
        }
    }

    val path = Path()
    if (points.isEmpty()) return path to Offset.Zero
    if (points.size == 1) {
        path.moveTo(points[0].x, points[0].y)
        return path to points[0]
    }

    path.moveTo(points[0].x, points[0].y)
    for (i in 1 until points.size - 1) {
        val prev = points[i - 1]
        val curr = points[i]
        val next = points[i + 1]

        val dx1 = curr.x - prev.x
        val dy1 = curr.y - prev.y
        val dx2 = next.x - curr.x
        val dy2 = next.y - curr.y
        val d1 = hypot(dx1, dy1)
        val d2 = hypot(dx2, dy2)
        if (d1 < 0.5f || d2 < 0.5f) continue
        if (abs(dx1 * dy2 - dy1 * dx2) < 0.5f) continue

        val r = min(cornerRadius, min(d1, d2) / 2f)
        if (r > 0.5f) {
            val pBefore = Offset(
                curr.x - dx1 / d1 * r,
                curr.y - dy1 / d1 * r,
            )
            val pAfter = Offset(
                curr.x + dx2 / d2 * r,
                curr.y + dy2 / d2 * r,
            )
            path.lineTo(pBefore.x, pBefore.y)
            path.quadraticBezierTo(curr.x, curr.y, pAfter.x, pAfter.y)
        } else {
            path.lineTo(curr.x, curr.y)
        }
    }
    path.lineTo(points.last().x, points.last().y)

    // Midpoint on the central horizontal/detour segment for crisp label placement
    val midPoint = when {
        points.size >= 6 -> Offset(
            (points[2].x + points[3].x) / 2f,
            (points[2].y + points[3].y) / 2f,
        )
        points.size >= 4 -> Offset(
            (points[1].x + points[2].x) / 2f,
            (points[1].y + points[2].y) / 2f,
        )
        points.size == 3 -> Offset(
            (points[0].x + points[2].x) / 2f,
            (points[0].y + points[2].y) / 2f,
        )
        else -> Offset(
            (points[0].x + points[1].x) / 2f,
            (points[0].y + points[1].y) / 2f,
        )
    }
    return path to midPoint
}

@Composable
fun GraphScreen(
    state: TopologyUiState,
    onGroupByChange: (GroupByMode) -> Unit,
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
    var focusedNodeId by remember { mutableStateOf<String?>(null) }
    var focusedEdgeId by remember { mutableStateOf<String?>(null) }

    val geometry = remember(state.filtered.structureKey, state.groupBy, density) {
        with(density) {
            val groups = mutableListOf<PositionedGroup>()
            val boxRects = mutableMapOf<String, Rect>()
            val nodeGroupById = mutableMapOf<String, String>()
            val groupColByName = mutableMapOf<String, Int>()
            val corridorXAfterCol = mutableMapOf<Int, Float>()

            val nodeW = 192.dp.toPx()
            val nodeH = (64f * fontScale).dp.toPx()
            val extW = 186.dp.toPx()
            val extH = (56f * fontScale).dp.toPx()
            val colGap = 64.dp.toPx()
            val rowGap = 18.dp.toPx()
            val padX = 16.dp.toPx()
            val padTop = (34f * fontScale).dp.toPx()
            val padBottom = 16.dp.toPx()
            val groupGapX = 96.dp.toPx()
            val groupGapY = 24.dp.toPx()
            val corridorW = 130.dp.toPx()
            val extGap = 14.dp.toPx()
            val startX = 16.dp.toPx()
            val startY = 20.dp.toPx()

            val visibleContainers = state.filtered.containers
            val containerById = visibleContainers.associateBy { it.id }
            val allEdges = state.filtered.edges
            var maxRight = startX + nodeW

            if (state.groupBy == GroupByMode.FLAT) {
                val allIds = visibleContainers.map { it.id }
                val (layers, isolated) = assignTopologicalLayers(allIds, allEdges)
                val columns = orderLayersByBarycenter(allIds, layers, allEdges)

                var maxColHeight = startY
                if (columns.any { it.isNotEmpty() }) {
                    columns.forEachIndexed { colIdx, col ->
                        val x = startX + colIdx * (nodeW + colGap)
                        maxRight = maxOf(maxRight, x + nodeW)
                        col.forEachIndexed { rowIdx, cid ->
                            val y = startY + rowIdx * (nodeH + rowGap)
                            boxRects[cid] = Rect(x, y, x + nodeW, y + nodeH)
                            maxColHeight = maxOf(maxColHeight, y + nodeH)
                        }
                    }
                }

                val isoList = isolated.sortedBy { containerById[it]?.name ?: it }
                val isoCols = max(1, min(3, columns.count { it.isNotEmpty() }.coerceAtLeast(2)))
                val isoBaseY = if (maxColHeight > startY) maxColHeight + rowGap else startY
                isoList.forEachIndexed { idx, cid ->
                    val col = idx % isoCols
                    val row = idx / isoCols
                    val x = startX + col * (nodeW + colGap)
                    val y = isoBaseY + row * (nodeH + rowGap)
                    maxRight = maxOf(maxRight, x + nodeW)
                    boxRects[cid] = Rect(x, y, x + nodeW, y + nodeH)
                }
            } else {
                val grouped = state.filtered.groups
                val groupNames = grouped.keys.toList()
                val groupLocalOffsets = mutableMapOf<String, Map<String, Offset>>()
                val groupSizes = mutableMapOf<String, Pair<Float, Float>>()

                for ((gName, members) in grouped) {
                    val memberIds = members.map { it.id }
                    val memberSet = memberIds.toHashSet()
                    val internalEdges = allEdges.filter {
                        !it.isExternal && it.source in memberSet && it.target in memberSet
                    }
                    val (layers, isolated) = assignTopologicalLayers(memberIds, internalEdges)
                    val columns = orderLayersByBarycenter(memberIds, layers, internalEdges)

                    val localMap = mutableMapOf<String, Offset>()
                    val nonEmptyCols = columns.filter { it.isNotEmpty() }
                    val colCount = nonEmptyCols.size
                    var maxActiveY = padTop

                    nonEmptyCols.forEachIndexed { colIdx, col ->
                        col.forEachIndexed { rowIdx, cid ->
                            val x = padX + colIdx * (nodeW + colGap)
                            val y = padTop + rowIdx * (nodeH + rowGap)
                            localMap[cid] = Offset(x, y)
                            maxActiveY = maxOf(maxActiveY, y + nodeH)
                        }
                    }

                    val rightwardOut = memberIds.associateWith { 0 }.toMutableMap()
                    val leftwardIn = memberIds.associateWith { 0 }.toMutableMap()
                    for (e in allEdges) {
                        if (e.source in memberSet && (e.isExternal || e.target !in memberSet)) {
                            rightwardOut[e.source] = (rightwardOut[e.source] ?: 0) + 1
                        }
                        if (!e.isExternal && e.target in memberSet && e.source !in memberSet) {
                            leftwardIn[e.target] = (leftwardIn[e.target] ?: 0) + 1
                        }
                    }

                    val isoList = isolated.sortedWith(
                        compareBy<String> { if ((rightwardOut[it] ?: 0) > 0) 1 else 0 }
                            .thenBy { rightwardOut[it] ?: 0 }
                            .thenByDescending { leftwardIn[it] ?: 0 }
                            .thenBy { containerById[it]?.name ?: it }
                    )

                    val isoCols = max(colCount, if (isoList.size <= 2) isoList.size else 2)
                    val isoStartY = if (colCount > 0) maxActiveY + rowGap else padTop
                    var maxBottomY = maxActiveY

                    isoList.forEachIndexed { idx, cid ->
                        val col = idx % max(1, isoCols)
                        val row = idx / max(1, isoCols)
                        val x = padX + col * (nodeW + colGap)
                        val y = isoStartY + row * (nodeH + rowGap)
                        localMap[cid] = Offset(x, y)
                        maxBottomY = maxOf(maxBottomY, y + nodeH)
                    }

                    val totalCols = max(1, isoCols)
                    val gW = padX * 2f + totalCols * nodeW + max(0, totalCols - 1) * colGap
                    val gH = maxBottomY + padBottom

                    groupLocalOffsets[gName] = localMap
                    groupSizes[gName] = gW to gH
                }

                // Condensed group-level DAG for left-to-right group columns
                val groupOut = groupNames.associateWith { linkedSetOf<String>() }
                val groupIn = groupNames.associateWith { linkedSetOf<String>() }
                for (e in allEdges) {
                    if (e.isExternal) continue
                    val srcC = containerById[e.source] ?: continue
                    val dstC = containerById[e.target] ?: continue
                    val gSrc = TopologyFilterEngine.getGroupKey(srcC, state.groupBy)
                    val gDst = TopologyFilterEngine.getGroupKey(dstC, state.groupBy)
                    if (gSrc != gDst) {
                        groupOut[gSrc]?.add(gDst)
                        groupIn[gDst]?.add(gSrc)
                    }
                }

                val groupCol = linkedMapOf<String, Int>()
                val remGroups = groupNames.toMutableSet()
                val remIn = groupNames.associateWith { groupIn[it]?.size ?: 0 }.toMutableMap()
                var gSafety = groupNames.size + 2
                while (remGroups.isNotEmpty() && gSafety-- > 0) {
                    var roots = remGroups.filter { (remIn[it] ?: 0) <= 0 }
                    if (roots.isEmpty()) {
                        roots = listOf(remGroups.maxBy { grouped[it]?.size ?: 0 })
                    }
                    for (r in roots) {
                        remGroups.remove(r)
                        var maxP = -1
                        for (p in groupIn[r].orEmpty()) {
                            val pl = groupCol[p]
                            if (pl != null && pl > maxP) maxP = pl
                        }
                        groupCol[r] = maxP + 1
                        for (child in groupOut[r].orEmpty()) {
                            if (child in remGroups) {
                                remIn[child] = (remIn[child] ?: 1) - 1
                            }
                        }
                    }
                }

                val maxGroupCol = groupCol.values.maxOrNull() ?: 0
                val groupCols = List(maxGroupCol + 1) { mutableListOf<String>() }
                for (g in groupNames) {
                    groupCols[groupCol[g] ?: 0].add(g)
                }

                val groupOrigins = mutableMapOf<String, Offset>()
                var cursorX = startX
                corridorXAfterCol[-1] = startX - groupGapX / 2f
                groupCols.forEachIndexed { colIdx, colGroups ->
                    if (colIdx == 0) {
                        colGroups.sortWith(
                            compareByDescending<String> { grouped[it]?.size ?: 0 }
                                .thenBy { it }
                        )
                    } else {
                        colGroups.sortWith { a, b ->
                            fun callerAvgY(gName: String): Float {
                                val ys = mutableListOf<Float>()
                                for (e in allEdges) {
                                    if (e.isExternal) continue
                                    val srcC = containerById[e.source] ?: continue
                                    val dstC = containerById[e.target] ?: continue
                                    if (TopologyFilterEngine.getGroupKey(dstC, state.groupBy) == gName) {
                                        val gSrc = TopologyFilterEngine.getGroupKey(srcC, state.groupBy)
                                        val gPos = groupOrigins[gSrc]
                                        val cPos = groupLocalOffsets[gSrc]?.get(srcC.id)
                                        if (gPos != null && cPos != null) {
                                            ys.add(gPos.y + cPos.y)
                                        }
                                    }
                                }
                                return if (ys.isEmpty()) Float.MAX_VALUE else ys.average().toFloat()
                            }
                            val diff = callerAvgY(a) - callerAvgY(b)
                            if (abs(diff) > 0.01f) diff.compareTo(0f) else a.compareTo(b)
                        }
                    }

                    var cursorY = startY
                    var colMaxWidth = 0f
                    for (gName in colGroups) {
                        val (gW, gH) = groupSizes[gName] ?: (320f to 200f)
                        val origin = Offset(cursorX, cursorY)
                        groupOrigins[gName] = origin
                        groupColByName[gName] = colIdx
                        groups.add(
                            PositionedGroup(
                                name = gName,
                                rect = Rect(origin.x, origin.y, origin.x + gW, origin.y + gH),
                                count = grouped[gName]?.size ?: 0,
                            )
                        )
                        for ((cid, local) in groupLocalOffsets[gName].orEmpty()) {
                            val x = origin.x + local.x
                            val y = origin.y + local.y
                            boxRects[cid] = Rect(x, y, x + nodeW, y + nodeH)
                            nodeGroupById[cid] = gName
                        }
                        cursorY += gH + groupGapY
                        colMaxWidth = maxOf(colMaxWidth, gW)
                    }

                    corridorXAfterCol[colIdx] = cursorX + colMaxWidth + groupGapX / 2f
                    maxRight = maxOf(maxRight, cursorX + colMaxWidth)
                    cursorX += colMaxWidth + groupGapX
                }
            }

            // Barycenter sort external nodes by caller Y
            val sortedExternals = state.filtered.externals.sortedWith(
                compareBy<de.fisch981.contrack.data.ExternalNode> { ext ->
                    val connectedYs = allEdges
                        .filter { it.isExternal && it.target == ext.id }
                        .mapNotNull { boxRects[it.source]?.center?.y }
                    if (connectedYs.isEmpty()) Float.MAX_VALUE else connectedYs.average().toFloat()
                }.thenBy { it.hostname ?: it.ip }
            )

            val extX = maxRight + corridorW
            var extY = startY
            sortedExternals.forEach { ext ->
                boxRects[ext.id] = Rect(extX, extY, extX + extW, extY + extH)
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
            boxRects.values.forEach { r ->
                minLeft = minOf(minLeft, r.left)
                minTop = minOf(minTop, r.top)
                boundsRight = maxOf(boundsRight, r.right)
                boundsBottom = maxOf(boundsBottom, r.bottom)
            }

            val bounds = if (minLeft == Float.MAX_VALUE) {
                Rect.Zero
            } else {
                Rect(minLeft, minTop, boundsRight, boundsBottom)
            }

            GraphGeometry(
                groups = groups,
                boxRects = boxRects,
                bounds = bounds,
                nodeWidthPx = nodeW,
                maxContainerRightPx = maxRight,
                extLeftPx = extX,
                nodeGroupById = nodeGroupById,
                groupColByName = groupColByName,
                corridorXAfterCol = corridorXAfterCol,
            )
        }
    }

    val layout = remember(geometry, state.filtered) {
        val boxes = HashMap<String, PositionedBox>(geometry.boxRects.size)
        for (c in state.filtered.containers) {
            val rect = geometry.boxRects[c.id] ?: continue
            val ip = c.networks.firstOrNull { it.networkName == c.primaryNetwork }?.ipAddress
                ?: c.networks.firstOrNull()?.ipAddress
                ?: "host"
            boxes[c.id] = PositionedBox(
                id = c.id,
                rect = rect,
                title = c.name,
                subtitle = "$ip • ${"%.1f".format(c.stats.cpuPercent)}%",
                isExternal = false,
                isActive = c.state.equals("running", ignoreCase = true),
                isPrivate = false,
            )
        }
        for (ext in state.filtered.externals) {
            val rect = geometry.boxRects[ext.id] ?: continue
            val formattedPorts = ext.ports.distinct().take(3).joinToString(", ") { port ->
                val svc = WellKnownPorts.getServiceName("tcp", port)
                if (svc != null) ":$port $svc" else ":$port"
            }
            val hasDistinctHost = !ext.hostname.isNullOrBlank() && ext.hostname != ext.ip
            val title = if (hasDistinctHost) ext.hostname!! else ext.ip
            val isTs = TopologyFilterEngine.isTailscaleNode(ext)
            val isLan = !isTs && ext.isPrivate
            val subtitle = if (hasDistinctHost) {
                if (formattedPorts.isNotEmpty()) "${ext.ip} • $formattedPorts" else ext.ip
            } else {
                formattedPorts.ifEmpty { if (isTs) "Tailscale" else if (isLan) "LAN / Privat" else "Extern" }
            }
            boxes[ext.id] = PositionedBox(
                id = ext.id,
                rect = rect,
                title = title,
                subtitle = subtitle,
                isExternal = true,
                isActive = ext.isActive,
                isPrivate = isLan,
                isTailscale = isTs,
            )
        }
        GraphLayout(
            groups = geometry.groups,
            boxes = boxes,
            bounds = geometry.bounds,
            nodeWidthPx = geometry.nodeWidthPx,
            maxContainerRightPx = geometry.maxContainerRightPx,
            extLeftPx = geometry.extLeftPx,
        )
    }

    LaunchedEffect(layout.boxes) {
        if (focusedNodeId != null && focusedNodeId !in layout.boxes) {
            focusedNodeId = null
        }
    }

    fun fitToScreen() {
        val bounds = layout.bounds
        if (canvasSize.width <= 0 || canvasSize.height <= 0 || bounds.isEmpty) return
        val padPx = with(density) { 16.dp.toPx() }
        val availW = (canvasSize.width - padPx * 2f).coerceAtLeast(1f)
        val newScale = (availW / bounds.width.coerceAtLeast(1f)).coerceIn(0.28f, 1.15f)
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

    LaunchedEffect(state.groupBy, state.groupInternet) {
        if (hasAutoFitted && canvasSize.width > 0 && !layout.bounds.isEmpty) {
            fitToScreen()
        }
    }

    val highlightedNodeIds = remember(
        state.selectedNodeIds,
        state.filtered.searchMatchedIds,
        focusedNodeId,
    ) {
        buildSet {
            addAll(state.selectedNodeIds)
            addAll(state.filtered.searchMatchedIds)
            focusedNodeId?.let { add(it) }
        }
    }

    LaunchedEffect(state.filtered.edges) {
        if (focusedEdgeId != null && state.filtered.edges.none { it.id == focusedEdgeId }) {
            focusedEdgeId = null
        }
    }

    val routedEdges = remember(geometry, state.filtered.edges, highlightedNodeIds, focusedEdgeId, density) {
        with(density) {
            val cornerRadiusPx = 10.dp.toPx()
            val portStepPx = 5.dp.toPx()
            val alignThresholdPx = 40.dp.toPx()
            val trackPadYPx = 8.dp.toPx()
            val topDetourBasePx = 20.dp.toPx()
            val topDetourStepPx = 12.dp.toPx()
            val corridorMarginPx = 14.dp.toPx()
            val hasHighlight = highlightedNodeIds.isNotEmpty() || focusedEdgeId != null

            val edgeSpecs = state.filtered.edges.mapIndexedNotNull { idx, edge ->
                val srcRect = geometry.boxRects[edge.source] ?: return@mapIndexedNotNull null
                val dstRect = geometry.boxRects[edge.target] ?: return@mapIndexedNotNull null

                val incident = edge.source in highlightedNodeIds || edge.target in highlightedNodeIds
                val isHighlighted = (focusedEdgeId != null && edge.id == focusedEdgeId) ||
                    (highlightedNodeIds.isNotEmpty() && incident)
                val isDimmed = hasHighlight && !isHighlighted

                val edgeColor = when {
                    edge.isActive && edge.isExternal -> if (isHighlighted) ConTrackColors.PinkExternalSelected else ConTrackColors.PinkExternal
                    edge.isActive -> if (isHighlighted) ConTrackColors.CyanInternalSelected else ConTrackColors.CyanInternal
                    edge.isExternal -> if (isHighlighted) ConTrackColors.AmberAccentSelected else ConTrackColors.AmberAccent
                    else -> if (isHighlighted) ConTrackColors.IndigoHistSelected else ConTrackColors.IndigoHist
                }

                val dx = dstRect.center.x - srcRect.center.x
                val dy = dstRect.center.y - srcRect.center.y
                val (srcSide, dstSide) = when {
                    edge.isExternal || dx > alignThresholdPx -> HandleSide.RIGHT to HandleSide.LEFT
                    abs(dx) <= alignThresholdPx -> if (dy >= 0f) HandleSide.BOTTOM to HandleSide.TOP else HandleSide.TOP to HandleSide.BOTTOM
                    else -> HandleSide.TOP to HandleSide.TOP
                }

                val svc = WellKnownPorts.getServiceName(edge.protocol, edge.targetPort)
                val label = "${edge.protocol.uppercase()} :${edge.targetPort}" + (if (svc != null) " $svc" else "")

                EdgeSpec(
                    index = idx,
                    edge = edge,
                    srcRect = srcRect,
                    dstRect = dstRect,
                    srcSide = srcSide,
                    dstSide = dstSide,
                    color = edgeColor,
                    isHighlighted = isHighlighted,
                    isDimmed = isDimmed,
                    label = label,
                )
            }

            val outSlots = mutableMapOf<Pair<String, HandleSide>, MutableList<Int>>()
            val inSlots = mutableMapOf<Pair<String, HandleSide>, MutableList<Int>>()
            edgeSpecs.forEach { spec ->
                outSlots.getOrPut(spec.edge.source to spec.srcSide) { mutableListOf() }.add(spec.index)
                inSlots.getOrPut(spec.edge.target to spec.dstSide) { mutableListOf() }.add(spec.index)
            }
            val specByIndex = edgeSpecs.associateBy { it.index }
            outSlots.values.forEach { list -> list.sortBy { specByIndex[it]?.dstRect?.center?.y ?: 0f } }
            inSlots.values.forEach { list -> list.sortBy { specByIndex[it]?.srcRect?.center?.y ?: 0f } }

            fun anchorPoint(rect: Rect, side: HandleSide, slotIdx: Int, totalSlots: Int): Offset {
                val centered = (slotIdx - (totalSlots - 1) / 2f) * portStepPx
                return when (side) {
                    HandleSide.RIGHT -> Offset(rect.right, (rect.center.y + centered).coerceIn(rect.top + 8f, rect.bottom - 8f))
                    HandleSide.LEFT -> Offset(rect.left, (rect.center.y + centered).coerceIn(rect.top + 8f, rect.bottom - 8f))
                    HandleSide.BOTTOM -> Offset((rect.center.x + centered).coerceIn(rect.left + 12f, rect.right - 12f), rect.bottom)
                    HandleSide.TOP -> Offset((rect.center.x + centered).coerceIn(rect.left + 12f, rect.right - 12f), rect.top)
                }
            }

            val outSlotIndex = HashMap<Int, Int>(edgeSpecs.size)
            val outSlotSize = HashMap<Pair<String, HandleSide>, Int>(outSlots.size)
            outSlots.forEach { (k, list) ->
                outSlotSize[k] = list.size
                list.forEachIndexed { idx, edgeIdx -> outSlotIndex[edgeIdx] = idx }
            }
            val inSlotIndex = HashMap<Int, Int>(edgeSpecs.size)
            val inSlotSize = HashMap<Pair<String, HandleSide>, Int>(inSlots.size)
            inSlots.forEach { (k, list) ->
                inSlotSize[k] = list.size
                list.forEachIndexed { idx, edgeIdx -> inSlotIndex[edgeIdx] = idx }
            }

            val endpoints = edgeSpecs.associate { spec ->
                val outKey = spec.edge.source to spec.srcSide
                val inKey = spec.edge.target to spec.dstSide
                val start = anchorPoint(spec.srcRect, spec.srcSide, outSlotIndex[spec.index] ?: 0, (outSlotSize[outKey] ?: 1).coerceAtLeast(1))
                val end = anchorPoint(spec.dstRect, spec.dstSide, inSlotIndex[spec.index] ?: 0, (inSlotSize[inKey] ?: 1).coerceAtLeast(1))
                spec.index to (start to end)
            }

            val trackXByEdgeIndex = mutableMapOf<Int, Float>()
            val rightToLeftEdges = edgeSpecs.filter { it.srcSide == HandleSide.RIGHT && it.dstSide == HandleSide.LEFT }
            val corridorGroups = rightToLeftEdges.groupBy { spec ->
                if (spec.edge.isExternal) "ext"
                else {
                    val (s, e) = endpoints[spec.index]!!
                    "int:${((s.x + e.x) / 2f / 80f).toInt()}"
                }
            }

            corridorGroups.forEach { (key, specsInCorridor) ->
                val sorted = specsInCorridor.sortedWith(
                    compareBy<EdgeSpec> { spec ->
                        val (s, e) = endpoints[spec.index]!!
                        min(s.y, e.y)
                    }.thenBy { spec ->
                        val (s, e) = endpoints[spec.index]!!
                        max(s.y, e.y)
                    }
                )

                val trackEndYs = mutableListOf<Float>()
                val assignedTrack = mutableMapOf<Int, Int>()
                for (spec in sorted) {
                    val (s, e) = endpoints[spec.index]!!
                    val yMin = min(s.y, e.y)
                    val yMax = max(s.y, e.y)
                    var trackIdx = trackEndYs.indexOfFirst { endY -> endY + trackPadYPx <= yMin }
                    if (trackIdx == -1) {
                        trackIdx = trackEndYs.size
                        trackEndYs.add(yMax)
                    } else {
                        trackEndYs[trackIdx] = yMax
                    }
                    assignedTrack[spec.index] = trackIdx
                }

                val numTracks = trackEndYs.size.coerceAtLeast(1)
                val corridorLeft = if (key == "ext") {
                    geometry.maxContainerRightPx + corridorMarginPx
                } else {
                    specsInCorridor.maxOf { endpoints[it.index]!!.first.x } + corridorMarginPx
                }
                val corridorRight = if (key == "ext") {
                    geometry.extLeftPx - corridorMarginPx
                } else {
                    specsInCorridor.minOf { endpoints[it.index]!!.second.x } - corridorMarginPx
                }

                for (spec in sorted) {
                    val t = assignedTrack[spec.index] ?: 0
                    val (s, e) = endpoints[spec.index]!!
                    val midX = if (corridorRight > corridorLeft + 8f) {
                        corridorLeft + (t + 1f) / (numTracks + 1f) * (corridorRight - corridorLeft)
                    } else {
                        (s.x + e.x) / 2f + (t - (numTracks - 1) / 2f) * 6.dp.toPx()
                    }
                    trackXByEdgeIndex[spec.index] = midX
                }
            }

            val routingMetrics = RoutingMetrics(
                xPad = 8.dp.toPx(),
                yPad = 12.dp.toPx(),
                verticalXPad = 14.dp.toPx(),
                mergeGap = 4.dp.toPx(),
                minGap = 28.dp.toPx(),
                margin = 14.dp.toPx(),
                preferredOffset = 26.dp.toPx(),
            )
            val obstacleBoxes = buildList {
                if (state.groupBy != GroupByMode.FLAT) {
                    geometry.groups.forEach { g ->
                        add(ObstacleBox("group:${g.name}", g.rect.left, g.rect.top, g.rect.right, g.rect.bottom))
                    }
                    state.filtered.externals.forEach { ext ->
                        geometry.boxRects[ext.id]?.let { r ->
                            add(ObstacleBox(ext.id, r.left, r.top, r.right, r.bottom))
                        }
                    }
                } else {
                    geometry.boxRects.forEach { (id, r) ->
                        add(ObstacleBox(id, r.left, r.top, r.right, r.bottom))
                    }
                }
            }
            val obstacleById = obstacleBoxes.associateBy { it.id }

            var backwardCounter = 0
            edgeSpecs.map { spec ->
                val (start, end) = endpoints[spec.index]!!
                val points = when {
                    spec.srcSide == HandleSide.RIGHT && spec.dstSide == HandleSide.LEFT -> {
                        val midX = trackXByEdgeIndex[spec.index] ?: ((start.x + end.x) / 2f)
                        val srcGroup = if (state.groupBy != GroupByMode.FLAT) geometry.nodeGroupById[spec.edge.source] else null
                        val dstGroup = if (state.groupBy != GroupByMode.FLAT) geometry.nodeGroupById[spec.edge.target] else null
                        val srcObstacleId = if (srcGroup != null) "group:$srcGroup" else spec.edge.source
                        val dstObstacleId = if (dstGroup != null) "group:$dstGroup" else spec.edge.target
                        val srcBox = obstacleById[srcObstacleId]

                        if (srcBox != null) {
                            val excludeIds = setOf(srcObstacleId, dstObstacleId)
                            val fanIdx = outSlotIndex[spec.index] ?: 0
                            val stagger = ((fanIdx % 5) - 2) * 12.dp.toPx()
                            val laneStagger = ((fanIdx % 5) - 2) * 7.dp.toPx()
                            val preferredGutterX = if (srcGroup != null) {
                                val srcCol = geometry.groupColByName[srcGroup] ?: 0
                                if (midX > start.x) {
                                    (geometry.corridorXAfterCol[srcCol] ?: (srcBox.right + 30.dp.toPx())) + stagger
                                } else {
                                    (geometry.corridorXAfterCol[srcCol - 1] ?: (srcBox.left - 30.dp.toPx())) + stagger
                                }
                            } else {
                                null
                            }

                            val detour = findClearHorizontalLane(
                                sourceX = start.x,
                                sourceY = start.y,
                                targetY = end.y,
                                corridorCenterX = midX,
                                srcBox = srcBox,
                                preferredGutterX = preferredGutterX,
                                excludeIds = excludeIds,
                                obstacleBoxes = obstacleBoxes,
                                laneStagger = laneStagger,
                                metrics = routingMetrics,
                            )

                            if (detour != null) {
                                val routeLaneY = detour.routeLaneY
                                val routeGutterX = findClearVerticalX(
                                    baseX = detour.routeGutterX,
                                    y1 = start.y,
                                    y2 = routeLaneY,
                                    excludeIds = excludeIds,
                                    obstacleBoxes = obstacleBoxes,
                                    xStagger = laneStagger,
                                    metrics = routingMetrics,
                                )
                                val clearMidX = findClearVerticalX(
                                    baseX = midX,
                                    y1 = routeLaneY,
                                    y2 = end.y,
                                    excludeIds = excludeIds,
                                    obstacleBoxes = obstacleBoxes,
                                    xStagger = laneStagger,
                                    metrics = routingMetrics,
                                )
                                listOf(
                                    start,
                                    Offset(routeGutterX, start.y),
                                    Offset(routeGutterX, routeLaneY),
                                    Offset(clearMidX, routeLaneY),
                                    Offset(clearMidX, end.y),
                                    end,
                                )
                            } else {
                                val clearMidX = findClearVerticalX(
                                    baseX = midX,
                                    y1 = start.y,
                                    y2 = end.y,
                                    excludeIds = excludeIds,
                                    obstacleBoxes = obstacleBoxes,
                                    xStagger = laneStagger,
                                    metrics = routingMetrics,
                                )
                                listOf(start, Offset(clearMidX, start.y), Offset(clearMidX, end.y), end)
                            }
                        } else {
                            listOf(start, Offset(midX, start.y), Offset(midX, end.y), end)
                        }
                    }
                    spec.srcSide == HandleSide.TOP && spec.dstSide == HandleSide.TOP -> {
                        val detourY = min(start.y, end.y) - topDetourBasePx - (backwardCounter++ % 4) * topDetourStepPx
                        listOf(start, Offset(start.x, detourY), Offset(end.x, detourY), end)
                    }
                    else -> {
                        val midY = (start.y + end.y) / 2f
                        listOf(start, Offset(start.x, midY), Offset(end.x, midY), end)
                    }
                }

                val (path, mid) = buildRoundedOrthogonalPath(points, cornerRadiusPx)
                val bMinX = points.minOf { it.x } - 8f
                val bMinY = points.minOf { it.y } - 8f
                val bMaxX = points.maxOf { it.x } + 8f
                val bMaxY = points.maxOf { it.y } + 8f
                RoutedEdge(
                    edge = spec.edge,
                    path = path,
                    points = points,
                    bounds = Rect(bMinX, bMinY, bMaxX, bMaxY),
                    start = start,
                    end = end,
                    mid = mid,
                    color = spec.color,
                    isHighlighted = spec.isHighlighted,
                    isDimmed = spec.isDimmed,
                    label = spec.label,
                )
            }
        }
    }

    val incidentNodeIds = remember(routedEdges) {
        buildSet {
            for (re in routedEdges) {
                if (re.isHighlighted) {
                    add(re.edge.source)
                    add(re.edge.target)
                }
            }
        }
    }

    val cachedTextLayouts = remember(layout, textMeasurer, density) {
        with(density) {
            val groupHeaderPadX = 14.dp.toPx()
            val cardTitleX = 22.dp.toPx()
            val cardSubtitleX = 12.dp.toPx()
            val cardTitlePadRight = 10.dp.toPx()
            val cardSubPadRight = 10.dp.toPx()

            val groupStyle = TextStyle(
                color = ConTrackColors.CyanInternal,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
            )
            val containerTitleStyle = TextStyle(
                color = ConTrackColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            val extTitleStyle = TextStyle(
                color = ConTrackColors.TextPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            val containerSubStyle = TextStyle(
                color = ConTrackColors.TextSecondary,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
            )
            val extSubStyle = TextStyle(
                color = ConTrackColors.TextSecondary,
                fontSize = 9.5.sp,
                fontFamily = FontFamily.Monospace,
            )

            val groupTitles = layout.groups.associate { g ->
                g.name to textMeasurer.measure(
                    text = "${g.name} (${g.count})",
                    style = groupStyle,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = (g.rect.width - groupHeaderPadX * 2f).toInt().coerceAtLeast(1)),
                )
            }
            val boxTitles = HashMap<String, TextLayoutResult>(layout.boxes.size)
            val boxSubs = HashMap<String, TextLayoutResult>(layout.boxes.size)
            layout.boxes.values.forEach { box ->
                boxTitles[box.id] = textMeasurer.measure(
                    text = box.title,
                    style = if (box.isExternal) extTitleStyle else containerTitleStyle,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = (box.rect.width - cardTitleX - cardTitlePadRight).toInt().coerceAtLeast(1)),
                )
                boxSubs[box.id] = textMeasurer.measure(
                    text = box.subtitle,
                    style = if (box.isExternal) extSubStyle else containerSubStyle,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = (box.rect.width - cardSubtitleX - cardSubPadRight).toInt().coerceAtLeast(1)),
                )
            }
            Triple(groupTitles, boxTitles, boxSubs)
        }
    }

    val cachedEdgeLabels = remember(routedEdges, textMeasurer, density) {
        with(density) {
            val maxLabelWidthPx = 140.dp.toPx().toInt().coerceAtLeast(1)
            val styleActiveExt = TextStyle(color = ConTrackColors.LabelExternalText, fontSize = 9.sp, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace)
            val styleActiveInt = TextStyle(color = ConTrackColors.LabelInternalText, fontSize = 9.sp, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace)
            val styleHistExt = TextStyle(color = ConTrackColors.LabelHistExternalText, fontSize = 9.sp, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace)
            val styleHistInt = TextStyle(color = ConTrackColors.LabelHistInternalText, fontSize = 9.sp, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace)

            val ordered = routedEdges.sortedByDescending { it.isHighlighted }
            ordered.map { re ->
                val (bg, border, style) = when {
                    re.edge.isActive && re.edge.isExternal -> Triple(ConTrackColors.LabelExternalBg, ConTrackColors.LabelExternalBorder, styleActiveExt)
                    re.edge.isActive -> Triple(ConTrackColors.LabelInternalBg, ConTrackColors.LabelInternalBorder, styleActiveInt)
                    re.edge.isExternal -> Triple(ConTrackColors.LabelHistExternalBg, ConTrackColors.LabelHistExternalBorder, styleHistExt)
                    else -> Triple(ConTrackColors.LabelHistInternalBg, ConTrackColors.LabelHistInternalBorder, styleHistInt)
                }
                val measured = textMeasurer.measure(
                    text = re.label,
                    style = style,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = maxLabelWidthPx),
                )
                re to EdgeLabelVisual(measured, bg, border)
            }
        }
    }

    val cachedDashEffects = remember(density) {
        with(density) {
            Triple(
                PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 7.dp.toPx()), 0f),
                PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()), 0f),
                PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx()), 0f),
            )
        }
    }

    val hasSearch = state.searchQuery.isNotBlank()
    val isIsolating = state.isolateSelected && state.selectedNodeIds.size >= 2

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ConTrackColors.CanvasBg),
    ) {
        // Mode Switcher Bar (Stacks, Netze, Images, Flach)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ConTrackColors.Surface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GroupByMode.entries.forEach { mode ->
                FilterChip(
                    selected = state.groupBy == mode,
                    onClick = { onGroupByChange(mode) },
                    label = { Text(mode.label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ConTrackColors.CyanInternal.copy(alpha = 0.2f),
                        selectedLabelColor = ConTrackColors.CyanInternal,
                    ),
                )
            }
        }

        // Non-overlapping stats strip below mode bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ConTrackColors.Surface.copy(alpha = 0.7f))
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${state.filtered.containers.size} Container • ${state.filtered.externals.size} Extern • ${state.filtered.edges.size} Links",
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = ConTrackColors.TextSecondary,
            )
            if (state.multiSelectMode) {
                Text(
                    text = "Mehrfachauswahl aktiv",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = ConTrackColors.CyanInternal,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ConTrackColors.Border),
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .background(ConTrackColors.CanvasBg),
        ) {
            val latestLayout by rememberUpdatedState(layout)
            val latestRoutedEdges by rememberUpdatedState(routedEdges)
            val latestMultiSelect by rememberUpdatedState(state.multiSelectMode)
            val latestOnToggleNodeSelect by rememberUpdatedState(onToggleNodeSelect)

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(Unit) {
                        detectTransformGestures { centroid, panChange, zoomChange, _ ->
                            val newScale = (scale * zoomChange).coerceIn(0.22f, 2.5f)
                            val ratio = newScale / scale
                            pan = centroid - (centroid - pan) * ratio + panChange
                            scale = newScale
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { tapOffset ->
                            val currentLayout = latestLayout
                            val currentEdges = latestRoutedEdges
                            val isMulti = latestMultiSelect
                            val world = Offset((tapOffset.x - pan.x) / scale, (tapOffset.y - pan.y) / scale)
                            val hitBox = currentLayout.boxes.values.firstOrNull { it.rect.contains(world) }
                            if (hitBox != null) {
                                focusedEdgeId = null
                                if (isMulti) {
                                    latestOnToggleNodeSelect(hitBox.id)
                                } else {
                                    focusedNodeId = if (focusedNodeId == hitBox.id) null else hitBox.id
                                }
                            } else if (!isMulti) {
                                val hitThresholdWorld = with(density) { 18.dp.toPx() } / scale
                                val hitEdge = currentEdges
                                    .asSequence()
                                    .filter { it.bounds.inflate(hitThresholdWorld).contains(world) }
                                    .map { it to distancePointToPolyline(world, it.points) }
                                    .filter { (_, dist) -> dist <= hitThresholdWorld }
                                    .minWithOrNull(
                                        compareBy<Pair<RoutedEdge, Float>> { (_, dist) -> dist }
                                            .thenByDescending { (re, _) -> re.isHighlighted }
                                    )?.first

                                if (hitEdge != null) {
                                    focusedNodeId = null
                                    focusedEdgeId = if (focusedEdgeId == hitEdge.edge.id) null else hitEdge.edge.id
                                } else {
                                    focusedNodeId = null
                                    focusedEdgeId = null
                                }
                            } else {
                                focusedNodeId = null
                                focusedEdgeId = null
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
                val containerDotY = (19f * fontScale).dp.toPx()
                val containerTitleY = (10f * fontScale).dp.toPx()
                val containerSubY = (36f * fontScale).dp.toPx()
                val extDotY = (17f * fontScale).dp.toPx()
                val extTitleY = (8f * fontScale).dp.toPx()
                val extSubY = (30f * fontScale).dp.toPx()
                val activeInternalStrokePx = 1.9.dp.toPx()
                val histStrokePx = 1.6.dp.toPx()
                val highlightStrokePx = 2.8.dp.toPx()
                val borderStrokePx = 1.dp.toPx()
                val highlightBorderPx = 2.dp.toPx()
                val labelPadX = 5.dp.toPx()
                val labelPadY = 2.dp.toPx()
                val labelMarginPx = 4.dp.toPx()
                val labelBorderPx = 1.dp.toPx()
                val labelCorner = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                val maxLabelWidthPx = 140.dp.toPx().toInt()
                val cullPadPx = 40.dp.toPx()

                val (dashActiveInternal, dashActiveExternal, dashHist) = cachedDashEffects
                val (groupTitles, boxTitles, boxSubs) = cachedTextLayouts

                val visibleWorldRect = Rect(
                    left = (-pan.x / scale) - cullPadPx,
                    top = (-pan.y / scale) - cullPadPx,
                    right = ((size.width - pan.x) / scale) + cullPadPx,
                    bottom = ((size.height - pan.y) / scale) + cullPadPx,
                )

                withTransform({
                    translate(pan.x, pan.y)
                    scale(scale, scale, Offset.Zero)
                }) {
                    // Draw visible groups
                    layout.groups.forEach { g ->
                        if (!g.rect.overlaps(visibleWorldRect)) return@forEach
                        drawRoundRect(
                            color = ConTrackColors.Surface.copy(alpha = 0.65f),
                            topLeft = g.rect.topLeft,
                            size = g.rect.size,
                            cornerRadius = groupCorner,
                        )
                        drawRoundRect(
                            color = ConTrackColors.Border,
                            topLeft = g.rect.topLeft,
                            size = g.rect.size,
                            cornerRadius = groupCorner,
                            style = Stroke(width = borderStrokePx),
                        )
                        groupTitles[g.name]?.let { titleLayout ->
                            drawText(
                                textLayoutResult = titleLayout,
                                topLeft = Offset(g.rect.left + groupHeaderPadX, g.rect.top + groupHeaderPadY),
                            )
                        }
                    }

                    // Draw non-highlighted visible edges before nodes
                    routedEdges.forEach { re ->
                        if (re.isHighlighted || !re.bounds.overlaps(visibleWorldRect)) return@forEach
                        val alpha = when {
                            re.isDimmed -> 0.14f
                            re.edge.isActive -> 1.0f
                            else -> 0.76f
                        }
                        val strokeWidth = if (re.edge.isActive) activeInternalStrokePx else histStrokePx
                        val effect = when {
                            !re.edge.isActive -> dashHist
                            re.edge.isExternal -> dashActiveExternal
                            else -> dashActiveInternal
                        }
                        drawPath(
                            path = re.path,
                            color = re.color.copy(alpha = alpha),
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, pathEffect = effect),
                        )
                        drawCircle(color = re.color.copy(alpha = alpha), radius = endpointRadius, center = re.start)
                        drawCircle(color = re.color.copy(alpha = alpha), radius = endpointRadius, center = re.end)
                    }

                    // Draw highlighted/incident visible edges
                    routedEdges.forEach { re ->
                        if (!re.isHighlighted || !re.bounds.overlaps(visibleWorldRect)) return@forEach
                        val effect = when {
                            !re.edge.isActive -> dashHist
                            re.edge.isExternal -> dashActiveExternal
                            else -> dashActiveInternal
                        }
                        drawPath(
                            path = re.path,
                            color = re.color,
                            style = Stroke(width = highlightStrokePx, cap = StrokeCap.Round, pathEffect = effect),
                        )
                        drawCircle(color = re.color, radius = endpointRadius * 1.25f, center = re.start)
                        drawCircle(color = re.color, radius = endpointRadius * 1.25f, center = re.end)
                    }

                    // Draw visible container & external nodes
                    layout.boxes.values.forEach { box ->
                        if (!box.rect.overlaps(visibleWorldRect)) return@forEach
                        val isSelected = box.id in state.selectedNodeIds
                        val isSearchMatch = box.id in state.filtered.searchMatchedIds
                        val isFocused = box.id == focusedNodeId
                        val dimmed = (isIsolating && !isSelected) ||
                            (hasSearch && !isSearchMatch) ||
                            ((focusedNodeId != null || focusedEdgeId != null) && !isFocused && box.id !in incidentNodeIds)
                        val alpha = if (dimmed) 0.22f else 1f

                        val borderColor = when {
                            isSearchMatch -> ConTrackColors.AmberAccent
                            isSelected || isFocused -> ConTrackColors.CyanInternal
                            box.isExternal && !box.isActive -> ConTrackColors.AmberAccent.copy(alpha = 0.6f)
                            box.isExternal && box.isTailscale -> ConTrackColors.PurpleTailscale
                            box.isExternal && box.isPrivate -> ConTrackColors.AmberAccent
                            box.isExternal -> ConTrackColors.PinkExternal
                            else -> ConTrackColors.Border
                        }

                        drawRoundRect(
                            color = ConTrackColors.Card.copy(alpha = alpha),
                            topLeft = box.rect.topLeft,
                            size = box.rect.size,
                            cornerRadius = cardCorner,
                        )
                        drawRoundRect(
                            color = borderColor.copy(alpha = alpha),
                            topLeft = box.rect.topLeft,
                            size = box.rect.size,
                            cornerRadius = cardCorner,
                            style = Stroke(width = if (isSearchMatch || isSelected || isFocused) highlightBorderPx else borderStrokePx),
                        )

                        val dotColor = when {
                            box.isExternal && !box.isActive -> ConTrackColors.AmberAccent
                            box.isExternal && box.isTailscale -> ConTrackColors.PurpleTailscale
                            box.isExternal && box.isPrivate -> ConTrackColors.AmberAccent
                            box.isExternal -> ConTrackColors.PinkExternal
                            box.isActive -> ConTrackColors.EmeraldLive
                            else -> ConTrackColors.AmberAccent
                        }

                        val dotY = if (box.isExternal) extDotY else containerDotY
                        val titleY = if (box.isExternal) extTitleY else containerTitleY
                        val subY = if (box.isExternal) extSubY else containerSubY

                        drawCircle(
                            color = dotColor.copy(alpha = alpha),
                            radius = dotRadius,
                            center = Offset(box.rect.left + cardDotX, box.rect.top + dotY),
                        )

                        boxTitles[box.id]?.let { titleLayout ->
                            drawText(
                                textLayoutResult = titleLayout,
                                color = ConTrackColors.TextPrimary.copy(alpha = alpha),
                                topLeft = Offset(box.rect.left + cardTitleX, box.rect.top + titleY),
                            )
                        }

                        boxSubs[box.id]?.let { subLayout ->
                            drawText(
                                textLayoutResult = subLayout,
                                color = ConTrackColors.TextSecondary.copy(alpha = alpha),
                                topLeft = Offset(box.rect.left + cardSubtitleX, box.rect.top + subY),
                            )
                        }
                    }

                    // Draw collision-free edge label pills after nodes (only for visible midpoints)
                    val placedLabelRects = mutableListOf<Rect>()
                    val labelStroke = Stroke(width = labelBorderPx)
                    cachedEdgeLabels.forEach { (re, visual) ->
                        val shouldShow = re.isHighlighted ||
                            (!re.edge.isExternal && scale >= 0.65f) ||
                            (re.edge.isExternal && scale >= 1.05f)
                        if (!shouldShow || re.isDimmed || !visibleWorldRect.contains(re.mid)) return@forEach

                        val measured = visual.layoutResult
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
                            color = visual.bg,
                            topLeft = pillRect.topLeft,
                            size = pillRect.size,
                            cornerRadius = labelCorner,
                        )
                        drawRoundRect(
                            color = visual.border,
                            topLeft = pillRect.topLeft,
                            size = pillRect.size,
                            cornerRadius = labelCorner,
                            style = labelStroke,
                        )
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(pillRect.left + labelPadX, pillRect.top + labelPadY),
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
                        .background(ConTrackColors.Surface.copy(alpha = 0.95f))
                        .border(1.dp, ConTrackColors.CyanInternal.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${state.selectedNodeIds.size} gewählt", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = ConTrackColors.CyanInternal)
                    Text(
                        text = if (state.isolateSelected) "Isoliert" else "Alle Links",
                        fontSize = 12.sp,
                        color = ConTrackColors.TextPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(ConTrackColors.CyanInternal.copy(alpha = 0.2f))
                            .clickable(onClick = onToggleIsolate)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Auswahl aufheben",
                        tint = ConTrackColors.RoseError,
                        modifier = Modifier.clickable(onClick = onClearSelection),
                    )
                }
            }

            // Non-blocking focused node or edge card docked cleanly at BottomCenter
            val focusedBox = focusedNodeId?.let { layout.boxes[it] }
            val focusedEdge = focusedEdgeId?.let { eid -> state.filtered.edges.firstOrNull { it.id == eid } }
            if (focusedBox != null && !state.multiSelectMode) {
                val linkCount = state.filtered.edges.count { it.source == focusedBox.id || it.target == focusedBox.id }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ConTrackColors.Surface.copy(alpha = 0.96f))
                        .border(1.dp, ConTrackColors.CyanInternal.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = focusedBox.title,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ConTrackColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$linkCount ${if (linkCount == 1) "Link" else "Links"}",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = ConTrackColors.TextSecondary,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(ConTrackColors.CyanInternal.copy(alpha = 0.2f))
                            .clickable {
                                val container = state.filtered.containers.firstOrNull { it.id == focusedBox.id }
                                if (container != null) {
                                    onInspect(InspectorTarget.Container(container))
                                } else {
                                    val ext = state.filtered.externals.firstOrNull { it.id == focusedBox.id }
                                    if (ext != null) onInspect(InspectorTarget.External(ext))
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = ConTrackColors.CyanInternal,
                            modifier = Modifier.size(15.dp),
                        )
                        Text("Details", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = ConTrackColors.CyanInternal)
                    }
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Auswahl aufheben",
                        tint = ConTrackColors.TextSecondary,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { focusedNodeId = null },
                    )
                }
            } else if (focusedEdge != null && !state.multiSelectMode) {
                val srcName = state.filtered.containerNames[focusedEdge.source] ?: focusedEdge.source
                val dstName = if (focusedEdge.isExternal) {
                    focusedEdge.targetHostname ?: focusedEdge.targetIp
                } else {
                    state.filtered.containerNames[focusedEdge.target] ?: focusedEdge.target
                }
                val svc = WellKnownPorts.getServiceName(focusedEdge.protocol, focusedEdge.targetPort)
                val svcSuffix = if (svc != null) " ($svc)" else ""
                val edgeAccent = when {
                    focusedEdge.isActive && focusedEdge.isExternal -> ConTrackColors.PinkExternal
                    focusedEdge.isActive -> ConTrackColors.CyanInternal
                    focusedEdge.isExternal -> ConTrackColors.AmberAccent
                    else -> ConTrackColors.IndigoHist
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ConTrackColors.Surface.copy(alpha = 0.96f))
                        .border(1.dp, edgeAccent.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$srcName → $dstName",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            color = ConTrackColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${focusedEdge.protocol.uppercase()} :${focusedEdge.targetPort}$svcSuffix • ${if (focusedEdge.isActive) "Aktiv" else "Historisch"}",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = edgeAccent,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(edgeAccent.copy(alpha = 0.2f))
                            .clickable { onInspect(InspectorTarget.Edge(focusedEdge)) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = edgeAccent,
                            modifier = Modifier.size(15.dp),
                        )
                        Text("Details", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = edgeAccent)
                    }
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Auswahl aufheben",
                        tint = ConTrackColors.TextSecondary,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { focusedEdgeId = null },
                    )
                }
            }
        }

        // Dedicated labeled toolbar below Canvas (no overlap with graph or focus card)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ConTrackColors.Border),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ConTrackColors.Surface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GraphToolbarButton(
                icon = Icons.Default.Layers,
                label = "Mehrfachauswahl",
                active = state.multiSelectMode,
                onClick = onToggleMultiSelect,
                modifier = Modifier.weight(1f),
            )
            GraphToolbarButton(
                icon = Icons.Default.CenterFocusStrong,
                label = "Einpassen",
                active = false,
                tintOverride = ConTrackColors.CyanInternal,
                onClick = { fitToScreen() },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun GraphToolbarButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tintOverride: Color? = null,
) {
    val bg = if (active) ConTrackColors.CyanInternal.copy(alpha = 0.2f) else ConTrackColors.Card
    val border = if (active) ConTrackColors.CyanInternal.copy(alpha = 0.6f) else ConTrackColors.Border
    val fg = tintOverride ?: if (active) ConTrackColors.CyanInternal else ConTrackColors.TextSecondary

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fg,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}
