package de.fisch981.contrack.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.fisch981.contrack.data.FilterMode
import de.fisch981.contrack.data.GroupByMode
import de.fisch981.contrack.data.HistoryWindow
import de.fisch981.contrack.ui.PortProtoOption
import de.fisch981.contrack.ui.theme.ConTrackColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterBarSheet(
    visible: Boolean,
    groupBy: GroupByMode,
    filterMode: FilterMode,
    groupInternet: Boolean,
    historyWindow: HistoryWindow,
    selectedPortProtos: Set<String>,
    availablePortProtos: List<PortProtoOption>,
    onGroupByChange: (GroupByMode) -> Unit,
    onFilterModeChange: (FilterMode) -> Unit,
    onToggleGroupInternet: () -> Unit,
    onHistoryWindowChange: (HistoryWindow) -> Unit,
    onTogglePortProto: (String) -> Unit,
    onSelectProtocolOnly: (String) -> Unit,
    onClearPortProtos: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Filter & Darstellung", fontSize = 18.sp, fontWeight = FontWeight.Bold)

            Text("Gruppierung", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ConTrackColors.TextSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GroupByMode.entries.forEach { mode ->
                    FilterChip(
                        selected = groupBy == mode,
                        onClick = { onGroupByChange(mode) },
                        label = { Text(mode.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ConTrackColors.IndigoHist.copy(alpha = 0.25f),
                            selectedLabelColor = ConTrackColors.TextPrimary,
                        ),
                    )
                }
            }

            Text("Verbindungs-Filter", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ConTrackColors.TextSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterMode.entries.forEach { mode ->
                    FilterChip(
                        selected = filterMode == mode,
                        onClick = { onFilterModeChange(mode) },
                        label = { Text(mode.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ConTrackColors.CyanInternal.copy(alpha = 0.2f),
                            selectedLabelColor = ConTrackColors.CyanInternal,
                        ),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (groupInternet) ConTrackColors.CyanInternal.copy(alpha = 0.12f) else ConTrackColors.Card)
                    .clickable { onToggleGroupInternet() }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = null,
                        tint = if (groupInternet) ConTrackColors.CyanInternal else ConTrackColors.TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            text = "Internet-Ziele bündeln",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = ConTrackColors.TextPrimary,
                        )
                        Text(
                            text = "Öffentliche Ziele als ein Block",
                            fontSize = 11.sp,
                            color = ConTrackColors.TextSecondary,
                        )
                    }
                }
                Switch(
                    checked = groupInternet,
                    onCheckedChange = { onToggleGroupInternet() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ConTrackColors.CanvasBg,
                        checkedTrackColor = ConTrackColors.CyanInternal,
                    ),
                )
            }

            Text("Zeitraum vergangener Verbindungen", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ConTrackColors.TextSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HistoryWindow.entries.forEach { hw ->
                    FilterChip(
                        selected = historyWindow == hw,
                        onClick = { onHistoryWindowChange(hw) },
                        label = { Text(hw.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ConTrackColors.AmberAccent.copy(alpha = 0.22f),
                            selectedLabelColor = ConTrackColors.AmberAccent,
                        ),
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Ports & Protokolle (${availablePortProtos.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ConTrackColors.TextSecondary)
                Row {
                    TextButton(onClick = onClearPortProtos) { Text("Alle", fontSize = 11.sp) }
                    TextButton(onClick = { onSelectProtocolOnly("tcp") }) { Text("Nur TCP", fontSize = 11.sp) }
                    TextButton(onClick = { onSelectProtocolOnly("udp") }) { Text("Nur UDP", fontSize = 11.sp) }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                availablePortProtos.forEach { opt ->
                    val checked = opt.key in selectedPortProtos
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (checked) ConTrackColors.CyanInternal.copy(alpha = 0.12f) else ConTrackColors.Card)
                            .clickable { onTogglePortProto(opt.key) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { onTogglePortProto(opt.key) },
                                colors = CheckboxDefaults.colors(checkedColor = ConTrackColors.CyanInternal),
                            )
                            Text(
                                "${opt.protocol.uppercase()} :${opt.port}",
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium,
                            )
                            if (opt.serviceName != null) {
                                BadgePill(opt.serviceName, ConTrackColors.CyanInternal)
                            }
                        }
                        BadgePill("${opt.totalCount}", if (opt.hasActive) ConTrackColors.EmeraldLive else ConTrackColors.AmberAccent)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
