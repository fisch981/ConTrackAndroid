# Changelog

All notable changes to ConTrack Android will be documented in this file.

---

## [1.6.1] - 2026-12-26

### Deutsch
- Untere Navigationsleiste auf gleitende Pill-Animation (SlidingPillSegmentedControl) und animierten Seitenwechsel (HorizontalPager) wie in ScaleHub umgestellt (auch bei System-Animator-Skala 0 aktiv).

### English
- Replaced the bottom navigation bar with a gliding pill selector (SlidingPillSegmentedControl) and animated page transitions (HorizontalPager) matching ScaleHub (active even with system animator scale 0).

## [1.6.0] - 2026-12-26

### Deutsch
- UI-Mikro-Interaktionen ergänzt: Tab pill glide mit Haptik (Container, Graph, Traffic), Toggle squash (Settings & Filter), Button to progress (Verbindungstest & IP-Aliase), Skeleton handoff beim Laden sowie Origin-aware Zeitraum-Menü im Audit (auch bei System-Animator-Skala 0 sichtbar).

### English
- Added UI micro-interactions: tab pill glide with haptics (Containers, Graph, Traffic), toggle squash (Settings & Filter), button-to-progress (health check & IP aliases), skeleton loading handoff, and origin-aware timeframe menu in Audit (visible even with system animator scale 0).

## [1.5.0] - 2026-12-19

### Deutsch
- Tailscale-Ziele (100.64.0.0/10 & fd7a:115c:a1e0::/48) separat als eigene Kategorie TAILSCALE in Violett darstellen und aus 'Internet bündeln' ausschließen.

### English
- Classify Tailscale targets (100.64.0.0/10 & fd7a:115c:a1e0::/48) separately as a violet TAILSCALE category and keep them ungrouped when 'Internet bündeln' is enabled.

## [1.4.0] - 2026-12-18

### Deutsch
- Automatisches Update

### English
- Automatic update

## [1.3.0] - 2026-12-18

### Deutsch
- Graph-Korridore: Vertikale Korridor-Ausweichlogik (`findClearVerticalX`) verhindert das Durchkreuzen von Gruppen- und Container-Boxen.

### English
- Graph corridors: Added vertical corridor obstacle avoidance (`findClearVerticalX`) to prevent edges from crossing group and container boxes.

## [1.2.3] - 2026-12-18

### Deutsch
- Public-Release-Vorbereitung: Neutrale Standard-Einstellungen (leere Server-URL, TLS-Prüfung standardmäßig aktiv), entkoppelte Keystore-Konfiguration, MIT-Lizenz und Paparazzi-Screenshots.

### English
- Public release preparation: neutral defaults (empty server URL, TLS verification enabled by default), decoupled keystore signing config, MIT license, and Paparazzi screenshots.

## [1.2.2] - 2026-12-17

### Deutsch
- Stabilität, Sicherheit & Performance optimiert (URL-Validierung, Android-8-13-Zeitstempel, Vordergrund-Stream, reaktiver Filter-Flow, Graph-Text-Caching und Live-Inspector).

### English
- Optimized stability, security & performance (URL validation, Android 8-13 timestamps, foreground-only stream, reactive filter flow, graph text caching, and live inspector).

## [1.2.1] - 2026-12-17

### Deutsch
- Graph-Arbeitsfläche per clipToBounds begrenzt, sodass hineingezoomte Knoten und Verbindungslinien nicht mehr über die Kopf- oder Fußleiste hinausragen.

### English
- Clipped the Graph canvas workspace with clipToBounds so zoomed-in nodes and connection lines no longer bleed over the header or bottom toolbar.

## [1.2.0] - 2026-12-17

