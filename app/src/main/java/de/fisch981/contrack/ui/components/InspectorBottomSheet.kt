package de.fisch981.contrack.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.fisch981.contrack.data.TopologySnapshot
import de.fisch981.contrack.data.WellKnownPorts
import de.fisch981.contrack.ui.InspectorTarget
import de.fisch981.contrack.ui.TopologyFilterEngine
import de.fisch981.contrack.ui.theme.ConTrackColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InspectorBottomSheet(
    target: InspectorTarget?,
    snapshot: TopologySnapshot?,
    onDismiss: () -> Unit,
    onSelectContainerId: (String) -> Unit,
    onSelectEdgeId: (String) -> Unit,
) {
    if (target == null) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val containerNames = snapshot?.containers?.associate { it.id to it.name }.orEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ConTrackColors.Surface,
        contentColor = ConTrackColors.TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (target) {
                is InspectorTarget.Container -> {
                    val c = snapshot?.containers?.firstOrNull { it.id == target.node.id } ?: target.node
                    val relatedEdges = snapshot?.edges?.filter { it.source == c.id || it.target == c.id }.orEmpty()
                    val externalEdges = relatedEdges.filter { it.isExternal }
                    val isRunning = c.state.equals("running", ignoreCase = true)

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(c.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ConTrackColors.TextPrimary)
                        BadgePill(
                            c.state.uppercase(),
                            if (isRunning) ConTrackColors.EmeraldLive else ConTrackColors.AmberAccent,
                        )
                    }

                    InfoCard {
                        KeyValueRow("Image", c.image, mono = true)
                        KeyValueRow("Stack", c.stack.ifBlank { "standalone" }, valueColor = ConTrackColors.IndigoHist, mono = true)
                        KeyValueRow("Status", c.status, valueColor = ConTrackColors.EmeraldLive)
                        KeyValueRow("ID / PID", "${c.shortId} / ${c.pid}", mono = true)
                        KeyValueRow("CPU / RAM", "${"%.1f".format(c.stats.cpuPercent)}%  •  ${c.stats.memoryMb.roundToInt()} MB", valueColor = ConTrackColors.CyanInternal, mono = true)
                    }

                    InfoCard(title = "Docker-Netzwerke (${c.networks.size})") {
                        c.networks.forEach { n ->
                            KeyValueRow(n.networkName, n.ipAddress.ifBlank { "—" }, valueColor = ConTrackColors.CyanInternal, mono = true)
                        }
                    }

                    InfoCard(title = "Offene Ports & Sockets") {
                        if (c.ports.isEmpty() && c.listeningPorts.isEmpty()) {
                            Text("Keine exponierten Ports", fontSize = 12.sp, color = ConTrackColors.TextSecondary)
                        } else {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                c.ports.forEach { p ->
                                    val label = buildString {
                                        if (p.hostPort != null) append("${p.hostPort}→")
                                        append("${p.containerPort}/${p.protocol}")
                                    }
                                    BadgePill(label, ConTrackColors.CyanInternal)
                                }
                                c.listeningPorts.forEach { lp ->
                                    BadgePill("LISTEN $lp", ConTrackColors.EmeraldLive)
                                }
                            }
                        }
                    }

                    if (externalEdges.isNotEmpty()) {
                        InfoCard(title = "Ziel-Domains (${externalEdges.size})", borderColor = ConTrackColors.PinkExternal.copy(alpha = 0.4f)) {
                            externalEdges.forEach { e ->
                                val svc = WellKnownPorts.getServiceName(e.protocol, e.targetPort)
                                val portStr = ":${e.targetPort}/${e.protocol}" + (if (svc != null) " ($svc)" else "")
                                ClickableLinkRow(
                                    label = e.targetHostname ?: e.targetIp,
                                    trailing = portStr,
                                    trailingColor = if (e.isActive) ConTrackColors.PinkExternal else ConTrackColors.AmberAccent,
                                    onClick = { onSelectEdgeId(e.id) },
                                )
                            }
                        }
                    }

                    InfoCard(title = "Mounts (${c.mounts.size})") {
                        if (c.mounts.isEmpty()) {
                            Text("Keine Mounts", fontSize = 12.sp, color = ConTrackColors.TextSecondary)
                        } else {
                            c.mounts.forEach { m ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ConTrackColors.CanvasBg)
                                        .padding(8.dp),
                                ) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(m.destination, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = ConTrackColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                        BadgePill(if (m.rw) "RW" else "RO", if (m.rw) ConTrackColors.AmberAccent else ConTrackColors.EmeraldLive)
                                    }
                                    Text("← ${m.source}", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = ConTrackColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    InfoCard(title = "Verbindungen (${relatedEdges.size})") {
                        if (relatedEdges.isEmpty()) {
                            Text("Keine Verbindungen", fontSize = 12.sp, color = ConTrackColors.TextSecondary)
                        } else {
                            relatedEdges.forEach { e ->
                                val dir = if (e.source == c.id) "→" else "←"
                                val peer = if (e.isExternal) e.targetHostname ?: e.targetIp
                                else if (e.source == c.id) containerNames[e.target] ?: e.target
                                else containerNames[e.source] ?: e.source
                                val age = if (!e.isActive) " • vor ${WellKnownPorts.formatRelativeAge(e.lastSeen)}" else ""
                                val color = when {
                                    e.isActive && e.isExternal -> ConTrackColors.PinkExternal
                                    e.isActive -> ConTrackColors.CyanInternal
                                    e.isExternal -> ConTrackColors.AmberAccent
                                    else -> ConTrackColors.IndigoHist
                                }
                                ClickableLinkRow(
                                    label = "$dir $peer",
                                    trailing = ":${e.targetPort}/${e.protocol}$age",
                                    trailingColor = color,
                                    onClick = { onSelectEdgeId(e.id) },
                                )
                            }
                        }
                    }
                }

                is InspectorTarget.Edge -> {
                    val e = snapshot?.edges?.firstOrNull { it.id == target.edge.id } ?: target.edge
                    val srcName = containerNames[e.source] ?: e.source
                    val dstName = if (e.isExternal) e.targetHostname ?: e.targetIp else containerNames[e.target] ?: e.target
                    val svc = WellKnownPorts.getServiceName(e.protocol, e.targetPort)

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Verbindungsdetails", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        BadgePill(
                            if (e.isActive) "AKTIV" else "HISTORISCH",
                            if (e.isActive) ConTrackColors.EmeraldLive else ConTrackColors.AmberAccent,
                        )
                    }

                    InfoCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = srcName,
                                color = ConTrackColors.CyanInternal,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.clickable { onSelectContainerId(e.source) },
                            )
                            Text("→", color = ConTrackColors.TextSecondary)
                            Text(
                                text = dstName,
                                color = if (e.isExternal) ConTrackColors.PinkExternal else ConTrackColors.CyanInternal,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace,
                                modifier = if (!e.isExternal) Modifier.clickable { onSelectContainerId(e.target) } else Modifier,
                            )
                        }
                    }

                    InfoCard {
                        KeyValueRow("Protokoll / Status", "${e.protocol.uppercase()} • ${e.state}" + (if (svc != null) " ($svc)" else ""), valueColor = ConTrackColors.EmeraldLive, mono = true)
                        KeyValueRow("Quelle", "${e.sourceIp}:${e.sourcePort}", mono = true)
                        KeyValueRow("Ziel-IP & Port", "${e.targetIp}:${e.targetPort}", mono = true)
                        if (!e.targetHostname.isNullOrBlank()) {
                            KeyValueRow("Ziel-Domain (rDNS)", e.targetHostname, valueColor = ConTrackColors.PinkExternal, mono = true)
                        }
                        if (!e.networkName.isNullOrBlank()) {
                            KeyValueRow("Docker-Netzwerk", e.networkName, valueColor = ConTrackColors.CyanInternal, mono = true)
                        }
                        KeyValueRow("Sockets", e.count.toString(), mono = true)
                        if (e.firstSeen.isNotBlank()) {
                            KeyValueRow("Erstmals gesehen", e.firstSeen.substringAfter('T').take(8), mono = true)
                        }
                        if (e.lastSeen.isNotBlank()) {
                            val ageSuffix = if (!e.isActive) " (vor ${WellKnownPorts.formatRelativeAge(e.lastSeen)})" else ""
                            KeyValueRow("Zuletzt aktiv", e.lastSeen.substringAfter('T').take(8) + ageSuffix, mono = true)
                        }
                    }
                }

                is InspectorTarget.External -> {
                    val ext = snapshot?.externalNodes?.firstOrNull { it.id == target.node.id } ?: target.node
                    val isTs = TopologyFilterEngine.isTailscaleNode(ext)
                    val isLan = !isTs && ext.isPrivate
                    val accentColor = when {
                        !ext.isActive -> ConTrackColors.AmberAccent
                        isTs -> ConTrackColors.PurpleTailscale
                        isLan -> ConTrackColors.AmberAccent
                        else -> ConTrackColors.PinkExternal
                    }
                    val callers = snapshot?.edges?.filter { it.target == ext.id }.orEmpty()

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(ext.hostname ?: ext.ip, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        BadgePill(
                            if (!ext.isActive) "HIST" else if (isTs) "TAILSCALE" else if (isLan) "LAN" else "INTERNET",
                            accentColor,
                        )
                    }

                    InfoCard {
                        KeyValueRow("Reverse-DNS Domain", ext.hostname ?: "Nicht aufgelöst", valueColor = if (isTs) ConTrackColors.PurpleTailscale else ConTrackColors.PinkExternal, mono = true)
                        KeyValueRow("IP-Adresse", ext.ip, mono = true)
                        KeyValueRow("Ziel-Ports", ext.ports.joinToString(", ") { ":$it" }, mono = true)
                    }

                    InfoCard(title = "Zugreifende Container (${callers.size})") {
                        callers.forEach { e ->
                            ClickableLinkRow(
                                label = containerNames[e.source] ?: e.source,
                                trailing = ":${e.targetPort}/${e.protocol}",
                                trailingColor = if (!e.isActive) ConTrackColors.AmberAccent else if (isTs) ConTrackColors.PurpleTailscale else ConTrackColors.PinkExternal,
                                onClick = { onSelectContainerId(e.source) },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun InfoCard(
    title: String? = null,
    borderColor: Color = ConTrackColors.Border,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ConTrackColors.Card)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (title != null) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ConTrackColors.TextPrimary)
        }
        content()
    }
}

@Composable
private fun KeyValueRow(
    key: String,
    value: String,
    valueColor: Color = ConTrackColors.TextPrimary,
    mono: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(key, fontSize = 12.sp, color = ConTrackColors.TextSecondary)
        Text(
            text = value,
            fontSize = 12.sp,
            color = valueColor,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

@Composable
private fun ClickableLinkRow(
    label: String,
    trailing: String,
    trailingColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(ConTrackColors.CanvasBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = ConTrackColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(trailing, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = trailingColor)
    }
}

@Composable
fun BadgePill(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(text, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace, color = color)
    }
}
