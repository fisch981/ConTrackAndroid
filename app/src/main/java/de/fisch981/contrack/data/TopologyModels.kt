package de.fisch981.contrack.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PortMapping(
    @SerialName("container_port") val containerPort: Int,
    @SerialName("protocol") val protocol: String = "tcp",
    @SerialName("host_ip") val hostIp: String? = null,
    @SerialName("host_port") val hostPort: Int? = null,
)

@Serializable
data class MountInfo(
    @SerialName("type") val type: String = "bind",
    @SerialName("source") val source: String = "",
    @SerialName("destination") val destination: String = "",
    @SerialName("mode") val mode: String = "",
    @SerialName("rw") val rw: Boolean = true,
)

@Serializable
data class NetworkMembership(
    @SerialName("network_id") val networkId: String = "",
    @SerialName("network_name") val networkName: String = "",
    @SerialName("ip_address") val ipAddress: String = "",
    @SerialName("gateway") val gateway: String = "",
    @SerialName("mac_address") val macAddress: String = "",
    @SerialName("aliases") val aliases: List<String> = emptyList(),
)

@Serializable
data class ContainerStats(
    @SerialName("cpu_percent") val cpuPercent: Double = 0.0,
    @SerialName("memory_mb") val memoryMb: Double = 0.0,
    @SerialName("memory_limit_mb") val memoryLimitMb: Double = 0.0,
    @SerialName("memory_percent") val memoryPercent: Double = 0.0,
)

@Serializable
data class NetworkGroup(
    @SerialName("id") val id: String = "",
    @SerialName("name") val name: String = "",
    @SerialName("driver") val driver: String = "bridge",
    @SerialName("subnet") val subnet: String = "",
    @SerialName("gateway") val gateway: String = "",
    @SerialName("internal") val internal: Boolean = false,
    @SerialName("container_ids") val containerIds: List<String> = emptyList(),
)

@Serializable
data class ContainerNode(
    @SerialName("id") val id: String = "",
    @SerialName("short_id") val shortId: String = "",
    @SerialName("name") val name: String = "",
    @SerialName("image") val image: String = "",
    @SerialName("status") val status: String = "",
    @SerialName("state") val state: String = "running",
    @SerialName("pid") val pid: Int = 0,
    @SerialName("created") val created: String = "",
    @SerialName("primary_network") val primaryNetwork: String = "host",
    @SerialName("stack") val stack: String = "standalone",
    @SerialName("networks") val networks: List<NetworkMembership> = emptyList(),
    @SerialName("ports") val ports: List<PortMapping> = emptyList(),
    @SerialName("listening_ports") val listeningPorts: List<String> = emptyList(),
    @SerialName("mounts") val mounts: List<MountInfo> = emptyList(),
    @SerialName("stats") val stats: ContainerStats = ContainerStats(),
    @SerialName("labels") val labels: Map<String, String> = emptyMap(),
)

@Serializable
data class ExternalNode(
    @SerialName("id") val id: String = "",
    @SerialName("ip") val ip: String = "",
    @SerialName("hostname") val hostname: String? = null,
    @SerialName("is_private") val isPrivate: Boolean = false,
    @SerialName("ports") val ports: List<Int> = emptyList(),
    @SerialName("connection_count") val connectionCount: Int = 0,
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("last_seen") val lastSeen: String = "",
    @SerialName("is_tailscale") val isTailscale: Boolean = false,
)

@Serializable
data class ConnectionEdge(
    @SerialName("id") val id: String = "",
    @SerialName("source") val source: String = "",
    @SerialName("target") val target: String = "",
    @SerialName("source_ip") val sourceIp: String = "",
    @SerialName("source_port") val sourcePort: Int = 0,
    @SerialName("target_ip") val targetIp: String = "",
    @SerialName("target_port") val targetPort: Int = 0,
    @SerialName("protocol") val protocol: String = "tcp",
    @SerialName("state") val state: String = "ESTABLISHED",
    @SerialName("is_external") val isExternal: Boolean = false,
    @SerialName("network_name") val networkName: String? = null,
    @SerialName("target_hostname") val targetHostname: String? = null,
    @SerialName("count") val count: Int = 1,
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("first_seen") val firstSeen: String = "",
    @SerialName("last_seen") val lastSeen: String = "",
)

