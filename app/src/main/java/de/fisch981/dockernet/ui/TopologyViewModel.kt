package de.fisch981.dockernet.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.fisch981.dockernet.data.AppSettings
import de.fisch981.dockernet.data.ConnectionEdge
import de.fisch981.dockernet.data.ContainerNode
import de.fisch981.dockernet.data.ExternalNode
import de.fisch981.dockernet.data.FilterMode
import de.fisch981.dockernet.data.GroupByMode
import de.fisch981.dockernet.data.HistoryWindow
import de.fisch981.dockernet.data.MockTopologyProvider
import de.fisch981.dockernet.data.SettingsRepository
import de.fisch981.dockernet.data.TopologySnapshot
import de.fisch981.dockernet.data.TopologyWebSocketClient
import de.fisch981.dockernet.data.WellKnownPorts
import de.fisch981.dockernet.data.WsStreamEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PortProtoOption(
    val key: String,
    val protocol: String,
    val port: Int,
    val serviceName: String?,
    val totalCount: Int,
    val hasActive: Boolean,
)

sealed interface InspectorTarget {
    data class Container(val node: ContainerNode) : InspectorTarget
    data class Edge(val edge: ConnectionEdge) : InspectorTarget
    data class External(val node: ExternalNode) : InspectorTarget
}

enum class ConnectionStatus {
    CONNECTING,
    LIVE,
    MOCK,
    DISCONNECTED,
}

data class FilteredTopology(
    val containers: List<ContainerNode>,
    val externals: List<ExternalNode>,
    val edges: List<ConnectionEdge>,
    val availablePortProtos: List<PortProtoOption>,
    val searchMatchedIds: Set<String>,
    val groups: Map<String, List<ContainerNode>>,
    val edgeCountsByNode: Map<String, Pair<Int, Int>> = emptyMap(),
    val containerNames: Map<String, String> = emptyMap(),
    val structureKey: Int = 0,
)

object TopologyFilterEngine {
    const val INTERNET_NODE_ID = "ext:internet"

    fun collapseInternetTargets(snapshot: TopologySnapshot): TopologySnapshot {
        val internetExts = mutableListOf<ExternalNode>()
        val lanExts = mutableListOf<ExternalNode>()
        val internetExtIds = hashSetOf<String>()

        for (ext in snapshot.externalNodes) {
            if (ext.isPrivate) {
                lanExts.add(ext)
            } else {
                internetExts.add(ext)
                internetExtIds.add(ext.id)
            }
        }

        if (internetExts.isEmpty()) return snapshot

        val portSet = linkedSetOf<Int>()
        var totalConnections = 0
        var anyActive = false
        var latestSeen = ""

        for (ext in internetExts) {
            portSet.addAll(ext.ports)
            totalConnections += ext.connectionCount
            if (ext.isActive) anyActive = true
            if (ext.lastSeen.isNotEmpty() && (latestSeen.isEmpty() || ext.lastSeen > latestSeen)) {
                latestSeen = ext.lastSeen
            }
        }

        val aggregatedInternetNode = ExternalNode(
            id = INTERNET_NODE_ID,
            ip = "${internetExts.size} ${if (internetExts.size == 1) "Ziel" else "Ziele"}",
            hostname = "Internet",
            isPrivate = false,
            ports = portSet.sorted(),
            connectionCount = totalConnections,
            isActive = anyActive,
            lastSeen = latestSeen,
        )

        val nonInternetEdges = mutableListOf<ConnectionEdge>()
        val aggEdgeMap = linkedMapOf<String, ConnectionEdge>()

        for (edge in snapshot.edges) {
            if (!edge.isExternal || edge.target !in internetExtIds) {
                nonInternetEdges.add(edge)
                continue
            }

            val key = "${edge.source}|${edge.protocol}|${edge.targetPort}"
            val existing = aggEdgeMap[key]
            if (existing == null) {
                aggEdgeMap[key] = edge.copy(
                    id = "${edge.source.take(12)}->$INTERNET_NODE_ID:${edge.targetPort}/${edge.protocol}",
                    target = INTERNET_NODE_ID,
                    targetIp = "Internet",
                    targetHostname = "Internet",
                )
            } else {
                val mergedActive = existing.isActive || edge.isActive
                val firstSeen = when {
                    existing.firstSeen.isNotEmpty() && edge.firstSeen.isNotEmpty() ->
                        minOf(existing.firstSeen, edge.firstSeen)
                    else -> existing.firstSeen.ifEmpty { edge.firstSeen }
                }
                val lastSeen = when {
                    existing.lastSeen.isNotEmpty() && edge.lastSeen.isNotEmpty() ->
                        maxOf(existing.lastSeen, edge.lastSeen)
                    else -> existing.lastSeen.ifEmpty { edge.lastSeen }
                }
                aggEdgeMap[key] = existing.copy(
                    count = existing.count + edge.count,
                    isActive = mergedActive,
                    state = if (mergedActive) "ESTABLISHED" else existing.state,
                    firstSeen = firstSeen,
                    lastSeen = lastSeen,
                )
            }
        }

        return snapshot.copy(
            externalNodes = lanExts + aggregatedInternetNode,
            edges = nonInternetEdges + aggEdgeMap.values,
        )
    }

