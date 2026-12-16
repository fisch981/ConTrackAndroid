package de.fisch981.dockernet.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.fisch981.dockernet.data.ContainerNode
import de.fisch981.dockernet.data.GroupByMode
import de.fisch981.dockernet.ui.InspectorTarget
import de.fisch981.dockernet.ui.TopologyUiState
import de.fisch981.dockernet.ui.components.BadgePill
import de.fisch981.dockernet.ui.theme.DockerNetColors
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
            .background(DockerNetColors.CanvasBg),
    ) {
        // Search Bar
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchChange,
            singleLine = true,
            placeholder = { Text("Container, Stack, IP markieren...", fontSize = 13.sp, color = DockerNetColors.TextSecondary) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = DockerNetColors.TextSecondary) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasSearch) {
                        BadgePill("${state.filtered.searchMatchedIds.size}", DockerNetColors.AmberAccent)
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Suche leeren", tint = DockerNetColors.TextSecondary)
                        }
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = DockerNetColors.AmberAccent,
                unfocusedBorderColor = DockerNetColors.Border,
                focusedContainerColor = DockerNetColors.Surface,
                unfocusedContainerColor = DockerNetColors.Surface,
                focusedTextColor = DockerNetColors.TextPrimary,
                unfocusedTextColor = DockerNetColors.TextPrimary,
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )

        // Grouping Chips (Stacks default)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GroupByMode.entries.forEach { mode ->
                FilterChip(
                    selected = state.groupBy == mode,
                    onClick = { onGroupByChange(mode) },
                    label = { Text(mode.label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = DockerNetColors.IndigoHist.copy(alpha = 0.25f),
                        selectedLabelColor = DockerNetColors.TextPrimary,
                    ),
                )
            }
        }

        // Groups & Containers
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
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
                            .background(DockerNetColors.Surface)
                            .border(1.dp, DockerNetColors.Border, RoundedCornerShape(12.dp))
                            .clickable { collapsed[groupName] = !isCollapsed }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(groupName, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = DockerNetColors.TextPrimary)
                            BadgePill("${members.size}", DockerNetColors.CyanInternal)
                        }
                        Icon(
                            imageVector = if (isCollapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                            contentDescription = null,
                            tint = DockerNetColors.TextSecondary,
                        )
                    }
                }

                if (!isCollapsed) {
                    items(members, key = { "$groupName:${it.id}" }) { container ->
                        val activeEdges = state.filtered.edges.filter { it.source == container.id || it.target == container.id }
                        val isMatch = container.id in state.filtered.searchMatchedIds
                        val isDimmed = hasSearch && !isMatch
                        ContainerCardItem(
                            container = container,
                            activeLinkCount = activeEdges.count { it.isActive },
                            histLinkCount = activeEdges.count { !it.isActive },
                            isSearchMatch = isMatch,
                            isDimmed = isDimmed,
                            onClick = { onInspect(InspectorTarget.Container(container)) },
                        )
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
    isDimmed: Boolean,
    onClick: () -> Unit,
) {
    val isRunning = container.state.equals("running", ignoreCase = true)
    val ip = container.networks.firstOrNull { it.networkName == container.primaryNetwork }?.ipAddress
        ?: container.networks.firstOrNull()?.ipAddress
        ?: "host"

    val borderColor = if (isSearchMatch) DockerNetColors.AmberAccent else DockerNetColors.Border

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isDimmed) 0.35f else 1f)
            .clip(RoundedCornerShape(12.dp))
            .background(DockerNetColors.Card)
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
                        .background(if (isRunning) DockerNetColors.EmeraldLive else DockerNetColors.AmberAccent),
                )
                Text(container.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = DockerNetColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (activeLinkCount > 0) BadgePill("$activeLinkCount aktiv", DockerNetColors.CyanInternal)
                if (histLinkCount > 0) BadgePill("$histLinkCount hist", DockerNetColors.IndigoHist)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(container.image, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = DockerNetColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(ip, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = DockerNetColors.CyanInternal, modifier = Modifier.padding(start = 8.dp))
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("CPU", fontSize = 10.sp, color = DockerNetColors.TextSecondary)
                    Text("${"%.1f".format(container.stats.cpuPercent)}%", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = DockerNetColors.TextPrimary)
                }
                LinearProgressIndicator(
                    progress = { (container.stats.cpuPercent / 100.0).toFloat().coerceIn(0.03f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = DockerNetColors.CyanInternal,
                    trackColor = DockerNetColors.Border,
                )
            }
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("RAM", fontSize = 10.sp, color = DockerNetColors.TextSecondary)
                    Text("${container.stats.memoryMb.roundToInt()} MB", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = DockerNetColors.TextPrimary)
                }
                LinearProgressIndicator(
                    progress = { (container.stats.memoryPercent / 100.0).toFloat().coerceIn(0.03f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = DockerNetColors.IndigoHist,
                    trackColor = DockerNetColors.Border,
                )
            }
        }
    }
}
