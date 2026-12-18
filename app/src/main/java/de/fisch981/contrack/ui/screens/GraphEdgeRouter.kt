package de.fisch981.contrack.ui.screens

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal data class ObstacleBox(
    val id: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

internal data class HorizontalDetour(
    val routeGutterX: Float,
    val routeLaneY: Float,
)

internal data class RoutingMetrics(
    val xPad: Float = 8f,
    val yPad: Float = 12f,
    val verticalXPad: Float = 14f,
    val mergeGap: Float = 4f,
    val minGap: Float = 28f,
    val margin: Float = 14f,
    val preferredOffset: Float = 26f,
)

private data class YInterval(val top: Float, var bottom: Float)
private data class XInterval(val left: Float, var right: Float)
private data class YCandidate(val y: Float, val minY: Float, val maxY: Float)
private data class XCandidate(val x: Float, val minX: Float, val maxX: Float)

internal fun findClearHorizontalLane(
    sourceX: Float,
    sourceY: Float,
    targetY: Float,
    corridorCenterX: Float,
    srcBox: ObstacleBox,
    preferredGutterX: Float?,
    excludeIds: Set<String>,
    obstacleBoxes: List<ObstacleBox>,
    laneStagger: Float,
    metrics: RoutingMetrics = RoutingMetrics(),
): HorizontalDetour? {
    val minX = min(sourceX, corridorCenterX)
    val maxX = max(sourceX, corridorCenterX)

    val blocking = obstacleBoxes.filter { b ->
        b.id !in excludeIds &&
            b.left - metrics.xPad <= maxX &&
            b.right + metrics.xPad >= minX
    }
    if (blocking.isEmpty()) return null

    val isSourceBlocked = blocking.any { b ->
        sourceY >= b.top - metrics.yPad && sourceY <= b.bottom + metrics.yPad
    }
    if (!isSourceBlocked) return null

    val intervals = blocking
        .map { YInterval(it.top, it.bottom) }
        .sortedBy { it.top }

    val merged = mutableListOf<YInterval>()
    for (iv in intervals) {
        val last = merged.lastOrNull()
        if (last == null || iv.top > last.bottom + metrics.mergeGap) {
            merged.add(YInterval(iv.top, iv.bottom))
        } else {
            last.bottom = max(last.bottom, iv.bottom)
        }
    }

    val candidates = mutableListOf(
        YCandidate(
            y = merged.first().top - metrics.preferredOffset,
            minY = Float.NEGATIVE_INFINITY,
            maxY = merged.first().top - metrics.margin,
        ),
    )

    for (i in 0 until merged.size - 1) {
        val gap = merged[i + 1].top - merged[i].bottom
        if (gap >= metrics.minGap) {
            candidates.add(
                YCandidate(
                    y = (merged[i].bottom + merged[i + 1].top) / 2f,
                    minY = merged[i].bottom + metrics.margin,
                    maxY = merged[i + 1].top - metrics.margin,
                ),
            )
        }
    }

    val last = merged.last()
    candidates.add(
        YCandidate(
            y = last.bottom + metrics.preferredOffset,
            minY = last.bottom + metrics.margin,
            maxY = Float.POSITIVE_INFINITY,
        ),
    )

    var best = candidates.first()
    var bestScore = Float.POSITIVE_INFINITY
    for (c in candidates) {
        val score = abs(c.y - sourceY) + 0.15f * abs(c.y - targetY)
        if (score < bestScore) {
            bestScore = score
            best = c
        }
    }

    val routeLaneY = (best.y + laneStagger).coerceIn(best.minY, best.maxY)

    val routeGutterX = if (corridorCenterX > sourceX) {
        val raw = preferredGutterX ?: (srcBox.right + metrics.preferredOffset)
        val lo = srcBox.right + metrics.margin
        val hi = corridorCenterX - metrics.margin
        if (lo <= hi) raw.coerceIn(lo, hi) else (sourceX + corridorCenterX) / 2f
    } else {
        val raw = preferredGutterX ?: (srcBox.left - metrics.preferredOffset)
        val lo = corridorCenterX + metrics.margin
        val hi = srcBox.left - metrics.margin
        if (lo <= hi) raw.coerceIn(lo, hi) else (sourceX + corridorCenterX) / 2f
    }

    return HorizontalDetour(
        routeGutterX = routeGutterX,
        routeLaneY = routeLaneY,
    )
}

internal fun findClearVerticalX(
    baseX: Float,
    y1: Float,
    y2: Float,
    excludeIds: Set<String>,
    obstacleBoxes: List<ObstacleBox>,
    xStagger: Float,
    metrics: RoutingMetrics = RoutingMetrics(),
): Float {
    val minY = min(y1, y2)
    val maxY = max(y1, y2)

    val blocking = obstacleBoxes.filter { b ->
        b.id !in excludeIds &&
            b.top - metrics.xPad <= maxY &&
            b.bottom + metrics.xPad >= minY
    }
    if (blocking.isEmpty()) return baseX

    val isBlocked = blocking.any { b ->
        baseX >= b.left - metrics.verticalXPad && baseX <= b.right + metrics.verticalXPad
    }
    if (!isBlocked) return baseX

    val intervals = blocking
        .map { XInterval(it.left, it.right) }
        .sortedBy { it.left }

    val merged = mutableListOf<XInterval>()
    for (iv in intervals) {
        val last = merged.lastOrNull()
        if (last == null || iv.left > last.right + metrics.mergeGap) {
            merged.add(XInterval(iv.left, iv.right))
        } else {
            last.right = max(last.right, iv.right)
        }
    }

    val candidates = mutableListOf(
        XCandidate(
            x = merged.first().left - metrics.preferredOffset,
            minX = Float.NEGATIVE_INFINITY,
            maxX = merged.first().left - metrics.margin,
        ),
    )

    for (i in 0 until merged.size - 1) {
        val gap = merged[i + 1].left - merged[i].right
        if (gap >= metrics.minGap) {
            candidates.add(
                XCandidate(
                    x = (merged[i].right + merged[i + 1].left) / 2f,
                    minX = merged[i].right + metrics.margin,
                    maxX = merged[i + 1].left - metrics.margin,
                ),
            )
        }
    }

    val last = merged.last()
    candidates.add(
        XCandidate(
            x = last.right + metrics.preferredOffset,
            minX = last.right + metrics.margin,
            maxX = Float.POSITIVE_INFINITY,
        ),
    )

    var best = candidates.first()
    var bestDist = Float.POSITIVE_INFINITY
    for (c in candidates) {
        val dist = abs(c.x - baseX)
        if (dist < bestDist) {
            bestDist = dist
            best = c
        }
    }

    return (best.x + xStagger).coerceIn(best.minX, best.maxX)
}