    fun getImageGroup(image: String): String {
        val withoutTag = image.substringBefore(":")
        val parts = withoutTag.split("/")
        return if (parts.size >= 2) "${parts[0]}/${parts[1]}" else parts.firstOrNull().orEmpty().ifBlank { "other" }
    }

    fun getGroupKey(container: ContainerNode, groupBy: GroupByMode): String = when (groupBy) {
        GroupByMode.STACK -> container.stack.ifBlank { "standalone" }
        GroupByMode.NETWORK -> container.primaryNetwork.ifBlank { "host" }
        GroupByMode.IMAGE -> getImageGroup(container.image)
        GroupByMode.FLAT -> "Alle Container"
    }

    fun filter(
        snapshot: TopologySnapshot,
        groupBy: GroupByMode,
        filterMode: FilterMode,
        historyWindow: HistoryWindow,
        selectedPortProtos: Set<String>,
        searchQuery: String,
        selectedNodeIds: Set<String>,
        isolateSelected: Boolean,
        groupInternet: Boolean = false,
    ): FilteredTopology {
        val effectiveSnapshot = if (groupInternet) collapseInternetTargets(snapshot) else snapshot
        val snapshotNowMs = WellKnownPorts.parseIsoMillis(effectiveSnapshot.timestamp) ?: System.currentTimeMillis()
        val query = searchQuery.trim().lowercase()

        // Available ports from all snapshot edges (active + historical)
        val portMap = linkedMapOf<String, PortProtoOption>()
        for (edge in effectiveSnapshot.edges) {
            val proto = edge.protocol.lowercase()
            val key = "$proto:${edge.targetPort}"
            val existing = portMap[key]
            if (existing != null) {
                portMap[key] = existing.copy(
                    totalCount = existing.totalCount + 1,
                    hasActive = existing.hasActive || edge.isActive,
                )
            } else {
                portMap[key] = PortProtoOption(
                    key = key,
                    protocol = proto,
                    port = edge.targetPort,
                    serviceName = WellKnownPorts.getServiceName(proto, edge.targetPort),
                    totalCount = 1,
                    hasActive = edge.isActive,
                )
            }
        }
        val availablePortProtos = portMap.values.sortedWith(
            compareBy<PortProtoOption> { it.protocol }.thenBy { it.port },
        )

        // 1. Filter edges by history window, direction & port/protocol
        var edges = effectiveSnapshot.edges.filter { e ->
            if (e.isActive) true
            else if (historyWindow.seconds <= 0L) false
            else {
                val lastMs = WellKnownPorts.parseIsoMillis(e.lastSeen)
                lastMs != null && (snapshotNowMs - lastMs) <= historyWindow.seconds * 1000L
            }
        }

        edges = when (filterMode) {
            FilterMode.EXTERNAL -> edges.filter { it.isExternal }
            FilterMode.INTERNAL -> edges.filter { !it.isExternal }
            FilterMode.ALL, FilterMode.ACTIVE -> edges
        }

        if (selectedPortProtos.isNotEmpty()) {
            edges = edges.filter { "${it.protocol.lowercase()}:${it.targetPort}" in selectedPortProtos }
        }

        val activeContainerIds = buildSet {
            for (e in edges) {
                add(e.source)
                if (!e.isExternal) add(e.target)
            }
        }

        // 2. Visible containers & externals (real filtering for filterMode, port/proto, search, and isolation)
        val hasPortFilter = selectedPortProtos.isNotEmpty()
        val isIsolating = isolateSelected && selectedNodeIds.size >= 2

        var visibleContainers = effectiveSnapshot.containers.filter { c ->
            when {
                isIsolating -> c.id in selectedNodeIds
                filterMode == FilterMode.ACTIVE || filterMode == FilterMode.INTERNAL || filterMode == FilterMode.EXTERNAL || hasPortFilter -> c.id in activeContainerIds
                else -> true
            }
        }
        var visibleContainerIds = visibleContainers.mapTo(hashSetOf()) { it.id }

        var visibleExternals = if (filterMode == FilterMode.INTERNAL) {
            emptyList()
        } else {
            effectiveSnapshot.externalNodes.filter { ext ->
                if (isIsolating && ext.id !in selectedNodeIds) return@filter false
                val hasRetainedEdge = edges.any { it.isExternal && it.target == ext.id && it.source in visibleContainerIds }
                if (isIsolating || filterMode == FilterMode.ACTIVE || filterMode == FilterMode.EXTERNAL || hasPortFilter) {
                    hasRetainedEdge || (isIsolating && ext.id in selectedNodeIds)
                } else {
                    ext.isActive || hasRetainedEdge
                }
            }
        }
        var visibleExtIds = visibleExternals.mapTo(hashSetOf()) { it.id }

        edges = edges.filter { e ->
            e.source in visibleContainerIds && (if (e.isExternal) e.target in visibleExtIds else e.target in visibleContainerIds)
        }

        // 3. Multi-select edge isolation
        if (isIsolating) {
            edges = edges.filter { it.source in selectedNodeIds && it.target in selectedNodeIds }
        }

        // 4. Search filtering (truly filters matching nodes and their relevant links)
        val searchMatchedIds = if (query.isEmpty()) {
            emptySet()
        } else {
            val matchedContainerIds = buildSet {
                for (c in visibleContainers) {
                    val ips = c.networks.joinToString(" ") { it.ipAddress }
                    if (
                        c.name.lowercase().contains(query) ||
                        c.image.lowercase().contains(query) ||
                        c.stack.lowercase().contains(query) ||
                        c.primaryNetwork.lowercase().contains(query) ||
                        ips.lowercase().contains(query)
                    ) {
                        add(c.id)
                    }
                }
            }
            val matchedExternalIds = buildSet {
                for (ext in visibleExternals) {
                    if (ext.ip.lowercase().contains(query) || ext.hostname.orEmpty().lowercase().contains(query)) {
                        add(ext.id)
                    }
                }
            }

            val keptContainerIds = if (matchedContainerIds.isNotEmpty() || matchedExternalIds.isEmpty()) {
                matchedContainerIds
            } else {
                edges.filter { it.isExternal && it.target in matchedExternalIds }
                    .mapTo(hashSetOf()) { it.source }
            }

            val keptExternalIds = buildSet {
                addAll(matchedExternalIds)
                for (e in edges) {
                    if (e.isExternal && e.source in keptContainerIds) {
                        add(e.target)
                    }
                }
            }

            visibleContainers = visibleContainers.filter { it.id in keptContainerIds }
            visibleContainerIds = keptContainerIds.toHashSet()
            visibleExternals = visibleExternals.filter { it.id in keptExternalIds }
            visibleExtIds = keptExternalIds.toHashSet()
            edges = edges.filter { e ->
                e.source in visibleContainerIds && (if (e.isExternal) e.target in visibleExtIds else e.target in visibleContainerIds)
            }

            (matchedContainerIds + matchedExternalIds).filterTo(hashSetOf()) {
                it in visibleContainerIds || it in visibleExtIds
            }
        }

        // 5. Group containers
        val grouped = linkedMapOf<String, MutableList<ContainerNode>>()
        for (c in visibleContainers) {
            val key = getGroupKey(c, groupBy)
            grouped.getOrPut(key) { mutableListOf() }.add(c)
        }
        val sortedGroups = grouped.entries
            .sortedWith(compareByDescending<Map.Entry<String, MutableList<ContainerNode>>> { it.value.size }.thenBy { it.key })
            .associate { it.key to it.value.sortedBy { c -> c.name } }

        // 6. Precompute O(1) lookup maps and stable structureKey (excludes volatile cpuPercent/timestamp)
        val activeCounts = HashMap<String, Int>(visibleContainers.size * 2)
        val histCounts = HashMap<String, Int>(visibleContainers.size * 2)
        for (e in edges) {
            if (e.isActive) {
                activeCounts[e.source] = (activeCounts[e.source] ?: 0) + 1
                activeCounts[e.target] = (activeCounts[e.target] ?: 0) + 1
            } else {
                histCounts[e.source] = (histCounts[e.source] ?: 0) + 1
                histCounts[e.target] = (histCounts[e.target] ?: 0) + 1
            }
        }
        val edgeCountsByNode = HashMap<String, Pair<Int, Int>>(visibleContainers.size + visibleExternals.size)
        for (c in visibleContainers) {
            edgeCountsByNode[c.id] = (activeCounts[c.id] ?: 0) to (histCounts[c.id] ?: 0)
        }
        for (ext in visibleExternals) {
            edgeCountsByNode[ext.id] = (activeCounts[ext.id] ?: 0) to (histCounts[ext.id] ?: 0)
        }
        val containerNames = visibleContainers.associate { it.id to it.name }

        var sHash = groupBy.hashCode()
        visibleContainers.asSequence().map { it.id }.sorted().forEach {
            sHash = 31 * sHash + it.hashCode()
        }
        visibleExternals.asSequence().map { it.id }.sorted().forEach {
            sHash = 31 * sHash + it.hashCode()
        }
        edges.asSequence().map { "${it.source}->${it.target}:${it.isExternal}" }.sorted().forEach {
            sHash = 31 * sHash + it.hashCode()
        }

        return FilteredTopology(
            containers = visibleContainers,
            externals = visibleExternals,
            edges = edges,
            availablePortProtos = availablePortProtos,
            searchMatchedIds = searchMatchedIds,
            groups = sortedGroups,
            edgeCountsByNode = edgeCountsByNode,
            containerNames = containerNames,
            structureKey = sHash,
        )
    }
}