@Serializable
data class BlockedAttempt(
    @SerialName("id") val id: String = "",
    @SerialName("source") val source: String = "",
    @SerialName("source_name") val sourceName: String = "",
    @SerialName("source_networks") val sourceNetworks: List<String> = emptyList(),
    @SerialName("target_ip") val targetIp: String = "",
    @SerialName("target_port") val targetPort: Int = 0,
    @SerialName("protocol") val protocol: String = "tcp",
    @SerialName("target_container_id") val targetContainerId: String? = null,
    @SerialName("target_container_name") val targetContainerName: String? = null,
    @SerialName("target_network") val targetNetwork: String? = null,
    @SerialName("target_hostname") val targetHostname: String? = null,
    @SerialName("reason") val reason: String = "",
    @SerialName("count") val count: Int = 1,
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("first_seen") val firstSeen: String = "",
    @SerialName("last_seen") val lastSeen: String = "",
)

@Serializable
data class ContainerBlockedCounter(
    @SerialName("container_id") val containerId: String = "",
    @SerialName("container_name") val containerName: String = "",
    @SerialName("networks") val networks: List<String> = emptyList(),
    @SerialName("no_route_count") val noRouteCount: Int = 0,
    @SerialName("tcp_fail_count") val tcpFailCount: Int = 0,
    @SerialName("icmp_unreach_count") val icmpUnreachCount: Int = 0,
    @SerialName("first_seen") val firstSeen: String = "",
    @SerialName("last_seen") val lastSeen: String = "",
)

@Serializable
data class TopologySummary(
    @SerialName("total_containers") val totalContainers: Int = 0,
    @SerialName("active_containers") val activeContainers: Int = 0,
    @SerialName("total_networks") val totalNetworks: Int = 0,
    @SerialName("internal_edges") val internalEdges: Int = 0,
    @SerialName("external_edges") val externalEdges: Int = 0,
    @SerialName("external_targets") val externalTargets: Int = 0,
    @SerialName("historical_edges") val historicalEdges: Int = 0,
)

@Serializable
data class TopologySnapshot(
    @SerialName("timestamp") val timestamp: String = "",
    @SerialName("mock_mode") val mockMode: Boolean = false,
    @SerialName("summary") val summary: TopologySummary = TopologySummary(),
    @SerialName("networks") val networks: List<NetworkGroup> = emptyList(),
    @SerialName("containers") val containers: List<ContainerNode> = emptyList(),
    @SerialName("external_nodes") val externalNodes: List<ExternalNode> = emptyList(),
    @SerialName("edges") val edges: List<ConnectionEdge> = emptyList(),
    @SerialName("blocked_attempts") val blockedAttempts: List<BlockedAttempt> = emptyList(),
    @SerialName("blocked_counters") val blockedCounters: List<ContainerBlockedCounter> = emptyList(),
)

enum class GroupByMode(val label: String) {
    STACK("Stacks"),
    NETWORK("Netze"),
    IMAGE("Images"),
    FLAT("Flach"),
}

enum class FilterMode(val label: String) {
    ALL("Alle"),
    ACTIVE("Nur aktive"),
    INTERNAL("Nur interne"),
    EXTERNAL("Extern"),
}

enum class HistoryWindow(val seconds: Long, val label: String) {
    LIVE(0L, "Nur Live"),
    MIN_1(60L, "1 Min"),
    MIN_5(300L, "5 Min"),
    MIN_15(900L, "15 Min"),
    HOUR_1(3600L, "1 Std"),
    HOUR_6(21600L, "6 Std"),
    HOUR_24(86400L, "24 Std"),
    DAY_3(259200L, "3 Tage"),
    DAY_7(604800L, "7 Tage"),
}
