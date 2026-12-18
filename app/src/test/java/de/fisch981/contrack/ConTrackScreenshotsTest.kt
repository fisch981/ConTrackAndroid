package de.fisch981.contrack

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import de.fisch981.contrack.data.FilterMode
import de.fisch981.contrack.data.GroupByMode
import de.fisch981.contrack.data.HistoryWindow
import de.fisch981.contrack.data.MockTopologyProvider
import de.fisch981.contrack.ui.ConnectionStatus
import de.fisch981.contrack.ui.TopologyFilterEngine
import de.fisch981.contrack.ui.TopologyUiState
import de.fisch981.contrack.ui.screens.GraphScreen
import de.fisch981.contrack.ui.screens.NetworkAuditScreen
import de.fisch981.contrack.ui.screens.SettingsScreen
import de.fisch981.contrack.ui.screens.StacksScreen
import de.fisch981.contrack.ui.screens.TrafficScreen
import de.fisch981.contrack.ui.theme.ConTrackTheme
import org.junit.Rule
import org.junit.Test

class ConTrackScreenshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5,
        theme = "android:Theme.Material.NoActionBar",
    )

    private fun sampleState(): TopologyUiState {
        val snap = MockTopologyProvider.nextSnapshot()
        val filtered = TopologyFilterEngine.filter(
            snapshot = snap,
            groupBy = GroupByMode.STACK,
            filterMode = FilterMode.ALL,
            historyWindow = HistoryWindow.MIN_5,
            selectedPortProtos = emptySet(),
            searchQuery = "",
            selectedNodeIds = emptySet(),
            isolateSelected = false,
            groupInternet = false,
        )
        return TopologyUiState(
            snapshot = snap,
            filtered = filtered,
            connectionStatus = ConnectionStatus.LIVE,
        )
    }

    @Test
    fun captureContainers() {
        val state = sampleState()
        paparazzi.snapshot("01-containers") {
            ConTrackTheme {
                StacksScreen(
                    state = state,
                    onGroupByChange = {},
                    onSearchChange = {},
                    onInspect = {},
                )
            }
        }
    }

    @Test
    fun captureGraph() {
        val state = sampleState()
        paparazzi.snapshot("02-graph") {
            ConTrackTheme {
                GraphScreen(
                    state = state,
                    onGroupByChange = {},
                    onToggleMultiSelect = {},
                    onToggleNodeSelect = {},
                    onToggleIsolate = {},
                    onClearSelection = {},
                    onInspect = {},
                )
            }
        }
    }

    @Test
    fun captureTraffic() {
        val state = sampleState()
        paparazzi.snapshot("03-traffic") {
            ConTrackTheme {
                TrafficScreen(
                    state = state,
                    onFilterModeChange = {},
                    onInspect = {},
                )
            }
        }
    }

    @Test
    fun captureAudit() {
        val state = sampleState()
        paparazzi.snapshot("04-audit") {
            ConTrackTheme {
                NetworkAuditScreen(
                    state = state,
                    onShowInGraph = {},
                )
            }
        }
    }

    @Test
    fun captureSettings() {
        val state = sampleState()
        paparazzi.snapshot("05-settings") {
            ConTrackTheme {
                SettingsScreen(
                    state = state,
                    onSaveServerUrl = {},
                    onTrustLocalTlsChange = {},
                    onMockModeChange = {},
                    onTestHealth = { _, _ -> },
                )
            }
        }
    }
}
