package de.fisch981.dockernet.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.fisch981.dockernet.data.FilterMode
import de.fisch981.dockernet.data.WellKnownPorts
import de.fisch981.dockernet.ui.InspectorTarget
import de.fisch981.dockernet.ui.TopologyUiState
import de.fisch981.dockernet.ui.components.BadgePill
import de.fisch981.dockernet.ui.theme.DockerNetColors

@Composable
fun TrafficScreen(
    state: TopologyUiState,
    onFilterModeChange: (FilterMode) -> Unit,
    onInspect: (InspectorTarget) -> Unit,
) {
    val containerNames = state.snapshot?.containers?.associate { it.id to it.name }.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DockerNetColors.CanvasBg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterMode.entries.forEach { mode ->
                FilterChip(
                    selected = state.filterMode == mode,
                    onClick = { onFilterModeChange(mode) },
                    label = { Text(mode.label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = DockerNetColors.CyanInternal.copy(alpha = 0.2f),
                        selectedLabelColor = DockerNetColors.CyanInternal,
                    ),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.filtered.edges, key = { it.id }) { edge ->
                val srcName = containerNames[edge.source] ?: edge.source
                val dstName = if (edge.isExternal) edge.targetHostname ?: edge.targetIp else containerNames[edge.target] ?: edge.target
                val svc = WellKnownPorts.getServiceName(edge.protocol, edge.targetPort)
                val accent = when {
                    edge.isActive && edge.isExternal -> DockerNetColors.PinkExternal
                    edge.isActive -> DockerNetColors.CyanInternal
                    edge.isExternal -> DockerNetColors.AmberAccent
                    else -> DockerNetColors.IndigoHist
                }
                val age = if (!edge.isActive) "vor ${WellKnownPorts.formatRelativeAge(edge.lastSeen)}" else "AKTIV"

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(DockerNetColors.Card)
                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .clickable { onInspect(InspectorTarget.Edge(edge)) }
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "$srcName → $dstName",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            color = DockerNetColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        BadgePill(
                            age,
                            when {
                                edge.isActive -> DockerNetColors.EmeraldLive
                                edge.isExternal -> DockerNetColors.AmberAccent
                                else -> DockerNetColors.IndigoHist
                            },
                        )
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            BadgePill("${edge.protocol.uppercase()} :${edge.targetPort}", accent)
                            if (svc != null) BadgePill(svc, DockerNetColors.CyanInternal)
                            if (edge.count > 1) BadgePill("×${edge.count}", DockerNetColors.TextSecondary)
                        }
                        Text(
                            text = edge.networkName ?: if (edge.isExternal) "EXTERN" else "—",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = DockerNetColors.TextSecondary,
                        )
                    }
                }
            }
        }
    }
}
