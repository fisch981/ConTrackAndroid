package de.fisch981.dockernet

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import de.fisch981.dockernet.ui.ConnectionStatus
import de.fisch981.dockernet.ui.InspectorTarget
import de.fisch981.dockernet.ui.TopologyViewModel
import de.fisch981.dockernet.ui.components.BadgePill
import de.fisch981.dockernet.ui.components.FilterBarSheet
import de.fisch981.dockernet.ui.components.InspectorBottomSheet
import de.fisch981.dockernet.ui.screens.GraphScreen
import de.fisch981.dockernet.ui.screens.NetworkAuditScreen
import de.fisch981.dockernet.ui.screens.SettingsScreen
import de.fisch981.dockernet.ui.screens.StacksScreen
import de.fisch981.dockernet.ui.screens.TrafficScreen
import de.fisch981.dockernet.ui.theme.DockerNetColors
import de.fisch981.dockernet.ui.theme.DockerNetTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DockerNetTheme {
                DockerNetApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DockerNetApp(vm: TopologyViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var filterSheetOpen by remember { mutableStateOf(false) }

    val statusText = when {
        state.paused -> "PAUSED"
        state.connectionStatus == ConnectionStatus.MOCK -> "MOCK"
        state.connectionStatus == ConnectionStatus.LIVE -> "LIVE"
        state.connectionStatus == ConnectionStatus.CONNECTING -> "SYNC"
        else -> "OFFLINE"
    }
    val statusColor = when {
        state.paused -> DockerNetColors.AmberAccent
        state.connectionStatus == ConnectionStatus.MOCK -> DockerNetColors.AmberAccent
        state.connectionStatus == ConnectionStatus.LIVE -> DockerNetColors.EmeraldLive
        state.connectionStatus == ConnectionStatus.CONNECTING -> DockerNetColors.CyanInternal
        else -> DockerNetColors.RoseError
    }

    Scaffold(
        containerColor = DockerNetColors.CanvasBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DockerNetColors.Surface,
                    titleContentColor = DockerNetColors.TextPrimary,
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("DOCKERNET", fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        BadgePill(statusText, statusColor)
                    }
                },
                actions = {
                    IconButton(onClick = vm::togglePause) {
                        Icon(
                            imageVector = if (state.paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = "Pause/Resume",
                            tint = if (state.paused) DockerNetColors.EmeraldLive else DockerNetColors.AmberAccent,
                        )
                    }
                    IconButton(onClick = { filterSheetOpen = true }) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Filter",
                            tint = DockerNetColors.CyanInternal,
                        )
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = DockerNetColors.Surface) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = DockerNetColors.CyanInternal,
                    selectedTextColor = DockerNetColors.CyanInternal,
                    indicatorColor = DockerNetColors.CyanInternal.copy(alpha = 0.16f),
                    unselectedIconColor = DockerNetColors.TextSecondary,
                    unselectedTextColor = DockerNetColors.TextSecondary,
                )
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Dns, contentDescription = null) },
                    label = { Text("Container", fontSize = 11.sp) },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Hub, contentDescription = null) },
                    label = { Text("Graph", fontSize = 11.sp) },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.SwapVert, contentDescription = null) },
                    label = { Text("Traffic", fontSize = 11.sp) },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.VerifiedUser, contentDescription = null) },
                    label = { Text("Audit", fontSize = 11.sp) },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("Setup", fontSize = 11.sp) },
                    colors = navColors,
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (selectedTab) {
                0 -> StacksScreen(
                    state = state,
                    onGroupByChange = vm::setGroupBy,
                    onSearchChange = vm::setSearchQuery,
                    onInspect = vm::inspect,
                )
                1 -> GraphScreen(
                    state = state,
                    onGroupByChange = vm::setGroupBy,
                    onToggleMultiSelect = vm::toggleMultiSelectMode,
                    onToggleNodeSelect = vm::toggleNodeSelection,
                    onToggleIsolate = vm::toggleIsolateSelected,
                    onClearSelection = vm::clearNodeSelection,
                    onInspect = vm::inspect,
                )
                2 -> TrafficScreen(
                    state = state,
                    onFilterModeChange = vm::setFilterMode,
                    onInspect = vm::inspect,
                )
                3 -> NetworkAuditScreen(
                    state = state,
                    onShowInGraph = { ids ->
                        vm.showNodesInGraph(ids)
                        selectedTab = 1
                    },
                )
                else -> SettingsScreen(
                    state = state,
                    onSaveServerUrl = vm::updateServerUrl,
                    onTrustLocalTlsChange = vm::updateTrustLocalTls,
                    onMockModeChange = vm::updateMockMode,
                    onTestHealth = vm::testHealth,
                )
            }
        }
    }

    FilterBarSheet(
        visible = filterSheetOpen,
        groupBy = state.groupBy,
        filterMode = state.filterMode,
        groupInternet = state.groupInternet,
        historyWindow = state.historyWindow,
        selectedPortProtos = state.selectedPortProtos,
        availablePortProtos = state.filtered.availablePortProtos,
        onGroupByChange = vm::setGroupBy,
        onFilterModeChange = vm::setFilterMode,
        onToggleGroupInternet = vm::toggleGroupInternet,
        onHistoryWindowChange = vm::setHistoryWindow,
        onTogglePortProto = vm::togglePortProto,
        onSelectProtocolOnly = vm::selectProtocolOnly,
        onClearPortProtos = vm::clearPortProtos,
        onDismiss = { filterSheetOpen = false },
    )

    InspectorBottomSheet(
        target = state.inspectorTarget,
        snapshot = state.snapshot,
        onDismiss = { vm.inspect(null) },
        onSelectContainerId = { cid ->
            state.snapshot?.containers?.firstOrNull { it.id == cid }?.let {
                vm.inspect(InspectorTarget.Container(it))
            }
        },
        onSelectEdgeId = { eid ->
            state.snapshot?.edges?.firstOrNull { it.id == eid }?.let {
                vm.inspect(InspectorTarget.Edge(it))
            }
        },
    )
}
