package de.fisch981.contrack.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.fisch981.contrack.data.ContainerNode
import de.fisch981.contrack.data.GroupByMode
import de.fisch981.contrack.ui.ConnectionStatus
import de.fisch981.contrack.ui.InspectorTarget
import de.fisch981.contrack.ui.TopologyUiState
import de.fisch981.contrack.ui.components.BadgePill
import de.fisch981.contrack.ui.components.ForceMotionDurationScale
import de.fisch981.contrack.ui.components.SkeletonListPlaceholder
import de.fisch981.contrack.ui.components.TabPillSelector
import de.fisch981.contrack.ui.theme.ConTrackColors
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun StacksScreen(
    state: TopologyUiState,
    onGroupByChange: (GroupByMode) -> Unit,
    onSearchChange: (String) -> Unit,
    onInspect: (InspectorTarget) -> Unit,
) {
    val collapsed = remember { mutableStateMapOf<String, Boolean>() }
    val hasSearch = state.searchQuery.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ConTrackColors.CanvasBg),
    ) {
        // Search Bar
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchChange,
            singleLine = true,
            placeholder = { Text("Container, Stack, IP filtern...", fontSize = 13.sp, color = ConTrackColors.TextSecondary) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ConTrackColors.TextSecondary) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasSearch) {
                        BadgePill("${state.filtered.containers.size}", ConTrackColors.AmberAccent)
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Suche leeren", tint = ConTrackColors.TextSecondary)
                        }
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ConTrackColors.AmberAccent,
                unfocusedBorderColor = ConTrackColors.Border,
                focusedContainerColor = ConTrackColors.Surface,
                unfocusedContainerColor = ConTrackColors.Surface,
                focusedTextColor = ConTrackColors.TextPrimary,
                unfocusedTextColor = ConTrackColors.TextPrimary,
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )

        // Grouping Segmented Control (Stacks default)
        TabPillSelector(
            items = GroupByMode.entries,
            selectedItem = state.groupBy,
            label = { it.label },
            onSelect = onGroupByChange,
            accentColor = ConTrackColors.IndigoHist,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
        )

        // Groups & Containers (with skeleton handoff during initial connect)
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
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                state.filtered.groups.forEach { (groupName, members) ->
                    val isCollapsed = collapsed[groupName] == true
                    item(key = "hdr:$groupName") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ConTrackColors.Surface)
                                .border(1.dp, ConTrackColors.Border, RoundedCornerShape(12.dp))
                                .clickable { collapsed[groupName] = !isCollapsed }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(groupName, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = ConTrackColors.TextPrimary)
                                BadgePill("${members.size}", ConTrackColors.CyanInternal)
                            }
                            Icon(
                                imageVector = if (isCollapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                                contentDescription = null,
                                tint = ConTrackColors.TextSecondary,
                            )
                        }
                    }

                    if (!isCollapsed) {
                        items(members, key = { "$groupName:${it.id}" }) { container ->
                            val (activeCount, histCount) = state.filtered.edgeCountsByNode[container.id] ?: (0 to 0)
                            val isMatch = container.id in state.filtered.searchMatchedIds
                            ContainerCardItem(
                                container = container,
                                activeLinkCount = activeCount,
                                histLinkCount = histCount,
                                isSearchMatch = isMatch,
                                onClick = { onInspect(InspectorTarget.Container(container)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContainerCardItem(
    container: ContainerNode,
    activeLinkCount: Int,
    histLinkCount: Int,
    isSearchMatch: Boolean,
    onClick: () -> Unit,
) {
    val isRunning = container.state.equals("running", ignoreCase = true)
    val ip = container.networks.firstOrNull { it.networkName == container.primaryNetwork }?.ipAddress
        ?: container.networks.firstOrNull()?.ipAddress
        ?: "host"

    val borderColor = if (isSearchMatch) ConTrackColors.AmberAccent else ConTrackColors.Border

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ConTrackColors.Card)
            .border(if (isSearchMatch) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(if (isRunning) ConTrackColors.EmeraldLive else ConTrackColors.AmberAccent),
                )
                Text(container.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = ConTrackColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (activeLinkCount > 0) BadgePill("$activeLinkCount aktiv", ConTrackColors.CyanInternal)
                if (histLinkCount > 0) BadgePill("$histLinkCount hist", ConTrackColors.IndigoHist)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(container.image, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = ConTrackColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(ip, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = ConTrackColors.CyanInternal, modifier = Modifier.padding(start = 8.dp))
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("CPU", fontSize = 10.sp, color = ConTrackColors.TextSecondary)
                    Text("${"%.1f".format(container.stats.cpuPercent)}%", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = ConTrackColors.TextPrimary)
                }
                LinearProgressIndicator(
                    progress = { (container.stats.cpuPercent / 100.0).toFloat().coerceIn(0.03f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = ConTrackColors.CyanInternal,
                    trackColor = ConTrackColors.Border,
                )
            }
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("RAM", fontSize = 10.sp, color = ConTrackColors.TextSecondary)
                    Text("${container.stats.memoryMb.roundToInt()} MB", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = ConTrackColors.TextPrimary)
                }
                LinearProgressIndicator(
                    progress = { (container.stats.memoryPercent / 100.0).toFloat().coerceIn(0.03f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = ConTrackColors.IndigoHist,
                    trackColor = ConTrackColors.Border,
                )
            }
        }
    }
}
