package de.fisch981.dockernet

import de.fisch981.dockernet.data.FilterMode
import de.fisch981.dockernet.data.GroupByMode
import de.fisch981.dockernet.data.HistoryWindow
import de.fisch981.dockernet.data.MockTopologyProvider
import de.fisch981.dockernet.data.TopologySnapshot
import de.fisch981.dockernet.data.TopologyWebSocketClient
import de.fisch981.dockernet.data.WellKnownPorts
import de.fisch981.dockernet.ui.TopologyFilterEngine
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TopologyFilterEngineTest {
    @Test
    fun wellKnownPortsMapsServiceNames() {
        assertEquals("HTTPS", WellKnownPorts.getServiceName("tcp", 443))
        assertEquals("QUIC", WellKnownPorts.getServiceName("udp", 443))
        assertEquals("DNS", WellKnownPorts.getServiceName("udp", 53))
        assertEquals("PostgreSQL", WellKnownPorts.getServiceName("tcp", 5432))
        assertEquals("Redis", WellKnownPorts.getServiceName("tcp", 6379))
    }

    @Test
    fun jsonRoundTripPreservesSnapshot() {
        val snap = MockTopologyProvider.nextSnapshot()
        val encoded = TopologyWebSocketClient.json.encodeToString(snap)
        val decoded = TopologyWebSocketClient.json.decodeFromString<TopologySnapshot>(encoded)
        assertEquals(snap.containers.size, decoded.containers.size)
        assertEquals(snap.edges.size, decoded.edges.size)
        assertTrue(decoded.mockMode)
    }

    @Test
    fun internalFilterHidesExternalNodesAndEdges() {
        val snap = MockTopologyProvider.nextSnapshot()
        val res = TopologyFilterEngine.filter(
            snapshot = snap,
            groupBy = GroupByMode.STACK,
            filterMode = FilterMode.INTERNAL,
            historyWindow = HistoryWindow.MIN_5,
            selectedPortProtos = emptySet(),
            searchQuery = "",
            selectedNodeIds = emptySet(),
            isolateSelected = true,
        )
        assertTrue(res.externals.isEmpty())
        assertTrue(res.edges.none { it.isExternal })
    }

    @Test
    fun historyWindowControlsHistoricalEdges() {
        val snap = MockTopologyProvider.nextSnapshot()
        val liveOnly = TopologyFilterEngine.filter(
            snapshot = snap,
            groupBy = GroupByMode.STACK,
            filterMode = FilterMode.ALL,
            historyWindow = HistoryWindow.LIVE,
            selectedPortProtos = emptySet(),
            searchQuery = "",
            selectedNodeIds = emptySet(),
            isolateSelected = true,
        )
        val fullDay = TopologyFilterEngine.filter(
            snapshot = snap,
            groupBy = GroupByMode.STACK,
            filterMode = FilterMode.ALL,
            historyWindow = HistoryWindow.HOUR_24,
            selectedPortProtos = emptySet(),
            searchQuery = "",
            selectedNodeIds = emptySet(),
            isolateSelected = true,
        )
        assertTrue(liveOnly.edges.all { it.isActive })
        assertTrue(fullDay.edges.count { !it.isActive } == 5)
    }

    @Test
    fun searchHighlightsWithoutHidingContainers() {
        val snap = MockTopologyProvider.nextSnapshot()
        val res = TopologyFilterEngine.filter(
            snapshot = snap,
            groupBy = GroupByMode.STACK,
            filterMode = FilterMode.ALL,
            historyWindow = HistoryWindow.MIN_5,
            selectedPortProtos = emptySet(),
            searchQuery = "immich",
            selectedNodeIds = emptySet(),
            isolateSelected = true,
        )
        assertEquals(snap.containers.size, res.containers.size)
        assertEquals(3, res.searchMatchedIds.size)
        assertFalse("c-traefik" in res.searchMatchedIds)
    }

    @Test
    fun multiSelectIsolatesEdgesBetweenSelectedNodes() {
        val snap = MockTopologyProvider.nextSnapshot()
        val res = TopologyFilterEngine.filter(
            snapshot = snap,
            groupBy = GroupByMode.STACK,
            filterMode = FilterMode.ALL,
            historyWindow = HistoryWindow.MIN_5,
            selectedPortProtos = emptySet(),
            searchQuery = "",
            selectedNodeIds = setOf("c-traefik", "c-sidereal"),
            isolateSelected = true,
        )
        assertEquals(1, res.edges.size)
        assertEquals("e-traefik-sidereal", res.edges.first().id)
    }
}