data class TopologyUiState(
    val settings: AppSettings = AppSettings(),
    val snapshot: TopologySnapshot? = null,
    val filtered: FilteredTopology = FilteredTopology(emptyList(), emptyList(), emptyList(), emptyList(), emptySet(), emptyMap()),
    val connectionStatus: ConnectionStatus = ConnectionStatus.CONNECTING,
    val errorMessage: String? = null,
    val groupBy: GroupByMode = GroupByMode.STACK,
    val filterMode: FilterMode = FilterMode.ALL,
    val historyWindow: HistoryWindow = HistoryWindow.MIN_5,
    val selectedPortProtos: Set<String> = emptySet(),
    val searchQuery: String = "",
    val groupInternet: Boolean = false,
    val selectedNodeIds: Set<String> = emptySet(),
    val isolateSelected: Boolean = true,
    val multiSelectMode: Boolean = false,
    val paused: Boolean = false,
    val inspectorTarget: InspectorTarget? = null,
    val healthCheckResult: String? = null,
    val healthCheckRunning: Boolean = false,
)

class TopologyViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsRepo = SettingsRepository(application)
    private val _uiState = MutableStateFlow(TopologyUiState())
    val uiState: StateFlow<TopologyUiState> = _uiState.asStateFlow()

    private var streamJob: Job? = null
    private var recomputeJob: Job? = null
    private var lastStreamConfig: Triple<String, Boolean, Boolean>? = null

    init {
        viewModelScope.launch {
            settingsRepo.settings.collectLatest { settings ->
                val historyEnum = HistoryWindow.entries.firstOrNull { it.seconds == settings.defaultHistorySeconds } ?: HistoryWindow.MIN_5
                _uiState.update { it.copy(settings = settings, historyWindow = historyEnum, groupInternet = settings.groupInternet) }
                val streamConfig = Triple(settings.serverUrl, settings.trustLocalTls, settings.mockMode)
                if (streamConfig != lastStreamConfig) {
                    lastStreamConfig = streamConfig
                    restartStream(settings)
                }
            }
        }
    }

    private fun restartStream(settings: AppSettings) {
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            if (settings.mockMode) {
                _uiState.update { it.copy(connectionStatus = ConnectionStatus.MOCK, errorMessage = null) }
                MockTopologyProvider.stream(2000L).collect { snap ->
                    applySnapshot(snap, ConnectionStatus.MOCK, null)
                }
            } else {
                TopologyWebSocketClient.streamTopology(settings.serverUrl, settings.trustLocalTls).collect { event ->
                    when (event) {
                        is WsStreamEvent.Connecting -> {
                            _uiState.update { it.copy(connectionStatus = ConnectionStatus.CONNECTING) }
                        }
                        is WsStreamEvent.Connected -> {
                            applySnapshot(event.snapshot, ConnectionStatus.LIVE, null)
                        }
                        is WsStreamEvent.Disconnected -> {
                            _uiState.update { it.copy(connectionStatus = ConnectionStatus.DISCONNECTED, errorMessage = event.reason) }
                        }
                    }
                }
            }
        }
    }

    private suspend fun applySnapshot(snapshot: TopologySnapshot, status: ConnectionStatus, error: String?) {
        val current = _uiState.value
        if (current.paused && current.snapshot != null) {
            _uiState.update { it.copy(connectionStatus = status, errorMessage = error) }
            return
        }
        val filtered = withContext(Dispatchers.Default) {
            TopologyFilterEngine.filter(
                snapshot = snapshot,
                groupBy = current.groupBy,
                filterMode = current.filterMode,
                historyWindow = current.historyWindow,
                selectedPortProtos = current.selectedPortProtos,
                searchQuery = current.searchQuery,
                selectedNodeIds = current.selectedNodeIds,
                isolateSelected = current.isolateSelected,
                groupInternet = current.groupInternet,
            )
        }
        _uiState.update { state ->
            if (state.paused && state.snapshot != null) {
                state.copy(connectionStatus = status, errorMessage = error)
            } else {
                state.copy(
                    snapshot = snapshot,
                    filtered = filtered,
                    connectionStatus = status,
                    errorMessage = error,
                )
            }
        }
    }

    private fun recompute() {
        recomputeJob?.cancel()
        recomputeJob = viewModelScope.launch {
            val state = _uiState.value
            val snap = state.snapshot ?: return@launch
            val filtered = withContext(Dispatchers.Default) {
                TopologyFilterEngine.filter(
                    snapshot = snap,
                    groupBy = state.groupBy,
                    filterMode = state.filterMode,
                    historyWindow = state.historyWindow,
                    selectedPortProtos = state.selectedPortProtos,
                    searchQuery = state.searchQuery,
                    selectedNodeIds = state.selectedNodeIds,
                    isolateSelected = state.isolateSelected,
                    groupInternet = state.groupInternet,
                )
            }
            _uiState.update { it.copy(filtered = filtered) }
        }
    }

    fun setGroupBy(mode: GroupByMode) {
        _uiState.update { it.copy(groupBy = mode) }
        recompute()
    }

    fun setFilterMode(mode: FilterMode) {
        _uiState.update { it.copy(filterMode = mode) }
        recompute()
    }

    fun setHistoryWindow(window: HistoryWindow) {
        _uiState.update { it.copy(historyWindow = window) }
        recompute()
        viewModelScope.launch { settingsRepo.updateDefaultHistorySeconds(window.seconds) }
    }

    fun togglePortProto(key: String) {
        _uiState.update { state ->
            val next = state.selectedPortProtos.toMutableSet()
            if (!next.add(key)) next.remove(key)
            state.copy(selectedPortProtos = next)
        }
        recompute()
    }

    fun selectProtocolOnly(proto: String) {
        _uiState.update { state ->
            val keys = state.filtered.availablePortProtos
                .filter { it.protocol.equals(proto, ignoreCase = true) }
                .map { it.key }
                .toSet()
            state.copy(selectedPortProtos = keys)
        }
        recompute()
    }

    fun clearPortProtos() {
        _uiState.update { it.copy(selectedPortProtos = emptySet()) }
        recompute()
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        recompute()
    }

    fun togglePause() {
        _uiState.update { it.copy(paused = !it.paused) }
    }

    fun toggleGroupInternet() {
        val next = !_uiState.value.groupInternet
        _uiState.update { it.copy(groupInternet = next) }
        recompute()
        viewModelScope.launch { settingsRepo.updateGroupInternet(next) }
    }

    fun toggleMultiSelectMode() {
        _uiState.update { state ->
            val nextMode = !state.multiSelectMode
            state.copy(
                multiSelectMode = nextMode,
                selectedNodeIds = if (!nextMode) emptySet() else state.selectedNodeIds,
            )
        }
        recompute()
    }

    fun toggleNodeSelection(nodeId: String) {
        _uiState.update { state ->
            val next = state.selectedNodeIds.toMutableSet()
            if (!next.add(nodeId)) next.remove(nodeId)
            state.copy(selectedNodeIds = next, isolateSelected = next.size >= 2)
        }
        recompute()
    }

    fun toggleIsolateSelected() {
        _uiState.update { it.copy(isolateSelected = !it.isolateSelected) }
        recompute()
    }

    fun clearNodeSelection() {
        _uiState.update { it.copy(selectedNodeIds = emptySet(), multiSelectMode = false) }
        recompute()
    }

    fun showNodesInGraph(nodeIds: Collection<String>) {
        val ids = nodeIds.toSet()
        _uiState.update {
            it.copy(
                selectedNodeIds = ids,
                isolateSelected = ids.size >= 2,
                multiSelectMode = ids.size >= 2,
            )
        }
        recompute()
    }

    fun inspect(target: InspectorTarget?) {
        _uiState.update { it.copy(inspectorTarget = target) }
    }

    fun updateServerUrl(url: String) {
        viewModelScope.launch { settingsRepo.updateServerUrl(url) }
    }

    fun updateTrustLocalTls(trust: Boolean) {
        viewModelScope.launch { settingsRepo.updateTrustLocalTls(trust) }
    }

    fun updateMockMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateMockMode(enabled) }
    }

    fun testHealth(serverUrl: String, trustLocalTls: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(healthCheckRunning = true, healthCheckResult = null) }
            val result = TopologyWebSocketClient.checkHealth(serverUrl, trustLocalTls)
            _uiState.update {
                it.copy(
                    healthCheckRunning = false,
                    healthCheckResult = result.fold(
                        onSuccess = { body -> "OK: $body" },
                        onFailure = { err -> "Fehler: ${err.message}" },
                    ),
                )
            }
        }
    }
}
