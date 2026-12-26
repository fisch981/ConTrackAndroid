package de.fisch981.contrack.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.fisch981.contrack.data.BlockedAttempt
import de.fisch981.contrack.data.ContainerBlockedCounter
import de.fisch981.contrack.data.CrossNetworkPair
import de.fisch981.contrack.data.HistoryWindow
import de.fisch981.contrack.data.NetworkAuditEngine
import de.fisch981.contrack.data.NetworkAuditReport
import de.fisch981.contrack.data.NetworkAuditResult
import de.fisch981.contrack.data.NetworkIsolationStatus
import de.fisch981.contrack.data.WellKnownPorts
import de.fisch981.contrack.ui.TopologyUiState
import de.fisch981.contrack.ui.components.BadgePill
import de.fisch981.contrack.ui.components.OriginAwareMenuContent
import de.fisch981.contrack.ui.theme.ConTrackColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class AuditSubTab { ISOLATION, PAIRS, BLOCKED }
private enum class AuditStatusFilter { ALL, ISOLATABLE, ALREADY_INTERNAL }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NetworkAuditScreen(
    state: TopologyUiState,
    onShowInGraph: (List<String>) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var activeTab by remember { mutableStateOf(AuditSubTab.ISOLATION) }
    var statusFilter by remember { mutableStateOf(AuditStatusFilter.ALL) }
    var auditWindow by remember { mutableStateOf(HistoryWindow.DAY_3) }
    var hideExternalBlocked by remember { mutableStateOf(false) }
    var windowMenuOpen by remember { mutableStateOf(false) }
    val expandedNets = remember { mutableStateMapOf<String, Boolean>() }

    val auditResult by produceState(
        initialValue = NetworkAuditResult(emptyList(), emptyList(), emptyList(), emptyList(), 0),
        state.snapshot,
        auditWindow,
        hideExternalBlocked,
    ) {
        val snap = state.snapshot
        value = if (snap == null) {
            NetworkAuditResult(emptyList(), emptyList(), emptyList(), emptyList(), 0)
        } else {
            withContext(Dispatchers.Default) {
                NetworkAuditEngine.compute(
                    snapshot = snap,
                    historyWindowSeconds = auditWindow.seconds,
                    hideExternalBlocked = hideExternalBlocked,
                )
            }
        }
    }

    val nowMs = remember(state.snapshot) {
        state.snapshot?.timestamp?.let { WellKnownPorts.parseIsoMillis(it) } ?: System.currentTimeMillis()
    }
    val internalNetNames = remember(state.snapshot) {
        state.snapshot?.networks?.filter { it.internal }?.mapTo(hashSetOf()) { it.name }.orEmpty()
    }

    val isolatableCount = auditResult.reports.count { it.status == NetworkIsolationStatus.ISOLATABLE }
    val alreadyInternalCount = auditResult.reports.count { it.status == NetworkIsolationStatus.ALREADY_INTERNAL }
    val externalTrafficCount = auditResult.reports.count { it.status == NetworkIsolationStatus.HAS_EXTERNAL_TRAFFIC }
    val blockedItemCount = auditResult.blockedAttempts.size + auditResult.blockedCounters.size

    val visibleReports = when (statusFilter) {
        AuditStatusFilter.ALL -> auditResult.reports
        AuditStatusFilter.ISOLATABLE -> auditResult.reports.filter { it.status == NetworkIsolationStatus.ISOLATABLE }
        AuditStatusFilter.ALREADY_INTERNAL -> auditResult.reports.filter { it.status == NetworkIsolationStatus.ALREADY_INTERNAL }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ConTrackColors.CanvasBg),
    ) {
        // Compact Mobile Header + Audit Window Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ConTrackColors.Surface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Netzwerk- & Isolations-Audit",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = ConTrackColors.TextPrimary,
                )
                Text(
                    text = "Verlaufsdaten & Isolations-Analyse",
                    fontSize = 11.sp,
                    color = ConTrackColors.TextSecondary,
                )
            }

            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(ConTrackColors.Card)
                        .border(1.dp, ConTrackColors.Border, RoundedCornerShape(8.dp))
                        .clickable { windowMenuOpen = true }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = ConTrackColors.AmberAccent,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = auditWindow.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = ConTrackColors.TextPrimary,
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Zeitraum wählen",
                        tint = ConTrackColors.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }

                DropdownMenu(
                    expanded = windowMenuOpen,
                    onDismissRequest = { windowMenuOpen = false },
                    modifier = Modifier.background(ConTrackColors.Surface),
                ) {
                    OriginAwareMenuContent(origin = TransformOrigin(1f, 0f)) {
                        HistoryWindow.entries.forEach { hw ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = hw.label,
                                        fontSize = 13.sp,
                                        color = if (hw == auditWindow) ConTrackColors.CyanInternal else ConTrackColors.TextPrimary,
                                        fontWeight = if (hw == auditWindow) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                onClick = {
                                    if (hw != auditWindow) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    auditWindow = hw
                                    windowMenuOpen = false
                                },
                            )
                        }
                    }
                }
            }
        }

        // Horizontally Scrollable KPI Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ConTrackColors.Surface.copy(alpha = 0.7f))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AuditKpiChip(
                icon = Icons.Default.Hub,
                label = "Netze",
                value = "${auditResult.reports.size}",
                accent = ConTrackColors.TextPrimary,
                selected = activeTab == AuditSubTab.ISOLATION && statusFilter == AuditStatusFilter.ALL,
                onClick = {
                    activeTab = AuditSubTab.ISOLATION
                    statusFilter = AuditStatusFilter.ALL
                },
            )
            AuditKpiChip(
                icon = Icons.Default.Shield,
                label = "Isolierbar",
                value = "$isolatableCount",
                accent = ConTrackColors.CyanInternal,
                selected = activeTab == AuditSubTab.ISOLATION && statusFilter == AuditStatusFilter.ISOLATABLE,
                onClick = {
                    activeTab = AuditSubTab.ISOLATION
                    statusFilter = if (statusFilter == AuditStatusFilter.ISOLATABLE) AuditStatusFilter.ALL else AuditStatusFilter.ISOLATABLE
                },
            )
            AuditKpiChip(
                icon = Icons.Default.CheckCircle,
                label = "Internal",
                value = "$alreadyInternalCount",
                accent = ConTrackColors.EmeraldLive,
                selected = activeTab == AuditSubTab.ISOLATION && statusFilter == AuditStatusFilter.ALREADY_INTERNAL,
                onClick = {
                    activeTab = AuditSubTab.ISOLATION
                    statusFilter = if (statusFilter == AuditStatusFilter.ALREADY_INTERNAL) AuditStatusFilter.ALL else AuditStatusFilter.ALREADY_INTERNAL
                },
            )
            AuditKpiChip(
                icon = Icons.Default.SwapHoriz,
                label = "Paare",
                value = if (externalTrafficCount > 0) "${auditResult.pairs.size} (${externalTrafficCount} ext)" else "${auditResult.pairs.size}",
                accent = ConTrackColors.PinkExternal,
                selected = activeTab == AuditSubTab.PAIRS,
                onClick = { activeTab = AuditSubTab.PAIRS },
            )
            AuditKpiChip(
                icon = Icons.Default.Block,
                label = "Blockiert",
                value = "$blockedItemCount",
                accent = if (blockedItemCount > 0) ConTrackColors.AmberAccent else ConTrackColors.TextSecondary,
                selected = activeTab == AuditSubTab.BLOCKED,
                onClick = { activeTab = AuditSubTab.BLOCKED },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ConTrackColors.Border),
        )

        // Scrollable Audit Body
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (activeTab) {
                AuditSubTab.ISOLATION -> {
                    if (visibleReports.isEmpty()) {
                        item {
                            EmptyAuditMessage("Keine passenden Docker-Netzwerke für diesen Filter.")
                        }
                    } else {
                        items(visibleReports, key = { it.network.name }) { report ->
                            val isExpanded = expandedNets[report.network.name] == true
                            IsolationReportCard(
                                report = report,
                                expanded = isExpanded,
                                onToggleExpand = { expandedNets[report.network.name] = !isExpanded },
                                onJumpToBlocked = { activeTab = AuditSubTab.BLOCKED },
                                onShowInGraph = {
                                    val ids = (report.exclusiveContainers + report.bridgeContainers).map { it.id }
                                    onShowInGraph(ids)
                                },
                            )
                        }
                    }
                }

                AuditSubTab.PAIRS -> {
                    if (auditResult.pairs.isEmpty()) {
                        item {
                            EmptyAuditMessage("Keine netzwerkübergreifenden Verbindungen oder Bridge-Container gefunden.")
                        }
                    } else {
                        items(auditResult.pairs, key = { it.id }) { pair ->
                            CrossNetworkPairCard(
                                pair = pair,
                                onShowInGraph = { onShowInGraph(pair.containerIds) },
                            )
                        }
                    }
                }

                AuditSubTab.BLOCKED -> {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ConTrackColors.Surface)
                                .border(1.dp, ConTrackColors.Border, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Externe Ziele ausblenden",
                                fontSize = 12.sp,
                                color = ConTrackColors.TextSecondary,
                            )
                            FilterChip(
                                selected = hideExternalBlocked,
                                onClick = { hideExternalBlocked = !hideExternalBlocked },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Public,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        text = if (auditResult.externalBlockedCount > 0) "Aus (${auditResult.externalBlockedCount})" else "Aus",
                                        fontSize = 11.sp,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ConTrackColors.CyanInternal.copy(alpha = 0.2f),
                                    selectedLabelColor = ConTrackColors.CyanInternal,
                                ),
                            )
                        }
                    }

                    if (blockedItemCount == 0) {
                        item {
                            val msg = if (hideExternalBlocked && auditResult.externalBlockedCount > 0) {
                                "Keine internen blockierten Verbindungsversuche (${auditResult.externalBlockedCount} externe ausgeblendet)."
                            } else {
                                "Keine blockierten Verbindungsversuche im gewählten Zeitraum erkannt."
                            }
                            EmptyAuditMessage(msg)
                        }
                    } else {
                        if (auditResult.blockedCounters.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Blockierte Routen (internal: true / OutNoRoutes & AttemptFails)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ConTrackColors.AmberAccent,
                                )
                            }
                            items(auditResult.blockedCounters, key = { "cnt:${it.containerId}" }) { cnt ->
                                BlockedCounterCard(
                                    counter = cnt,
                                    internalNetNames = internalNetNames,
                                    nowMs = nowMs,
                                    onShowInGraph = { onShowInGraph(listOf(cnt.containerId)) },
                                )
                            }
                        }

                        if (auditResult.blockedAttempts.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Blockierte Verbindungsziele (SYN_SENT Timeout)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ConTrackColors.RoseError,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            items(auditResult.blockedAttempts, key = { "att:${it.id}" }) { attempt ->
                                BlockedAttemptCard(
                                    attempt = attempt,
                                    nowMs = nowMs,
                                    onShowInGraph = {
                                        val ids = listOfNotNull(attempt.source, attempt.targetContainerId)
                                        onShowInGraph(ids)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditKpiChip(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (selected) accent.copy(alpha = 0.16f) else ConTrackColors.Card
    val border = if (selected) accent.copy(alpha = 0.75f) else ConTrackColors.Border

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
            Text(text = label, fontSize = 10.sp, color = accent.copy(alpha = 0.85f))
        }
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            color = accent,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IsolationReportCard(
    report: NetworkAuditReport,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onJumpToBlocked: () -> Unit,
    onShowInGraph: () -> Unit,
) {
    val (statusLabel, statusColor) = when (report.status) {
        NetworkIsolationStatus.ISOLATABLE -> "Isolierbar (internal: true)" to ConTrackColors.CyanInternal
        NetworkIsolationStatus.ALREADY_INTERNAL -> "Bereits isoliert" to ConTrackColors.EmeraldLive
        NetworkIsolationStatus.HAS_EXTERNAL_TRAFFIC -> "Externer Traffic" to ConTrackColors.PinkExternal
        NetworkIsolationStatus.HOST_OR_PORTS -> "Ports / Host" to ConTrackColors.AmberAccent
        NetworkIsolationStatus.SHARED_ONLY -> "Nur Bridge-Container" to ConTrackColors.IndigoHist
    }
    val cardBorder = if (report.hasBlockedAttempts && report.network.internal) {
        ConTrackColors.AmberAccent.copy(alpha = 0.7f)
    } else {
        statusColor.copy(alpha = 0.35f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ConTrackColors.Card)
            .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onToggleExpand)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Default.Hub, contentDescription = null, tint = ConTrackColors.CyanInternal, modifier = Modifier.size(16.dp))
                Text(
                    text = report.network.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = ConTrackColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BadgePill(report.network.driver, ConTrackColors.TextSecondary)
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = ConTrackColors.TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        if (report.network.subnet.isNotBlank()) {
            Text(
                text = report.network.subnet,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = ConTrackColors.TextSecondary,
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BadgePill(statusLabel, statusColor)
            if (report.hasBlockedAttempts) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(ConTrackColors.AmberAccent.copy(alpha = 0.16f))
                        .border(1.dp, ConTrackColors.AmberAccent.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .clickable(onClick = onJumpToBlocked)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = ConTrackColors.AmberAccent, modifier = Modifier.size(11.dp))
                    Text(
                        text = if (report.network.internal) "Blockiert – prüfen" else "Blockiert (${report.totalBlockedEvents})",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        color = ConTrackColors.AmberAccent,
                    )
                }
            }
        }

        Text(
            text = report.reason,
            fontSize = 12.sp,
            color = if (report.hasBlockedAttempts && report.network.internal) ConTrackColors.AmberAccent else ConTrackColors.TextSecondary,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${report.exclusiveContainers.size} exklusiv • ${report.bridgeContainers.size} Bridge",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = ConTrackColors.TextSecondary,
            )
            ShowInGraphButton(onClick = onShowInGraph)
        }

        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(ConTrackColors.Border),
                )

                // Exclusive containers
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Exklusive Container (${report.exclusiveContainers.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ConTrackColors.TextSecondary,
                    )
                    if (report.exclusiveContainers.isEmpty()) {
                        Text("Keine", fontSize = 11.sp, color = ConTrackColors.TextSecondary)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            report.exclusiveContainers.forEach { c ->
                                BadgePill(c.name, ConTrackColors.TextPrimary)
                            }
                        }
                    }
                }

                // Bridge containers
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val connSuffix = if (report.connectedNetworks.isNotEmpty()) " → ${report.connectedNetworks.joinToString(", ")}" else ""
                    Text(
                        text = "Bridge-Container (${report.bridgeContainers.size})$connSuffix",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ConTrackColors.TextSecondary,
                    )
                    if (report.bridgeContainers.isEmpty()) {
                        Text("Keine", fontSize = 11.sp, color = ConTrackColors.TextSecondary)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            report.bridgeContainers.forEach { c ->
                                BadgePill(c.name, ConTrackColors.IndigoHist)
                            }
                        }
                    }
                }

                // External targets of exclusive containers
                if (report.exclusiveExternalEdges.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Externe Ziele exklusiver Container (${report.exclusiveExternalEdges.size})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ConTrackColors.PinkExternal,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            report.exclusiveExternalEdges.take(8).forEach { e ->
                                BadgePill("${e.targetHostname ?: e.targetIp}:${e.targetPort}", ConTrackColors.PinkExternal)
                            }
                        }
                    }
                }

                // Blocked events inside this network
                if (report.hasBlockedAttempts) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Erkannte Blockaden (${report.totalBlockedEvents} Vorfälle)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ConTrackColors.AmberAccent,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            report.blockedCounters.forEach { c ->
                                BadgePill("${c.containerName}: ${c.noRouteCount}× NoRoute / ${c.tcpFailCount}× Fail", ConTrackColors.AmberAccent)
                            }
                            report.blockedAttempts.take(6).forEach { a ->
                                val target = a.targetContainerName ?: a.targetHostname ?: a.targetIp
                                BadgePill("${a.sourceName} → $target:${a.targetPort} (${a.count}×)", ConTrackColors.RoseError)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CrossNetworkPairCard(
    pair: CrossNetworkPair,
    onShowInGraph: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ConTrackColors.Card)
            .border(1.dp, ConTrackColors.IndigoHist.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(pair.networkA, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = ConTrackColors.CyanInternal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = ConTrackColors.IndigoHist, modifier = Modifier.size(16.dp))
                Text(pair.networkB, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = ConTrackColors.CyanInternal, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            ShowInGraphButton(onClick = onShowInGraph)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BadgePill("${pair.activeCount} aktiv", ConTrackColors.CyanInternal)
            if (pair.historicalCount > 0) {
                BadgePill("${pair.historicalCount} hist", ConTrackColors.IndigoHist)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Bridge-Container", fontSize = 11.sp, color = ConTrackColors.TextSecondary)
            if (pair.bridgeContainers.isEmpty()) {
                Text("Direktes Routing", fontSize = 11.sp, color = ConTrackColors.TextSecondary)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    pair.bridgeContainers.forEach { name ->
                        BadgePill(name, ConTrackColors.IndigoHist)
                    }
                }
            }
        }

        if (pair.ports.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Genutzte Ports", fontSize = 11.sp, color = ConTrackColors.TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    pair.ports.forEach { p ->
                        BadgePill(p, ConTrackColors.CyanInternal)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockedCounterCard(
    counter: ContainerBlockedCounter,
    internalNetNames: Set<String>,
    nowMs: Long,
    onShowInGraph: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ConTrackColors.Card)
            .border(1.dp, ConTrackColors.AmberAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Default.Block, contentDescription = null, tint = ConTrackColors.AmberAccent, modifier = Modifier.size(15.dp))
                Text(
                    text = counter.containerName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = ConTrackColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val age = WellKnownPorts.formatRelativeAge(counter.lastSeen, nowMs)
                if (age.isNotEmpty()) {
                    Text("vor $age", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = ConTrackColors.TextSecondary)
                }
                ShowInGraphButton(onClick = onShowInGraph)
            }
        }

        if (counter.networks.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                counter.networks.forEach { net ->
                    val isInternal = net in internalNetNames
                    BadgePill(
                        text = if (isInternal) "$net (internal: true)" else net,
                        color = if (isInternal) ConTrackColors.AmberAccent else ConTrackColors.TextSecondary,
                    )
                }
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BadgePill("OutNoRoutes: ${counter.noRouteCount}", ConTrackColors.AmberAccent)
            BadgePill("AttemptFails: ${counter.tcpFailCount}", ConTrackColors.RoseError)
            if (counter.icmpUnreachCount > 0) {
                BadgePill("ICMP Unreach: ${counter.icmpUnreachCount}", ConTrackColors.TextSecondary)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockedAttemptCard(
    attempt: BlockedAttempt,
    nowMs: Long,
    onShowInGraph: () -> Unit,
) {
    val svc = WellKnownPorts.getServiceName(attempt.protocol, attempt.targetPort)
    val targetLabel = attempt.targetContainerName ?: attempt.targetHostname ?: attempt.targetIp
    val age = WellKnownPorts.formatRelativeAge(attempt.lastSeen, nowMs)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ConTrackColors.Card)
            .border(1.dp, ConTrackColors.RoseError.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(attempt.sourceName, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = ConTrackColors.AmberAccent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = ConTrackColors.RoseError, modifier = Modifier.size(13.dp))
                Text("$targetLabel:${attempt.targetPort}", fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = ConTrackColors.RoseError, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            ShowInGraphButton(onClick = onShowInGraph)
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BadgePill(attempt.protocol.uppercase() + (if (svc != null) " ($svc)" else ""), ConTrackColors.TextSecondary)
            BadgePill("${attempt.count}×" + (if (age.isNotEmpty()) " • vor $age" else ""), if (attempt.isActive) ConTrackColors.RoseError else ConTrackColors.TextSecondary)
            if (!attempt.targetNetwork.isNullOrBlank()) {
                BadgePill("Netz: ${attempt.targetNetwork}", ConTrackColors.IndigoHist)
            }
        }

        Text(
            text = "Quell-Netz: ${attempt.sourceNetworks.joinToString(", ").ifBlank { "—" }} • Ziel-IP: ${attempt.targetIp}",
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            color = ConTrackColors.TextSecondary,
        )
    }
}

@Composable
private fun ShowInGraphButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ConTrackColors.Surface)
            .border(1.dp, ConTrackColors.CyanInternal.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(Icons.Default.Visibility, contentDescription = null, tint = ConTrackColors.CyanInternal, modifier = Modifier.size(12.dp))
        Text("Im Graph", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = ConTrackColors.CyanInternal)
    }
}

@Composable
private fun EmptyAuditMessage(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, fontSize = 13.sp, color = ConTrackColors.TextSecondary)
    }
}
