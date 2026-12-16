package de.fisch981.dockernet.ui.screens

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
import androidx.compose.material3.Switch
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
import de.fisch981.dockernet.BuildConfig
import de.fisch981.dockernet.ui.TopologyUiState
import de.fisch981.dockernet.ui.theme.DockerNetColors

@Composable
fun SettingsScreen(
    state: TopologyUiState,
    onSaveServerUrl: (String) -> Unit,
    onTrustLocalTlsChange: (Boolean) -> Unit,
    onMockModeChange: (Boolean) -> Unit,
    onTestHealth: (String, Boolean) -> Unit,
) {
    var urlDraft by remember(state.settings.serverUrl) { mutableStateOf(state.settings.serverUrl) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DockerNetColors.CanvasBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Server-Verbindung", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = DockerNetColors.TextPrimary)

        OutlinedTextField(
            value = urlDraft,
            onValueChange = { urlDraft = it },
            label = { Text("DockerNet Server-URL") },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = DockerNetColors.CyanInternal,
                unfocusedBorderColor = DockerNetColors.Border,
                focusedTextColor = DockerNetColors.TextPrimary,
                unfocusedTextColor = DockerNetColors.TextPrimary,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onSaveServerUrl(urlDraft) },
                colors = ButtonDefaults.buttonColors(containerColor = DockerNetColors.CyanInternal, contentColor = DockerNetColors.CanvasBg),
                modifier = Modifier.weight(1f),
            ) {
                Text("URL speichern", fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = { onTestHealth(urlDraft, state.settings.trustLocalTls) },
                enabled = !state.healthCheckRunning,
                colors = ButtonDefaults.buttonColors(containerColor = DockerNetColors.Card, contentColor = DockerNetColors.CyanInternal),
                modifier = Modifier.weight(1f),
            ) {
                Text(if (state.healthCheckRunning) "Prüfe..." else "Verbindung testen")
            }
        }

        if (state.healthCheckResult != null) {
            Text(
                text = state.healthCheckResult,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = if (state.healthCheckResult.startsWith("OK")) DockerNetColors.EmeraldLive else DockerNetColors.RoseError,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(DockerNetColors.Surface)
                    .border(1.dp, DockerNetColors.Border, RoundedCornerShape(10.dp))
                    .padding(12.dp),
            )
        }

        SettingToggleRow(
            title = "Lokale / Self-Signed Zertifikate akzeptieren",
            subtitle = "Für *.server1.lokal im Heimnetz / VPN",
            checked = state.settings.trustLocalTls,
            onCheckedChange = onTrustLocalTlsChange,
        )

        SettingToggleRow(
            title = "Offline Mock-Modus (server1.lokal Demo)",
            subtitle = "Realistische Live-Daten ohne Server-Verbindung",
            checked = state.settings.mockMode,
            onCheckedChange = onMockModeChange,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(DockerNetColors.Surface)
                .border(1.dp, DockerNetColors.Border, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("DockerNet Android", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = DockerNetColors.TextSecondary)
            Text("Paket: ${BuildConfig.APPLICATION_ID}", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = DockerNetColors.TextSecondary)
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
            .background(DockerNetColors.Surface)
            .border(1.dp, DockerNetColors.Border, RoundedCornerShape(12.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = DockerNetColors.TextPrimary)
            Text(subtitle, fontSize = 11.sp, color = DockerNetColors.TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = DockerNetColors.CanvasBg, checkedTrackColor = DockerNetColors.CyanInternal),
        )
    }
}
