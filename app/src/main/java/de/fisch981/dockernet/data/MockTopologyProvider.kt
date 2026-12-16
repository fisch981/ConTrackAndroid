package de.fisch981.dockernet.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.Instant
import kotlin.math.max
import kotlin.math.round
import kotlin.math.sin

object MockTopologyProvider {
    private var tick = 0

    fun stream(intervalMs: Long = 2000L): Flow<TopologySnapshot> = flow {
        while (true) {
            emit(nextSnapshot())
            delay(intervalMs)
        }
    }

    fun nextSnapshot(): TopologySnapshot {
        tick += 1
        val t = tick
        val now = Instant.now()
        val nowIso = now.toString()
        fun agoIso(seconds: Long): String = now.minusSeconds(seconds).toString()
        fun jitter(base: Double, amp: Double, phase: Double): Double =
            round(max(0.1, base + sin(t * 0.7 + phase) * amp) * 10.0) / 10.0

        val networks = listOf(
            NetworkGroup(
                id = "net-proxy",
                name = "proxy",
                driver = "bridge",
                subnet = "172.20.0.0/16",
                gateway = "172.20.0.1",
                containerIds = listOf(
                    "c-traefik", "c-dockernet", "c-dozzle", "c-sidereal",
                    "c-immich", "c-n8n", "c-ntfy", "c-watchtower", "c-paperless",
                ),
            ),
            NetworkGroup(
                id = "net-sidereal",
                name = "sidereal",
                driver = "bridge",
                subnet = "172.21.0.0/16",
                gateway = "172.21.0.1",
                internal = true,
                containerIds = listOf("c-sidereal-db"),
            ),
            NetworkGroup(
                id = "net-immich",
                name = "immich",
                driver = "bridge",
                subnet = "172.22.0.0/16",
                gateway = "172.22.0.1",
                internal = true,
                containerIds = listOf("c-immich-pg", "c-immich-redis"),
            ),
        )

        val containers = listOf(
            ContainerNode(
                id = "c-traefik", shortId = "a1b2c3d4e5f0", name = "traefik",
                image = "traefik:latest", status = "Up 14 days (healthy)", state = "running",
                pid = 1042, primaryNetwork = "proxy", stack = "traefik",
                networks = listOf(NetworkMembership("net-proxy", "proxy", "172.20.0.2", "172.20.0.1")),
                ports = listOf(PortMapping(80, "tcp", "0.0.0.0", 80), PortMapping(443, "tcp", "0.0.0.0", 443)),
                listeningPorts = listOf("80/tcp", "443/tcp", "8080/tcp"),
                mounts = listOf(MountInfo("bind", "/var/run/docker.sock", "/var/run/docker.sock", "ro", false)),
                stats = ContainerStats(jitter(4.2, 2.1, 0.2), jitter(142.0, 6.0, 0.4), 4096.0, 3.5),
            ),
            ContainerNode(
                id = "c-dockernet", shortId = "f8e7d6c5b4a3", name = "dockernet",
                image = "dockernet:latest", status = "Up 2 hours", state = "running",
                pid = 4812, primaryNetwork = "proxy", stack = "dockernet",
                networks = listOf(NetworkMembership("net-proxy", "proxy", "172.20.0.12", "172.20.0.1")),
                ports = listOf(PortMapping(8000, "tcp")),
                listeningPorts = listOf("8000/tcp"),
                mounts = listOf(MountInfo("bind", "/var/run/docker.sock", "/var/run/docker.sock", "ro", false)),
                stats = ContainerStats(jitter(1.8, 0.8, 1.1), jitter(78.0, 3.0, 0.8), 4096.0, 1.9),
            ),
            ContainerNode(
                id = "c-dozzle", shortId = "99aa11bb22cc", name = "dozzle",
                image = "amir20/dozzle:latest", status = "Up 14 days", state = "running",
                pid = 1188, primaryNetwork = "proxy", stack = "dozzle",
                networks = listOf(NetworkMembership("net-proxy", "proxy", "172.20.0.5", "172.20.0.1")),
                ports = listOf(PortMapping(8080, "tcp")),
                listeningPorts = listOf("8080/tcp"),
                mounts = listOf(MountInfo("bind", "/var/run/docker.sock", "/var/run/docker.sock", "ro", false)),
                stats = ContainerStats(jitter(0.9, 0.4, 2.0), jitter(48.0, 2.0, 1.2), 4096.0, 1.2),
            ),
            ContainerNode(
                id = "c-sidereal", shortId = "77cc88dd99ee", name = "sidereal",
                image = "ghcr.io/sidereal-io/sidereal:latest", status = "Up 6 days", state = "running",
                pid = 2210, primaryNetwork = "proxy", stack = "sidereal",
                networks = listOf(
                    NetworkMembership("net-proxy", "proxy", "172.20.0.8", "172.20.0.1"),
                    NetworkMembership("net-sidereal", "sidereal", "172.21.0.3", "172.21.0.1"),
                ),
                ports = listOf(PortMapping(5000, "tcp")),
                listeningPorts = listOf("5000/tcp"),
                mounts = listOf(MountInfo("bind", "/opt/docker/stacks/sidereal/data", "/app/data", "rw", true)),
                stats = ContainerStats(jitter(6.4, 3.0, 0.9), jitter(312.0, 14.0, 0.3), 4096.0, 7.6),
            ),
            ContainerNode(
                id = "c-sidereal-db", shortId = "66bb77cc88dd", name = "sidereal-db",
                image = "postgres:16-alpine", status = "Up 6 days (healthy)", state = "running",
                pid = 2190, primaryNetwork = "sidereal", stack = "sidereal",
                networks = listOf(NetworkMembership("net-sidereal", "sidereal", "172.21.0.2", "172.21.0.1")),
                ports = listOf(PortMapping(5432, "tcp")),
                listeningPorts = listOf("5432/tcp"),
                mounts = listOf(MountInfo("bind", "/opt/docker/stacks/sidereal/postgres", "/var/lib/postgresql/data", "rw", true)),
                stats = ContainerStats(jitter(2.3, 1.1, 1.5), jitter(196.0, 8.0, 2.2), 4096.0, 4.8),
            ),
            ContainerNode(
                id = "c-immich", shortId = "55aa66bb77cc", name = "immich-server",
                image = "ghcr.io/immich-app/immich-server:release", status = "Up 10 days (healthy)", state = "running",
                pid = 3004, primaryNetwork = "proxy", stack = "immich",
                networks = listOf(
                    NetworkMembership("net-proxy", "proxy", "172.20.0.14", "172.20.0.1"),
                    NetworkMembership("net-immich", "immich", "172.22.0.4", "172.22.0.1"),
                ),
                ports = listOf(PortMapping(2283, "tcp")),
                listeningPorts = listOf("2283/tcp"),
                mounts = listOf(MountInfo("bind", "/mnt/media/photos", "/usr/src/app/upload", "rw", true)),
                stats = ContainerStats(jitter(14.5, 6.2, 0.5), jitter(680.0, 28.0, 1.0), 8192.0, 8.3),
            ),
            ContainerNode(
                id = "c-immich-pg", shortId = "44ff55ee66dd", name = "immich-postgres",
                image = "tensorchord/pgvecto-rs:pg14-v0.2.0", status = "Up 10 days (healthy)", state = "running",
                pid = 2980, primaryNetwork = "immich", stack = "immich",
                networks = listOf(NetworkMembership("net-immich", "immich", "172.22.0.2", "172.22.0.1")),
                ports = listOf(PortMapping(5432, "tcp")),
                listeningPorts = listOf("5432/tcp"),
                mounts = listOf(MountInfo("bind", "/opt/docker/stacks/immich/pgdata", "/var/lib/postgresql/data", "rw", true)),
                stats = ContainerStats(jitter(3.4, 1.4, 2.7), jitter(410.0, 12.0, 0.6), 4096.0, 10.0),
            ),
            ContainerNode(
                id = "c-immich-redis", shortId = "33ee44dd55cc", name = "immich-redis",
                image = "redis:7-alpine", status = "Up 10 days (healthy)", state = "running",
                pid = 2955, primaryNetwork = "immich", stack = "immich",
                networks = listOf(NetworkMembership("net-immich", "immich", "172.22.0.3", "172.22.0.1")),
                ports = listOf(PortMapping(6379, "tcp")),
                listeningPorts = listOf("6379/tcp"),
                stats = ContainerStats(jitter(0.7, 0.3, 1.9), jitter(34.0, 2.0, 1.1), 2048.0, 1.7),
            ),
            ContainerNode(
                id = "c-n8n", shortId = "22dd33cc44bb", name = "n8n",
                image = "n8nio/n8n:latest", status = "Up 8 days", state = "running",
                pid = 3512, primaryNetwork = "proxy", stack = "n8n",
                networks = listOf(NetworkMembership("net-proxy", "proxy", "172.20.0.19", "172.20.0.1")),
                ports = listOf(PortMapping(5678, "tcp")),
                listeningPorts = listOf("5678/tcp"),
                mounts = listOf(MountInfo("bind", "/opt/docker/stacks/n8n/data", "/home/node/.n8n", "rw", true)),
                stats = ContainerStats(jitter(5.1, 2.8, 3.1), jitter(355.0, 18.0, 2.4), 4096.0, 8.7),
            ),
            ContainerNode(
                id = "c-ntfy", shortId = "11cc22bb33aa", name = "ntfy",
                image = "binwiederhier/ntfy:latest", status = "Up 14 days (healthy)", state = "running",
                pid = 1402, primaryNetwork = "proxy", stack = "ntfy",
                networks = listOf(NetworkMembership("net-proxy", "proxy", "172.20.0.22", "172.20.0.1")),
                ports = listOf(PortMapping(80, "tcp")),
                listeningPorts = listOf("80/tcp"),
                stats = ContainerStats(jitter(0.4, 0.2, 0.7), jitter(29.0, 1.0, 0.5), 2048.0, 1.4),
            ),
            ContainerNode(
                id = "c-watchtower", shortId = "00bb11aa2299", name = "watchtower",
                image = "containrrr/watchtower:latest", status = "Up 14 days", state = "running",
                pid = 1620, primaryNetwork = "proxy", stack = "watchtower",
                networks = listOf(NetworkMembership("net-proxy", "proxy", "172.20.0.25", "172.20.0.1")),
                mounts = listOf(MountInfo("bind", "/var/run/docker.sock", "/var/run/docker.sock", "ro", false)),
                stats = ContainerStats(jitter(0.5, 0.3, 1.3), jitter(26.0, 2.0, 1.6), 2048.0, 1.3),
            ),
            ContainerNode(
                id = "c-paperless", shortId = "8899aabbccdd", name = "paperless-idle",
                image = "ghcr.io/paperless-ngx/paperless-ngx:latest", status = "Up 14 days (idle)", state = "running",
                pid = 3901, primaryNetwork = "proxy", stack = "paperless",
                networks = listOf(NetworkMembership("net-proxy", "proxy", "172.20.0.31", "172.20.0.1")),
                ports = listOf(PortMapping(8000, "tcp")),
                listeningPorts = listOf("8000/tcp"),
                stats = ContainerStats(0.2, 248.0, 4096.0, 6.1),
            ),
        )

        val liveEdges = mutableListOf(
            ConnectionEdge("e-traefik-dozzle", "c-traefik", "c-dozzle", "172.20.0.2", 48210, "172.20.0.5", 8080, "tcp", "ESTABLISHED", false, "proxy", null, 2, true, nowIso, nowIso),
            ConnectionEdge("e-traefik-sidereal", "c-traefik", "c-sidereal", "172.20.0.2", 49102, "172.20.0.8", 5000, "tcp", "ESTABLISHED", false, "proxy", null, 3, true, nowIso, nowIso),
            ConnectionEdge("e-traefik-immich", "c-traefik", "c-immich", "172.20.0.2", 51044, "172.20.0.14", 2283, "tcp", "ESTABLISHED", false, "proxy", null, 4, true, nowIso, nowIso),
            ConnectionEdge("e-traefik-dockernet", "c-traefik", "c-dockernet", "172.20.0.2", 52310, "172.20.0.12", 8000, "tcp", "ESTABLISHED", false, "proxy", null, 1, true, nowIso, nowIso),
            ConnectionEdge("e-sidereal-db", "c-sidereal", "c-sidereal-db", "172.21.0.3", 39200, "172.21.0.2", 5432, "tcp", "ESTABLISHED", false, "sidereal", null, 5, true, nowIso, nowIso),
            ConnectionEdge("e-immich-pg", "c-immich", "c-immich-pg", "172.22.0.4", 44112, "172.22.0.2", 5432, "tcp", "ESTABLISHED", false, "immich", null, 6, true, nowIso, nowIso),
            ConnectionEdge("e-immich-redis", "c-immich", "c-immich-redis", "172.22.0.4", 44201, "172.22.0.3", 6379, "tcp", "ESTABLISHED", false, "immich", null, 3, true, nowIso, nowIso),
            ConnectionEdge("e-n8n-ntfy", "c-n8n", "c-ntfy", "172.20.0.19", 41200, "172.20.0.22", 80, "tcp", "ESTABLISHED", false, "proxy", null, 1, true, nowIso, nowIso),
            ConnectionEdge("e-watchtower-ntfy", "c-watchtower", "c-ntfy", "172.20.0.25", 46710, "172.20.0.22", 80, "tcp", "ESTABLISHED", false, "proxy", null, 1, true, nowIso, nowIso),
            ConnectionEdge("e-n8n-github", "c-n8n", "ext:140.82.121.6", "172.20.0.19", 53412, "140.82.121.6", 443, "tcp", "ESTABLISHED", true, null, "api.github.com", 2, true, nowIso, nowIso),
            ConnectionEdge("e-watchtower-docker", "c-watchtower", "ext:54.236.113.205", "172.20.0.25", 58921, "54.236.113.205", 443, "tcp", "ESTABLISHED", true, null, "registry-1.docker.io", 1, true, nowIso, nowIso),
            ConnectionEdge("e-traefik-dns", "c-traefik", "ext:192.168.178.1", "172.20.0.2", 45120, "192.168.178.1", 53, "udp", "ESTABLISHED", true, null, "fritz.box", 1, true, nowIso, nowIso),
        )
        if (t % 2 == 0) {
            liveEdges.add(ConnectionEdge("e-n8n-openai", "c-n8n", "ext:104.18.7.192", "172.20.0.19", 59102, "104.18.7.192", 443, "tcp", "ESTABLISHED", true, null, "api.openai.com", 1, true, nowIso, nowIso))
        } else {
            liveEdges.add(ConnectionEdge("e-immich-cf", "c-immich", "ext:1.1.1.1", "172.20.0.14", 57011, "1.1.1.1", 443, "tcp", "ESTABLISHED", true, null, "one.one.one.one", 1, true, nowIso, nowIso))
        }

        val historicalEdges = listOf(
            ConnectionEdge("hist-paperless-redis", "c-paperless", "c-immich-redis", "172.20.0.31", 41982, "172.22.0.3", 6379, "tcp", "TIME_WAIT", false, "proxy", null, 1, false, agoIso(120), agoIso(35)),
            ConnectionEdge("hist-dozzle-traefik", "c-dozzle", "c-traefik", "172.20.0.5", 51204, "172.20.0.2", 8080, "tcp", "TIME_WAIT", false, "proxy", null, 1, false, agoIso(480), agoIso(180)),
            ConnectionEdge("hist-immich-github", "c-immich", "ext:140.82.121.6", "172.20.0.14", 54210, "140.82.121.6", 443, "tcp", "TIME_WAIT", true, null, "api.github.com", 1, false, agoIso(900), agoIso(720)),
            ConnectionEdge("hist-sidereal-openai", "c-sidereal", "ext:104.18.7.192", "172.20.0.8", 55880, "104.18.7.192", 443, "tcp", "TIME_WAIT", true, null, "api.openai.com", 2, false, agoIso(3200), agoIso(2700)),
            ConnectionEdge("hist-watchtower-cf", "c-watchtower", "ext:1.1.1.1", "172.20.0.25", 56122, "1.1.1.1", 443, "tcp", "TIME_WAIT", true, null, "one.one.one.one", 1, false, agoIso(15000), agoIso(14400)),
        )

        val externalNodes = listOf(
            ExternalNode("ext:140.82.121.6", "140.82.121.6", "api.github.com", false, listOf(443), 2, true, nowIso),
            ExternalNode("ext:54.236.113.205", "54.236.113.205", "registry-1.docker.io", false, listOf(443), 1, true, nowIso),
            ExternalNode("ext:192.168.178.1", "192.168.178.1", "fritz.box", true, listOf(53), 1, true, nowIso),
            ExternalNode("ext:104.18.7.192", "104.18.7.192", "api.openai.com", false, listOf(443), 1, t % 2 == 0, if (t % 2 == 0) nowIso else agoIso(2700)),
            ExternalNode("ext:1.1.1.1", "1.1.1.1", "one.one.one.one", false, listOf(443), 1, t % 2 != 0, if (t % 2 != 0) nowIso else agoIso(14400)),
        )

        val activeIds = buildSet {
            for (e in liveEdges) {
                add(e.source)
                if (!e.isExternal) add(e.target)
            }
        }

        return TopologySnapshot(
            timestamp = nowIso,
            mockMode = true,
            summary = TopologySummary(
                totalContainers = containers.size,
                activeContainers = activeIds.size,
                totalNetworks = networks.size,
                internalEdges = liveEdges.count { !it.isExternal },
                externalEdges = liveEdges.count { it.isExternal },
                externalTargets = externalNodes.size,
                historicalEdges = historicalEdges.size,
            ),
            networks = networks,
            containers = containers,
            externalNodes = externalNodes,
            edges = liveEdges + historicalEdges,
        )
    }
}
