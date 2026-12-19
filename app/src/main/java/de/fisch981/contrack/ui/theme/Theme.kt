package de.fisch981.contrack.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object ConTrackColors {
    val CanvasBg = Color(0xFF06090F)
    val Surface = Color(0xFF0D1320)
    val Card = Color(0xFF101829)
    val Border = Color(0xFF1E293B)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val CyanInternal = Color(0xFF00F0FF)
    val CyanInternalSelected = Color(0xFF5EF7FF)
    val PinkExternal = Color(0xFFFF3E8A)
    val PinkExternalSelected = Color(0xFFFF6BA6)
    val PurpleTailscale = Color(0xFFA855F7)
    val PurpleTailscaleSelected = Color(0xFFC084FC)
    val IndigoHist = Color(0xFF818CF8)
    val IndigoHistSelected = Color(0xFFA5B4FC)
    val AmberAccent = Color(0xFFF59E0B)
    val AmberAccentSelected = Color(0xFFFBBF24)
    val EmeraldLive = Color(0xFF00E676)
    val RoseError = Color(0xFFFB7185)

    // Web-GUI edge label pill colors
    val LabelInternalBg = Color(0xE6091524)
    val LabelInternalBorder = Color(0x7306B6D4)
    val LabelInternalText = Color(0xFFA5F3FC)

    val LabelExternalBg = Color(0xE61A0D1E)
    val LabelExternalBorder = Color(0x80EC4899)
    val LabelExternalText = Color(0xFFFBCFE8)

    val LabelHistInternalBg = Color(0xE6111326)
    val LabelHistInternalBorder = Color(0x73818CF8)
    val LabelHistInternalText = Color(0xFFC7D2FE)

    val LabelHistExternalBg = Color(0xE61B1409)
    val LabelHistExternalBorder = Color(0x73F59E0B)
    val LabelHistExternalText = Color(0xFFFDE68A)
}

private val DarkColors = darkColorScheme(
    primary = ConTrackColors.CyanInternal,
    onPrimary = Color(0xFF03151B),
    secondary = ConTrackColors.IndigoHist,
    tertiary = ConTrackColors.PinkExternal,
    background = ConTrackColors.CanvasBg,
    onBackground = ConTrackColors.TextPrimary,
    surface = ConTrackColors.Surface,
    onSurface = ConTrackColors.TextPrimary,
    surfaceVariant = ConTrackColors.Card,
    onSurfaceVariant = ConTrackColors.TextSecondary,
    outline = ConTrackColors.Border,
    error = ConTrackColors.RoseError,
)

@Composable
fun ConTrackTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content,
    )
}
