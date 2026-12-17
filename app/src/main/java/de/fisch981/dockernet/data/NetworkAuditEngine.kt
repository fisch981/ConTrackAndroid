package de.fisch981.dockernet.data

enum class NetworkIsolationStatus {
    ALREADY_INTERNAL,
    ISOLATABLE,
    HAS_EXTERNAL_TRAFFIC,
    HOST_OR_PORTS,
    SHARED_ONLY,
}

data class NetworkAuditReport(
    val network: NetworkGroup,
    val status: NetworkIsolationStatus,
    val reason: String,
    val totalContainers: Int,
    val exclusiveContainers: List<ContainerNode>,
    val bridgeContainers: List<ContainerNode>,
    val publishedPortContainers: List<String>,
    val exclusiveExternalEdges: List<ConnectionEdge>,
    val connectedNetworks: List<String>,
    val blockedAttempts: List<BlockedAttempt>,
    val blockedCounters: List<ContainerBlockedCounter>,
    val hasBlockedAttempts: Boolean,
    val totalBlockedEvents: Int,
)

data class CrossNetworkPair(
    val id: String,
    val networkA: String,
    val networkB: String,
    val bridgeContainers: List<String>,
    val directEdges: List<ConnectionEdge>,
    val activeCount: Int,
    val historicalCount: Int,
    val ports: List<String>,
    val containerIds: List<String>,
)

data class NetworkAuditResult(
    val reports: List<NetworkAuditReport>,
    val pairs: List<CrossNetworkPair>,
    val blockedAttempts: List<BlockedAttempt>,
    val blockedCounters: List<ContainerBlockedCounter>,
    val externalBlockedCount: Int,
)

