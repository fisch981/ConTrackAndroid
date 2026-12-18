package de.fisch981.contrack.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Label
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.fisch981.contrack.ui.theme.ConTrackColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IpAliasesBottomSheet(
    aliases: Map<String, String>,
    loading: Boolean,
    saving: Boolean,
    error: String?,
    onSave: (ip: String, name: String, onSuccess: () -> Unit) -> Unit,
    onDelete: (ip: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var ipInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ConTrackColors.CyanInternal,
        unfocusedBorderColor = ConTrackColors.Border,
        focusedTextColor = ConTrackColors.TextPrimary,
        unfocusedTextColor = ConTrackColors.TextPrimary,
        cursorColor = ConTrackColors.CyanInternal,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ConTrackColors.Surface,
        contentColor = ConTrackColors.TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(ConTrackColors.CyanInternal.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                        .border(1.dp, ConTrackColors.CyanInternal.copy(alpha = 0.35f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Label,
                        contentDescription = null,
                        tint = ConTrackColors.CyanInternal,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column {
                    Text(
                        text = "Eigene IP-Namen & Aliase",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = ConTrackColors.TextPrimary,
                    )
                    Text(
                        text = "Ordne externen IPs (z. B. Tailscale-Clients) feste Namen zu.",
                        fontSize = 11.sp,
                        color = ConTrackColors.TextSecondary,
                    )
                }
            }

            OutlinedTextField(
                value = ipInput,
                onValueChange = { ipInput = it },
                label = { Text("IP-Adresse", fontSize = 12.sp) },
                placeholder = { Text("z. B. 100.78.235.86", fontSize = 12.sp) },
                singleLine = true,
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
                colors = textFieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = nameInput,
                onValueChange = { if (it.length <= 80) nameInput = it },
                label = { Text("Name / Alias", fontSize = 12.sp) },
                placeholder = { Text("z. B. handy-thorsten", fontSize = 12.sp) },
                singleLine = true,
                textStyle = TextStyle(fontSize = 13.sp),
                colors = textFieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = {
                    onSave(ipInput, nameInput) {
                        ipInput = ""
                        nameInput = ""
                    }
                },
                enabled = !saving && ipInput.isNotBlank() && nameInput.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ConTrackColors.CyanInternal.copy(alpha = 0.2f),
                    contentColor = ConTrackColors.CyanInternal,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text(if (saving) "Speichern…" else "Speichern", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }

            if (error != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ConTrackColors.RoseError.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                        .border(1.dp, ConTrackColors.RoseError.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(text = error, fontSize = 12.sp, color = ConTrackColors.RoseError)
                }
            }

            HorizontalDivider(color = ConTrackColors.Border)

            val entries = remember(aliases) { aliases.entries.sortedBy { it.key } }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when {
                    loading -> Text("Lade Einträge…", fontSize = 12.sp, color = ConTrackColors.TextSecondary)
                    entries.isEmpty() -> Text(
                        "Noch keine eigenen IP-Namen hinterlegt.",
                        fontSize = 12.sp,
                        color = ConTrackColors.TextSecondary,
                    )
                    else -> entries.forEach { (ip, name) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ConTrackColors.CanvasBg, RoundedCornerShape(8.dp))
                                .border(1.dp, ConTrackColors.Border, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = name,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ConTrackColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = ip,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = ConTrackColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = {
                                    ipInput = ip
                                    nameInput = name
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Bearbeiten",
                                    tint = ConTrackColors.CyanInternal,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            IconButton(
                                onClick = { onDelete(ip) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Löschen",
                                    tint = ConTrackColors.RoseError,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
