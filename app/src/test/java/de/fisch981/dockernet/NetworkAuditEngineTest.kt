package de.fisch981.dockernet

import de.fisch981.dockernet.data.BlockedAttempt
import de.fisch981.dockernet.data.ConnectionEdge
import de.fisch981.dockernet.data.ContainerBlockedCounter
import de.fisch981.dockernet.data.ContainerNode
import de.fisch981.dockernet.data.NetworkAuditEngine
import de.fisch981.dockernet.data.NetworkGroup
import de.fisch981.dockernet.data.NetworkIsolationStatus
import de.fisch981.dockernet.data.NetworkMembership
import de.fisch981.dockernet.data.PortMapping
import de.fisch981.dockernet.data.TopologySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkAuditEngineTest {
    @Test
    fun classifiesIsolationStatusesAndPrioritizesBlockedInternal() {
        val ts = "2026-12-17T12:00:00Z"
        val snap = TopologySnapshot(
            timestamp = ts,
            networks = listOf(
                NetworkGroup(id = "n-iso", name = "backend_iso", driver = "bridge", internal = false),
                NetworkGroup(id = "n-int", name = "locked_net", driver = "bridge", internal = true),
                NetworkGroup(id = "n-ext", name = "egress_net", driver = "bridge", internal = false),
                NetworkGroup(id = "n-pub", name = "web_pub", driver = "bridge", internal = false),
                NetworkGroup(id = "n-shr", name = "proxy", driver = "bridge", internal = false),
            ),
            containers = listOf(
                ContainerNode(
                    id = "c-db",
                    name = "db",
                    primaryNetwork = "backend_iso",
                    networks = listOf(NetworkMembership(networkName = "backend_iso")),
                ),
                ContainerNode(
                    id = "c-api",
                    name = "api",
                    primaryNetwork = "backend_iso",
                    networks = listOf(
                        NetworkMembership(networkName = "backend_iso"),
                        NetworkMembership(networkName = "proxy"),
                    ),
                ),
                ContainerNode(
                    id = "c-locked",
                    name = "locked-worker",
                    primaryNetwork = "locked_net",
                    networks = listOf(NetworkMembership(networkName = "locked_net")),
                ),
                ContainerNode(
                    id = "c-egress",
                    name = "egress-app",
                    primaryNetwork = "egress_net",
                    networks = listOf(NetworkMembership(networkName = "egress_net")),
                ),
                ContainerNode(
                    id = "c-web",
                    name = "web",
                    primaryNetwork = "web_pub",
                    networks = listOf(NetworkMembership(networkName = "web_pub")),
                    ports = listOf(PortMapping(containerPort = 80, hostPort = 8080)),
                ),
            ),
            edges = listOf(
                ConnectionEdge(
                    id = "e-ext",
                    source = "c-egress",
                    target = "ext:1.1.1.1",
                    targetIp = "1.1.1.1",
                    targetPort = 443,
                    isExternal = true,
                    isActive = true,
                    lastSeen = ts,
                ),
                ConnectionEdge(
                    id = "e-int",
                    source = "c-api",
                    target = "c-db",
                    targetPort = 5432,
                    protocol = "tcp",
                    isExternal = false,
                    isActive = true,
                    lastSeen = ts,
                ),
            ),
            blockedAttempts = listOf(
                BlockedAttempt(
                    id = "b-ext",
                    source = "c-locked",
                    sourceName = "locked-worker",
                    sourceNetworks = listOf("locked_net"),
                    targetIp = "8.8.8.8",
                    targetPort = 443,
                    isActive = true,
                    lastSeen = ts,
                ),
                BlockedAttempt(
                    id = "b-int",
                    source = "c-locked",
                    sourceName = "locked-worker",
                    sourceNetworks = listOf("locked_net"),
                    targetIp = "172.20.0.5",
                    targetPort = 5432,
                    targetContainerId = "c-db",
                    targetContainerName = "db",
                    targetNetwork = "backend_iso",
                    isActive = true,
                    lastSeen = ts,
                ),
            ),
            blockedCounters = listOf(
                ContainerBlockedCounter(
                    containerId = "c-locked",
                    containerName = "locked-worker",
                    networks = listOf("locked_net"),
                    noRouteCount = 3,
                    tcpFailCount = 1,
                    lastSeen = ts,
                ),
            ),
        )

        val result = NetworkAuditEngine.compute(snap, historyWindowSeconds = 259200L, hideExternalBlocked = false)
        assertEquals(5, result.reports.size)

        // Blocked internal network is boosted to index 0
        assertEquals("locked_net", result.reports[0].network.name)
        assertEquals(NetworkIsolationStatus.ALREADY_INTERNAL, result.reports[0].status)
        assertTrue(result.reports[0].hasBlockedAttempts)
        assertEquals(6, result.reports[0].totalBlockedEvents)

        val byName = result.reports.associateBy { it.network.name }
        assertEquals(NetworkIsolationStatus.ISOLATABLE, byName["backend_iso"]?.status)
        assertEquals(NetworkIsolationStatus.HAS_EXTERNAL_TRAFFIC, byName["egress_net"]?.status)
        assertEquals(NetworkIsolationStatus.HOST_OR_PORTS, byName["web_pub"]?.status)
        assertEquals(NetworkIsolationStatus.SHARED_ONLY, byName["proxy"]?.status)

        // Cross-network pair between backend_iso and proxy via c-api
        assertEquals(1, result.pairs.size)
        val pair = result.pairs.first()
        assertEquals("backend_iso", pair.networkA)
        assertEquals("proxy", pair.networkB)
        assertEquals(listOf("api"), pair.bridgeContainers)
        assertTrue("TCP :5432 (PostgreSQL)" in pair.ports)

        // Hide external blocked filter
        val filtered = NetworkAuditEngine.compute(snap, historyWindowSeconds = 259200L, hideExternalBlocked = true)
        assertEquals(1, filtered.externalBlockedCount)
        assertEquals(1, filtered.blockedAttempts.size)
        assertEquals("b-int", filtered.blockedAttempts.first().id)
    }
}