### Deutsch
- Umbenennung zu ConTrack inkl. neuer Standard-Server-URL (https://contrack.server1.lokal) und automatischer Migration bestehender URL-Einstellungen.

### English
- Rebranded app to ConTrack with new default server URL (https://contrack.server1.lokal) and automatic migration of existing URL settings.

## [1.1.4] - 2026-12-17

### Deutsch
- Auswahl für 'Internet-Ziele bündeln' wird nun dauerhaft in den App-Einstellungen gespeichert und beim App-Start wiederhergestellt.

### English
- Persisted the 'Collapse internet targets' preference in DataStore so it is restored automatically on app start.

## [1.1.3] - 2026-12-17

### Deutsch
- Option zum Bündeln öffentlicher Internet-Ziele (Internet-Block) aus der Graph-Leiste in das Filter-Menü verschoben.

### English
- Moved the collapse-internet (Internet Block) toggle from the Graph bottom bar into the Filter sheet.

## [1.1.2] - 2026-12-17

### Deutsch
- Internet-Block aus der Web-GUI integriert: Alle öffentlichen Internet-Ziele lassen sich im Graph per Knopfdruck zu einem einzigen Internet-Block bündeln (LAN-Ziele bleiben separat).

### English
- Integrated the Web GUI Internet Block feature: collapse all public internet targets into a single aggregated Internet block in the Graph view with one tap (keeping LAN targets separate).

## [1.1.1] - 2026-12-17

### Deutsch
- Verbindungen im Graph sind jetzt direkt antippbar: fokussiert die gewählte Verbindung samt Start-/Ziel-Knoten und zeigt eine nicht-blockierende Fokus-Leiste mit Details-Button für das Verbindungs-Inspector-Sheet.

### English
- Connections in the Graph view can now be tapped directly: focuses the selected edge along with its source/target nodes and shows a non-blocking focus bar with a Details button to open the connection inspector sheet.

## [1.1.0] - 2026-12-17

### Deutsch
- Netzwerk- & Isolations-Audit aus der Web-GUI als eigenen, mobil-optimierten Tab (Audit) integriert: Isolations-Status mit aufklappbaren Karten, Netz-Paare, blockierte Routen/Verbindungsversuche, Zeitraum-Auswahl bis 7 Tage und direkter Sprung in den Graph.

### English
- Integrated the Web GUI Network & Isolation Audit as a dedicated mobile-optimized Audit tab: isolation reports with expandable cards, cross-network pairs, blocked routes/attempts, up to 7-day audit window, and direct Show-in-Graph jump.

## [1.0.6] - 2026-12-17

### Deutsch
- Umfangreiche Performance-Optimierung: Edge-Routing, Pfade, Text-Layouts und DAG-Geometrie im Graph gecacht, Viewport-Culling ergänzt, Filterung auf Dispatchers.Default ausgelagert, unnötigen WebSocket-Reconnect beim Zeitraum-Wechsel behoben und O(1)-Lookups in den Listen eingeführt.

### English
- Major performance optimization: memoized Graph edge routing, paths, text layouts, and DAG geometry, added viewport culling, moved filtering to Dispatchers.Default, prevented unnecessary WebSocket reconnects on history window change, and introduced O(1) lookups in list screens.

## [1.0.5] - 2026-12-17

### Deutsch
- Verbindungsfarben, Deckkraft, Strichstärken, Dash-Muster und Label-Pills im Graph, Traffic-Feed und Inspector exakt an die Web-GUI angepasst (Cyan/Pink aktiv, Indigo/Amber historisch).

### English
- Aligned connection colors, opacities, stroke widths, dash patterns, and label pills across Graph, Traffic feed, and Inspector 1:1 with the Web GUI (Cyan/Pink active, Indigo/Amber historical).

## [1.0.4] - 2026-12-16

### Deutsch
- Überlappungen im Graph behoben (feste Statusleiste und kollisionsfreie Fokus-Karte), verwirrenden Labels-Schalter entfernt und untere Aktionsleiste klar mit Mehrfachauswahl und Einpassen beschriftet.

### English
- Fixed UI overlaps in Graph view (non-overlapping stats strip and focus bar), removed the confusing Labels toggle, and labeled the bottom action bar clearly with Multi-Select and Fit.

## [1.0.3] - 2026-12-16

### Deutsch
- Ersten Tab in Container umbenannt, Darstellungs-Umschalter (Stacks/Netze/Images/Flach) im Graph ergänzt, nicht-blockierende Knoten-Auswahl mit Fokus-Leiste statt sofortigem Details-Sheet, echtes Filtern für Suche/Ports/Isolation sowie kreuzungsarmes DAG-/Barycenter-Layout mit rechtwinkligem Smooth-Step-Routing wie in der Web-GUI.

### English
- Renamed first tab to Container, added view mode switcher (Stacks/Networks/Images/Flat) to Graph, non-blocking node selection pill instead of immediate details sheet, true filtering for search/ports/isolation, and Web-GUI-style DAG/barycenter layout with orthogonal smooth-step routing.

## [1.0.2] - 2026-12-16

### Deutsch
- Graph-Darstellung grundlegend überarbeitet: dichteunabhängige Kartengrößen, Barycenter-Sortierung externer Ziele, glatte Bezier-Verbindungen, kollisionsfreie Label-Pills mit Ein/Aus-Toggle und automatisches Fit-to-Screen.

### English
- Overhauled Graph view: density-independent card sizing, barycenter sorting of external targets, smooth Bezier edge routing, collision-free label pills with toggle, and automatic fit-to-screen.

## [1.0.1] - 2026-12-16

### Deutsch
- Absturz beim Öffnen des Graph-Tabs behoben (`drawText`-Constraints bei großen Weltkoordinaten innerhalb von `withTransform`).

### English
- Fixed crash when opening the Graph tab (`drawText` constraints with large world coordinates inside `withTransform`).

## [1.0.0] - 2026-12-16

### Deutsch
- Erstes Release der nativen DockerNet Android-App (`de.fisch981.dockernet`) mit Jetpack Compose & Material 3 (AMOLED Dark).
- 4 Tabs: Stacks & Container (Standardansicht), Compose-Canvas-Topologie-Graph mit Pinch-to-Zoom & Touch-Mehrfachauswahl, Traffic-Feed und Einstellungen.
- Unterstützung für Live-WebSocket-Stream (`/ws/topology`), historische Verbindungen (`Nur Live` bis `24 Std`), Filter (`Alle`, `Nur aktive`, `Nur interne`, `Extern`), dynamische Port/Protokoll-Liste mit Dienstnamen, Suchfeld-Markierung, lokale TLS-Zertifikate und Offline-Mock-Modus.
- R8-Code-Optimierung und Resource-Shrinking aktiviert.

### English
- Initial release of the native DockerNet Android app (`de.fisch981.dockernet`) built with Jetpack Compose & Material 3 (AMOLED Dark).
- 4 tabs: Stacks & Containers (default view), Compose Canvas topology graph with pinch-to-zoom & touch multi-select, Traffic feed, and Settings.
- Supports live WebSocket streaming (`/ws/topology`), historical connections (`Live only` to `24h`), direction filters (`All`, `Active`, `Internal only`, `External`), dynamic port/protocol filter with service labels, search highlighting, local TLS acceptance, and offline mock mode.
- R8 code optimization and resource shrinking enabled.