object NetworkAuditEngine {
    fun compute(
        snapshot: TopologySnapshot,
        historyWindowSeconds: Long = 259200L,
        hideExternalBlocked: Boolean = false,
    ): NetworkAuditResult {
        val snapshotNowMs = WellKnownPorts.parseIsoMillis(snapshot.timestamp) ?: System.currentTimeMillis()

        val scopedEdges = snapshot.edges.filter { e ->
            if (e.isActive) true
            else if (historyWindowSeconds <= 0L) false
            else {
                val lastMs = WellKnownPorts.parseIsoMillis(e.lastSeen)
                lastMs != null && (snapshotNowMs - lastMs) <= historyWindowSeconds * 1000L
            }
        }

        val rawScopedBlockedAttempts = snapshot.blockedAttempts.filter { a ->
            if (historyWindowSeconds <= 0L) a.isActive
            else if (a.isActive) true
            else {
                val lastMs = WellKnownPorts.parseIsoMillis(a.lastSeen)
                lastMs != null && (snapshotNowMs - lastMs) <= historyWindowSeconds * 1000L
            }
        }

        val externalBlockedCount = rawScopedBlockedAttempts.count { a ->
            a.targetContainerId == null && a.targetNetwork == null
        }

        val scopedBlockedAttempts = if (hideExternalBlocked) {
            rawScopedBlockedAttempts.filter { a ->
                a.targetContainerId != null || a.targetNetwork != null
            }
        } else {
            rawScopedBlockedAttempts
        }

        val scopedBlockedCounters = snapshot.blockedCounters.filter { c ->
            val lastMs = WellKnownPorts.parseIsoMillis(c.lastSeen) ?: return@filter false
            if (historyWindowSeconds <= 0L) {
                (snapshotNowMs - lastMs) <= 10_000L
            } else {
                (snapshotNowMs - lastMs) <= historyWindowSeconds * 1000L
            }
        }

        val containerById = snapshot.containers.associateBy { it.id }

        val netMembers = linkedMapOf<String, MutableList<ContainerNode>>()
        for (net in snapshot.networks) {
            netMembers[net.name] = mutableListOf()
        }
        for (c in snapshot.containers) {
            if (c.networks.isEmpty()) {
                netMembers.getOrPut("host") { mutableListOf() }.add(c)
            } else {
                for (m in c.networks) {
                    netMembers.getOrPut(m.networkName) { mutableListOf() }.add(c)
                }
            }
        }

        val reports = mutableListOf<NetworkAuditReport>()
        for (net in snapshot.networks) {
            val members = netMembers[net.name].orEmpty()
            if (members.isEmpty()) continue

            val exclusive = mutableListOf<ContainerNode>()
            val bridges = mutableListOf<ContainerNode>()
            val connectedSet = linkedSetOf<String>()

            for (c in members) {
                val otherNets = c.networks.map { it.networkName }.filter { it != net.name }
                if (otherNets.isEmpty()) {
                    exclusive.add(c)
                } else {
                    bridges.add(c)
                    connectedSet.addAll(otherNets)
                }
            }

            val exclusiveIds = exclusive.mapTo(hashSetOf()) { it.id }
            val exclusiveExternalEdges = scopedEdges.filter { it.isExternal && it.source in exclusiveIds }
            val publishedPortContainers = exclusive
                .filter { c -> c.ports.any { it.hostPort != null } }
                .map { it.name }

            val memberIds = members.mapTo(hashSetOf()) { it.id }
            val netBlockedAttempts = scopedBlockedAttempts.filter { a ->
                a.source in memberIds || net.name in a.sourceNetworks
            }
            val netBlockedCounters = scopedBlockedCounters.filter { c ->
                c.containerId in memberIds || net.name in c.networks
            }
            val totalBlockedEvents =
                netBlockedAttempts.sumOf { maxOf(1, it.count) } +
                    netBlockedCounters.sumOf { it.noRouteCount + it.tcpFailCount + it.icmpUnreachCount }
            val hasBlockedAttempts = netBlockedAttempts.isNotEmpty() || netBlockedCounters.isNotEmpty()

            val status: NetworkIsolationStatus
            val reason: String
            when {
                net.internal -> {
                    status = NetworkIsolationStatus.ALREADY_INTERNAL
                    reason = if (hasBlockedAttempts) {
                        "Achtung: Blockierte Verbindungsversuche in diesem internal: true-Netz erkannt ($totalBlockedEvents Vorfälle). Prüfen, ob internal: true hier zurückgenommen werden muss."
                    } else {
                        "Dieses Netzwerk ist bereits mit internal: true isoliert."
                    }
                }
                net.driver == "host" || net.name == "host" || publishedPortContainers.isNotEmpty() -> {
                    status = NetworkIsolationStatus.HOST_OR_PORTS
                    reason = if (net.driver == "host" || net.name == "host") {
                        "Host-Netzwerkstack (kann nicht als internal Bridge isoliert werden)."
                    } else {
                        "Exklusive Container veröffentlichen Host-Ports (${publishedPortContainers.joinToString(", ")})."
                    }
                }
                exclusiveExternalEdges.isNotEmpty() -> {
                    status = NetworkIsolationStatus.HAS_EXTERNAL_TRAFFIC
                    reason = "${exclusiveExternalEdges.size} ausgehende externe Verbindung(en) von exklusiven Containern erkannt."
                }
                exclusive.isEmpty() && bridges.isNotEmpty() -> {
                    status = NetworkIsolationStatus.SHARED_ONLY
                    reason = "Alle Container hängen zusätzlich in einem anderen Netz (z. B. proxy)."
                }
                else -> {
                    status = NetworkIsolationStatus.ISOLATABLE
                    reason = if (bridges.isNotEmpty()) {
                        "${exclusive.size} Backend-Container ohne externen Traffic; Bridge über ${bridges.joinToString(", ") { it.name }}."
                    } else {
                        "${exclusive.size} Container ohne beobachteten externen Traffic."
                    }
                }
            }

            reports.add(
                NetworkAuditReport(
                    network = net,
                    status = status,
                    reason = reason,
                    totalContainers = members.size,
                    exclusiveContainers = exclusive,
                    bridgeContainers = bridges,
                    publishedPortContainers = publishedPortContainers,
                    exclusiveExternalEdges = exclusiveExternalEdges,
                    connectedNetworks = connectedSet.sorted(),
                    blockedAttempts = netBlockedAttempts,
                    blockedCounters = netBlockedCounters,
                    hasBlockedAttempts = hasBlockedAttempts,
                    totalBlockedEvents = totalBlockedEvents,
                )
            )
        }

        val statusOrder = mapOf(
            NetworkIsolationStatus.ISOLATABLE to 0,
            NetworkIsolationStatus.HAS_EXTERNAL_TRAFFIC to 1,
            NetworkIsolationStatus.SHARED_ONLY to 2,
            NetworkIsolationStatus.HOST_OR_PORTS to 3,
            NetworkIsolationStatus.ALREADY_INTERNAL to 4,
        )
        fun reportPriority(r: NetworkAuditReport): Int =
            if (r.status == NetworkIsolationStatus.ALREADY_INTERNAL && r.hasBlockedAttempts) -1
            else statusOrder[r.status] ?: 99

        reports.sortWith(
            compareBy<NetworkAuditReport> { reportPriority(it) }
                .thenByDescending { it.totalContainers }
                .thenBy { it.network.name }
        )

        // Compute network-to-network communication pairs
        class MutablePair(val netA: String, val netB: String) {
            val bridges = linkedSetOf<String>()
            val edges = linkedMapOf<String, ConnectionEdge>()
            val containerIds = linkedSetOf<String>()
        }

        val pairMap = linkedMapOf<String, MutablePair>()
        fun ensurePair(a: String, b: String): MutablePair {
            val (netA, netB) = if (a <= b) a to b else b to a
            val key = "$netA<->$netB"
            return pairMap.getOrPut(key) { MutablePair(netA, netB) }
        }

        for (c in snapshot.containers) {
            val nets = c.networks.map { it.networkName }.distinct().sorted()
            for (i in nets.indices) {
                for (j in i + 1 until nets.size) {
                    val entry = ensurePair(nets[i], nets[j])
                    entry.bridges.add(c.name)
                    entry.containerIds.add(c.id)

                    for (e in scopedEdges) {
                        if (e.isExternal) continue
                        if (e.source == c.id || e.target == c.id) {
                            val peerId = if (e.source == c.id) e.target else e.source
                            val peerNets = containerById[peerId]?.networks?.map { it.networkName }.orEmpty()
                            if (nets[i] in peerNets || nets[j] in peerNets) {
                                entry.edges[e.id] = e
                                entry.containerIds.add(peerId)
                            }
                        }
                    }
                }
            }
        }

        for (e in scopedEdges) {
            if (e.isExternal) continue
            val src = containerById[e.source] ?: continue
            val dst = containerById[e.target] ?: continue
            val srcNets = src.networks.map { it.networkName }
            val dstNets = dst.networks.map { it.networkName }
            val shared = srcNets.any { it in dstNets }
            if (!shared && srcNets.isNotEmpty() && dstNets.isNotEmpty()) {
                val entry = ensurePair(srcNets.first(), dstNets.first())
                entry.edges[e.id] = e
                entry.containerIds.add(src.id)
                entry.containerIds.add(dst.id)
            }
        }

        val pairs = pairMap.entries.map { (id, entry) ->
            val directEdges = entry.edges.values.toList()
            val portLabels = directEdges.mapTo(linkedSetOf()) { e ->
                val svc = WellKnownPorts.getServiceName(e.protocol, e.targetPort)
                "${e.protocol.uppercase()} :${e.targetPort}" + (if (svc != null) " ($svc)" else "")
            }
            CrossNetworkPair(
                id = id,
                networkA = entry.netA,
                networkB = entry.netB,
                bridgeContainers = entry.bridges.sorted(),
                directEdges = directEdges,
                activeCount = directEdges.count { it.isActive },
                historicalCount = directEdges.count { !it.isActive },
                ports = portLabels.sorted(),
                containerIds = entry.containerIds.toList(),
            )
        }.sortedWith(compareBy<CrossNetworkPair> { it.networkA }.thenBy { it.networkB })

        return NetworkAuditResult(
            reports = reports,
            pairs = pairs,
            blockedAttempts = scopedBlockedAttempts,
            blockedCounters = scopedBlockedCounters,
            externalBlockedCount = externalBlockedCount,
        )
    }
}
