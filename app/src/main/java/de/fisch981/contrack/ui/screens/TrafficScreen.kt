package de.fisch981.contrack.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.fisch981.contrack.data.ConnectionEdge
import de.fisch981.contrack.data.FilterMode
import de.fisch981.contrack.data.WellKnownPorts
import de.fisch981.contrack.ui.ConnectionStatus
import de.fisch981.contrack.ui.InspectorTarget
import de.fisch981.contrack.ui.TopologyUiState
import de.fisch981.contrack.ui.components.BadgePill
import de.fisch981.contrack.ui.components.ForceMotionDurationScale
import de.fisch981.contrack.ui.components.SkeletonListPlaceholder
import de.fisch981.contrack.ui.components.TabPillSelector
import de.fisch981.contrack.ui.theme.ConTrackColors
import kotlinx.coroutines.withContext

@Composable
fun TrafficScreen(
    state: TopologyUiState,
    onFilterModeChange: (FilterMode) -> Unit,
    onInspect: (InspectorTarget) -> Unit,
) {
    val containerNames = state.filtered.containerNames
    val sortedEdges = remember(state.filtered.edges) {
        state.filtered.edges.sortedWith(
            compareByDescending<ConnectionEdge> { it.isActive }
                .thenByDescending { WellKnownPorts.parseIsoMillis(it.lastSeen) ?: 0L }
                .thenBy { it.id }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ConTrackColors.CanvasBg),
    ) {
        TabPillSelector(
            items = FilterMode.entries,
            selectedItem = state.filterMode,
            label = { it.label },
            onSelect = onFilterModeChange,
            accentColor = ConTrackColors.CyanInternal,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )

        val isInitialLoading = state.snapshot == null && state.connectionStatus == ConnectionStatus.CONNECTING
        var cameFromSkeleton by remember { mutableStateOf(isInitialLoading) }
        val contentAlpha = remember { Animatable(if (isInitialLoading) 0f else 1f) }

        if (isInitialLoading) {
            cameFromSkeleton = true
            SkeletonListPlaceholder(count = 4, modifier = Modifier.fillMaxSize())
        } else {
            LaunchedEffect(cameFromSkeleton) {
                if (cameFromSkeleton) {
                    withContext(ForceMotionDurationScale) {
                        contentAlpha.animateTo(1f, tween(durationMillis = 180, easing = FastOutSlowInEasing))
                    }
                    cameFromSkeleton = false
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = contentAlpha.value },
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(sortedEdges, key = { it.id }) { edge ->
                    val srcName = containerNames[edge.source] ?: edge.source
                    val dstName = if (edge.isExternal) edge.targetHostname ?: edge.targetIp else containerNames[edge.target] ?: edge.target
                    val svc = WellKnownPorts.getServiceName(edge.protocol, edge.targetPort)
                    val accent = when {
                        edge.isActive && edge.isExternal -> ConTrackColors.PinkExternal
                        edge.isActive -> ConTrackColors.CyanInternal
                        edge.isExternal -> ConTrackColors.AmberAccent
                        else -> ConTrackColors.IndigoHist
                    }
                    val age = if (!edge.isActive) "vor ${WellKnownPorts.formatRelativeAge(edge.lastSeen)}" else "AKTIV"

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ConTrackColors.Card)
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
                                color = ConTrackColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            BadgePill(
                                age,
                                when {
                                    edge.isActive -> ConTrackColors.EmeraldLive
                                    edge.isExternal -> ConTrackColors.AmberAccent
                                    else -> ConTrackColors.IndigoHist
                                },
                            )
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                BadgePill("${edge.protocol.uppercase()} :${edge.targetPort}", accent)
                                if (svc != null) BadgePill(svc, ConTrackColors.CyanInternal)
                                if (edge.count > 1) BadgePill("×${edge.count}", ConTrackColors.TextSecondary)
                            }
                            Text(
                                text = edge.networkName ?: if (edge.isExternal) "EXTERN" else "—",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = ConTrackColors.TextSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}
