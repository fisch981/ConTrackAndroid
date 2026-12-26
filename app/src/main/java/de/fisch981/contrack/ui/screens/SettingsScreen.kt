package de.fisch981.contrack.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.fisch981.contrack.BuildConfig
import de.fisch981.contrack.data.TopologyWebSocketClient
import de.fisch981.contrack.ui.TopologyUiState
import de.fisch981.contrack.ui.components.ProgressActionButton
import de.fisch981.contrack.ui.components.SquashSwitch
import de.fisch981.contrack.ui.theme.ConTrackColors

@Composable
fun SettingsScreen(
    state: TopologyUiState,
    onSaveServerUrl: (String) -> Unit,
    onTrustLocalTlsChange: (Boolean) -> Unit,
    onMockModeChange: (Boolean) -> Unit,
    onTestHealth: (String, Boolean) -> Unit,
) {
    var urlDraft by remember(state.settings.serverUrl) { mutableStateOf(state.settings.serverUrl) }
    var urlError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ConTrackColors.CanvasBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Server-Verbindung", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ConTrackColors.TextPrimary)

        OutlinedTextField(
            value = urlDraft,
            onValueChange = {
                urlDraft = it
                urlError = null
            },
            label = { Text("ConTrack Server-URL") },
            isError = urlError != null,
            supportingText = urlError?.let { err -> { Text(err, color = ConTrackColors.RoseError, fontSize = 11.sp) } },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ConTrackColors.CyanInternal,
                unfocusedBorderColor = ConTrackColors.Border,
                focusedTextColor = ConTrackColors.TextPrimary,
                unfocusedTextColor = ConTrackColors.TextPrimary,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    if (TopologyWebSocketClient.isValidServerUrl(urlDraft)) {
                        urlError = null
                        onSaveServerUrl(urlDraft)
                    } else {
                        urlError = "Ungültige Server-URL (z. B. https://contrack.example.com)"
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ConTrackColors.CyanInternal, contentColor = ConTrackColors.CanvasBg),
                modifier = Modifier.weight(1f),
            ) {
                Text("URL speichern", fontWeight = FontWeight.SemiBold)
            }
            ProgressActionButton(
                loading = state.healthCheckRunning,
                idleLabel = "Verbindung testen",
                loadingLabel = "Prüfe...",
                onClick = { onTestHealth(urlDraft, state.settings.trustLocalTls) },
                colors = ButtonDefaults.buttonColors(containerColor = ConTrackColors.Card, contentColor = ConTrackColors.CyanInternal),
                modifier = Modifier.weight(1f),
            )
        }

        if (state.healthCheckResult != null) {
            Text(
                text = state.healthCheckResult,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = if (state.healthCheckResult.startsWith("OK")) ConTrackColors.EmeraldLive else ConTrackColors.RoseError,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ConTrackColors.Surface)
                    .border(1.dp, ConTrackColors.Border, RoundedCornerShape(10.dp))
                    .padding(12.dp),
            )
        }

        SettingToggleRow(
            title = "Lokale / Self-Signed Zertifikate akzeptieren",
            subtitle = "Für selbstsignierte Zertifikate im Heimnetz / VPN",
            checked = state.settings.trustLocalTls,
            onCheckedChange = onTrustLocalTlsChange,
        )

        SettingToggleRow(
            title = "Offline Mock-Modus (Demo-Daten)",
            subtitle = "Realistische Live-Daten ohne Server-Verbindung",
            checked = state.settings.mockMode,
            onCheckedChange = onMockModeChange,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ConTrackColors.Surface)
                .border(1.dp, ConTrackColors.Border, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("ConTrack Android", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = ConTrackColors.TextSecondary)
            Text("Paket: ${BuildConfig.APPLICATION_ID}", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = ConTrackColors.TextSecondary)
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ConTrackColors.Surface)
            .border(1.dp, ConTrackColors.Border, RoundedCornerShape(12.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = ConTrackColors.TextPrimary)
            Text(subtitle, fontSize = 11.sp, color = ConTrackColors.TextSecondary)
        }
        SquashSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = ConTrackColors.CanvasBg, checkedTrackColor = ConTrackColors.CyanInternal),
        )
    }
}
