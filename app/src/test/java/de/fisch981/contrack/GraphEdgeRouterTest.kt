package de.fisch981.contrack

import de.fisch981.contrack.ui.screens.ObstacleBox
import de.fisch981.contrack.ui.screens.findClearHorizontalLane
import de.fisch981.contrack.ui.screens.findClearVerticalX
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphEdgeRouterTest {

    @Test
    fun `findClearHorizontalLane returns null when path is unobstructed`() {
        val src = ObstacleBox("src", 0f, 0f, 100f, 60f)
        val unrelated = ObstacleBox("other", 200f, 200f, 300f, 260f)

        val result = findClearHorizontalLane(
            sourceX = 100f,
            sourceY = 30f,
            targetY = 30f,
            corridorCenterX = 400f,
            srcBox = src,
            preferredGutterX = null,
            excludeIds = setOf("src", "dst"),
            obstacleBoxes = listOf(src, unrelated),
            laneStagger = 0f,
        )

        assertNull(result)
    }

    @Test
    fun `findClearHorizontalLane routes through gap between two blocking obstacles`() {
        val src = ObstacleBox("src", 0f, 100f, 100f, 180f)
        val blockerTop = ObstacleBox("b1", 200f, 80f, 320f, 160f)
        val blockerBottom = ObstacleBox("b2", 200f, 220f, 320f, 300f)

        val result = findClearHorizontalLane(
            sourceX = 100f,
            sourceY = 140f,
            targetY = 200f,
            corridorCenterX = 450f,
            srcBox = src,
            preferredGutterX = 140f,
            excludeIds = setOf("src", "dst"),
            obstacleBoxes = listOf(src, blockerTop, blockerBottom),
            laneStagger = 0f,
        )

        assertNotNull(result)
        assertEquals(190f, result!!.routeLaneY, 0.5f)
        assertEquals(140f, result.routeGutterX, 0.5f)
    }

    @Test
    fun `findClearHorizontalLane routes above when no vertical gap exists`() {
        val src = ObstacleBox("src", 0f, 100f, 100f, 180f)
        val blocker = ObstacleBox("b1", 200f, 90f, 320f, 250f)

        val result = findClearHorizontalLane(
            sourceX = 100f,
            sourceY = 120f,
            targetY = 120f,
            corridorCenterX = 450f,
            srcBox = src,
            preferredGutterX = null,
            excludeIds = setOf("src", "dst"),
            obstacleBoxes = listOf(src, blocker),
            laneStagger = 0f,
        )

        assertNotNull(result)
        assertTrue(result!!.routeLaneY < blocker.top)
    }

    @Test
    fun `findClearVerticalX returns baseX when corridor is clear`() {
        val blocker = ObstacleBox("b1", 100f, 100f, 200f, 200f)

        val x = findClearVerticalX(
            baseX = 280f,
            y1 = 50f,
            y2 = 250f,
            excludeIds = emptySet(),
            obstacleBoxes = listOf(blocker),
            xStagger = 0f,
        )

        assertEquals(280f, x, 0.01f)
    }

    @Test
    fun `findClearVerticalX avoids blocking obstacle through nearest gap`() {
        val left = ObstacleBox("left", 100f, 50f, 200f, 200f)
        val right = ObstacleBox("right", 260f, 50f, 360f, 200f)

        val x = findClearVerticalX(
            baseX = 195f,
            y1 = 0f,
            y2 = 300f,
            excludeIds = emptySet(),
            obstacleBoxes = listOf(left, right),
            xStagger = 0f,
        )

        assertEquals(230f, x, 0.5f)
    }
}
