package de.fisch981.contrack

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
import androidx.compose.material.icons.filled.Label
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import de.fisch981.contrack.ui.ConnectionStatus
import de.fisch981.contrack.ui.InspectorTarget
import de.fisch981.contrack.ui.TopologyViewModel
import de.fisch981.contrack.ui.components.BadgePill
import de.fisch981.contrack.ui.components.FilterBarSheet
import de.fisch981.contrack.ui.components.InspectorBottomSheet
import de.fisch981.contrack.ui.components.IpAliasesBottomSheet
import de.fisch981.contrack.ui.screens.GraphScreen
import de.fisch981.contrack.ui.screens.NetworkAuditScreen
import de.fisch981.contrack.ui.screens.SettingsScreen
import de.fisch981.contrack.ui.screens.StacksScreen
import de.fisch981.contrack.ui.screens.TrafficScreen
import de.fisch981.contrack.ui.theme.ConTrackColors
import de.fisch981.contrack.ui.theme.ConTrackTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ConTrackTheme {
                ConTrackApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConTrackApp(vm: TopologyViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()
    val haptic = LocalHapticFeedback.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var filterSheetOpen by remember { mutableStateOf(false) }
    var aliasesSheetOpen by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, vm) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> vm.setAppInForeground(true)
                Lifecycle.Event.ON_STOP -> vm.setAppInForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val statusText = when {
        state.paused -> "PAUSED"
        state.connectionStatus == ConnectionStatus.MOCK -> "MOCK"
        state.connectionStatus == ConnectionStatus.LIVE -> "LIVE"
        state.connectionStatus == ConnectionStatus.CONNECTING -> "SYNC"
        else -> "OFFLINE"
    }
    val statusColor = when {
        state.paused -> ConTrackColors.AmberAccent
        state.connectionStatus == ConnectionStatus.MOCK -> ConTrackColors.AmberAccent
        state.connectionStatus == ConnectionStatus.LIVE -> ConTrackColors.EmeraldLive
        state.connectionStatus == ConnectionStatus.CONNECTING -> ConTrackColors.CyanInternal
        else -> ConTrackColors.RoseError
    }

    Scaffold(
        containerColor = ConTrackColors.CanvasBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ConTrackColors.Surface,
                    titleContentColor = ConTrackColors.TextPrimary,
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("CONTRACK", fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        BadgePill(statusText, statusColor)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        vm.togglePause()
                    }) {
                        Icon(
                            imageVector = if (state.paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = "Pause/Resume",
                            tint = if (state.paused) ConTrackColors.EmeraldLive else ConTrackColors.AmberAccent,
                        )
                    }
                    IconButton(onClick = {
                        aliasesSheetOpen = true
                        vm.loadIpAliases()
                    }) {
                        Icon(
                            imageVector = Icons.Default.Label,
                            contentDescription = "IP-Namen",
                            tint = ConTrackColors.CyanInternal,
                        )
                    }
                    IconButton(onClick = { filterSheetOpen = true }) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Filter",
                            tint = ConTrackColors.CyanInternal,
                        )
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = ConTrackColors.Surface) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = ConTrackColors.CyanInternal,
                    selectedTextColor = ConTrackColors.CyanInternal,
                    indicatorColor = ConTrackColors.CyanInternal.copy(alpha = 0.16f),
                    unselectedIconColor = ConTrackColors.TextSecondary,
                    unselectedTextColor = ConTrackColors.TextSecondary,
                )
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = {
                        if (selectedTab != 0) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedTab = 0
                    },
                    icon = { Icon(Icons.Default.Dns, contentDescription = null) },
                    label = { Text("Container", fontSize = 11.sp) },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = {
                        if (selectedTab != 1) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedTab = 1
                    },
                    icon = { Icon(Icons.Default.Hub, contentDescription = null) },
                    label = { Text("Graph", fontSize = 11.sp) },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = {
                        if (selectedTab != 2) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedTab = 2
                    },
                    icon = { Icon(Icons.Default.SwapVert, contentDescription = null) },
                    label = { Text("Traffic", fontSize = 11.sp) },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = {
                        if (selectedTab != 3) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedTab = 3
                    },
                    icon = { Icon(Icons.Default.VerifiedUser, contentDescription = null) },
                    label = { Text("Audit", fontSize = 11.sp) },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = {
                        if (selectedTab != 4) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedTab = 4
                    },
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

    if (aliasesSheetOpen) {
        IpAliasesBottomSheet(
            aliases = state.ipAliases,
            loading = state.ipAliasesLoading,
            saving = state.ipAliasesSaving,
            error = state.ipAliasesError,
            onSave = vm::saveIpAlias,
            onDelete = vm::deleteIpAlias,
            onDismiss = {
                aliasesSheetOpen = false
                vm.clearIpAliasesError()
            },
        )
    }
}
