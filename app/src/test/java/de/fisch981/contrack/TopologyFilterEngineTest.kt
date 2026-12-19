package de.fisch981.contrack

import de.fisch981.contrack.data.ConnectionEdge
import de.fisch981.contrack.data.ExternalNode
import de.fisch981.contrack.data.FilterMode
import de.fisch981.contrack.data.GroupByMode
import de.fisch981.contrack.data.HistoryWindow
import de.fisch981.contrack.data.MockTopologyProvider
import de.fisch981.contrack.data.TopologySnapshot
import de.fisch981.contrack.data.TopologyWebSocketClient
import de.fisch981.contrack.data.WellKnownPorts
import de.fisch981.contrack.ui.TopologyFilterEngine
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
    fun searchFiltersContainersInsteadOfOnlyHighlighting() {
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
        assertEquals(3, res.containers.size)
        assertTrue(res.containers.none { it.id == "c-traefik" })
        assertEquals(setOf("immich"), res.groups.keys)
        assertEquals(3, res.searchMatchedIds.size)
    }

    @Test
    fun portProtoFilterHidesUnrelatedContainers() {
        val snap = MockTopologyProvider.nextSnapshot()
        val res = TopologyFilterEngine.filter(
            snapshot = snap,
            groupBy = GroupByMode.STACK,
            filterMode = FilterMode.ALL,
            historyWindow = HistoryWindow.HOUR_24,
            selectedPortProtos = setOf("tcp:5432"),
            searchQuery = "",
            selectedNodeIds = emptySet(),
            isolateSelected = true,
        )
        assertTrue(res.containers.isNotEmpty())
        assertTrue(res.containers.size < snap.containers.size)
        assertTrue(res.edges.all { it.protocol.equals("tcp", ignoreCase = true) && it.targetPort == 5432 })
        val participating = res.edges.flatMap { listOf(it.source, it.target) }.toSet()
        assertTrue(res.containers.all { it.id in participating })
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
        assertEquals(2, res.containers.size)
        assertEquals(1, res.edges.size)
        assertEquals("e-traefik-sidereal", res.edges.first().id)
    }

    @Test
    fun edgeCountsByNodeAndStructureKeyAreConsistent() {
        val snap = MockTopologyProvider.nextSnapshot()
        val res1 = TopologyFilterEngine.filter(
            snapshot = snap,
            groupBy = GroupByMode.STACK,
            filterMode = FilterMode.ALL,
            historyWindow = HistoryWindow.MIN_5,
            selectedPortProtos = emptySet(),
            searchQuery = "",
            selectedNodeIds = emptySet(),
            isolateSelected = true,
        )

        // Verify O(1) edgeCountsByNode matches actual filtered edges
        for (c in res1.containers) {
            val expectedActive = res1.edges.count { it.isActive && (it.source == c.id || it.target == c.id) }
            val expectedHist = res1.edges.count { !it.isActive && (it.source == c.id || it.target == c.id) }
            assertEquals(expectedActive to expectedHist, res1.edgeCountsByNode[c.id])
        }

        // Changing volatile cpuPercent must NOT change structureKey
        val modifiedSnap = snap.copy(
            containers = snap.containers.map { c ->
                c.copy(stats = c.stats.copy(cpuPercent = c.stats.cpuPercent + 12.3))
            },
        )
        val res2 = TopologyFilterEngine.filter(
            snapshot = modifiedSnap,
            groupBy = GroupByMode.STACK,
            filterMode = FilterMode.ALL,
            historyWindow = HistoryWindow.MIN_5,
            selectedPortProtos = emptySet(),
            searchQuery = "",
            selectedNodeIds = emptySet(),
            isolateSelected = true,
        )
        assertEquals(res1.structureKey, res2.structureKey)

        // Changing groupBy MUST change structureKey
        val resNet = TopologyFilterEngine.filter(
            snapshot = snap,
            groupBy = GroupByMode.NETWORK,
            filterMode = FilterMode.ALL,
            historyWindow = HistoryWindow.MIN_5,
            selectedPortProtos = emptySet(),
            searchQuery = "",
            selectedNodeIds = emptySet(),
            isolateSelected = true,
        )
        assertFalse(res1.structureKey == resNet.structureKey)
    }

    @Test
    fun groupInternetCollapsesPublicTargetsAndKeepsLanSeparate() {
        val snap = MockTopologyProvider.nextSnapshot()
        val res = TopologyFilterEngine.filter(
            snapshot = snap,
            groupBy = GroupByMode.STACK,
            filterMode = FilterMode.ALL,
            historyWindow = HistoryWindow.HOUR_24,
            selectedPortProtos = emptySet(),
            searchQuery = "",
            selectedNodeIds = emptySet(),
            isolateSelected = true,
            groupInternet = true,
        )
        val internetNode = res.externals.firstOrNull { it.id == TopologyFilterEngine.INTERNET_NODE_ID }
        assertTrue(internetNode != null)
        assertEquals("Internet", internetNode?.hostname)
        assertTrue(res.externals.filter { !it.isPrivate }.size == 1)
        assertTrue(res.externals.any { it.isPrivate })
        assertTrue(res.edges.any { it.isExternal && it.target == TopologyFilterEngine.INTERNET_NODE_ID })
    }

    @Test
    fun tailscaleIpDetectionMatchesExpectedRanges() {
        assertTrue(TopologyFilterEngine.isTailscaleIp("100.64.0.1"))
        assertTrue(TopologyFilterEngine.isTailscaleIp("100.127.255.254"))
        assertTrue(TopologyFilterEngine.isTailscaleIp("fd7a:115c:a1e0::1"))
        assertFalse(TopologyFilterEngine.isTailscaleIp("100.63.255.255"))
        assertFalse(TopologyFilterEngine.isTailscaleIp("100.128.0.1"))
        assertFalse(TopologyFilterEngine.isTailscaleIp("1.1.1.1"))
        assertFalse(TopologyFilterEngine.isTailscaleIp("192.168.1.1"))
    }

    @Test
    fun groupInternetKeepsTailscaleTargetsSeparate() {
        val base = MockTopologyProvider.nextSnapshot()
        val tsNode = ExternalNode(
            id = "ext:100.64.0.42",
            ip = "100.64.0.42",
            hostname = "nas.tailnet.ts.net",
            isPrivate = false,
            isTailscale = true,
            ports = listOf(445),
            connectionCount = 1,
            isActive = true,
        )
        val firstContainerId = base.containers.first().id
        val tsEdge = ConnectionEdge(
            id = "e-ts-test",
            source = firstContainerId,
            target = tsNode.id,
            sourceIp = "172.20.0.10",
            sourcePort = 51234,
            targetIp = tsNode.ip,
            targetPort = 445,
            protocol = "tcp",
            state = "ESTABLISHED",
            isExternal = true,
            targetHostname = tsNode.hostname,
            count = 1,
            isActive = true,
        )
        val snap = base.copy(
            externalNodes = base.externalNodes + tsNode,
            edges = base.edges + tsEdge,
        )

        val res = TopologyFilterEngine.filter(
            snapshot = snap,
            groupBy = GroupByMode.STACK,
            filterMode = FilterMode.ALL,
            historyWindow = HistoryWindow.HOUR_24,
            selectedPortProtos = emptySet(),
            searchQuery = "",
            selectedNodeIds = emptySet(),
            isolateSelected = true,
            groupInternet = true,
        )

        assertTrue(res.externals.any { it.id == tsNode.id })
        assertTrue(res.edges.any { it.target == tsNode.id })
        assertTrue(res.externals.any { it.id == TopologyFilterEngine.INTERNET_NODE_ID })
    }
}
