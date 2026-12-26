# ConTrack (Android) – Ausführliche Anleitung (Deutsch)

> [English Guide](GUIDE_EN.md) | [Zurück zur README](../README.md)

Diese Anleitung beschreibt Installation, Ersteinrichtung, alle 4 Haupt-Tabs, den Detail-Inspector, automatische Updates sowie Troubleshooting für die **ConTrack Android-App**.

---

## 1. Installation & Ersteinrichtung

1. Lade die aktuellste signierte `ConTrack-release.apk` von den [GitHub Releases](https://github.com/fisch981/ConTrackAndroid/releases/latest) herunter und installiere sie auf deinem Android-Gerät (Android 8.0+).
2. Öffne die App und wechsle in die **Einstellungen** (Zahnrad-Symbol).
3. Trage deine **ConTrack Server-URL** ein (z. B. `https://contrack.example.local` oder `http://192.168.1.10:8000`) und tippe auf **Speichern**.
4. **Lokale TLS-Zertifikate:** Wenn dein Server im Heimnetz ein selbstsigniertes Zertifikat nutzt, aktiviere **Lokale TLS-Zertifikate akzeptieren**.
5. Tippe auf **Verbindung testen (`/api/health`)**, um die Erreichbarkeit und Server-Version zu prüfen.
6. **Offline-Mock-Modus:** Zum Ausprobieren ohne laufenden Server kannst du den **Mock-Modus** aktivieren.

<img src="../screenshots/05-settings.png" width="260" alt="Einstellungen" />

---

## 2. Automatische Updates (ab v1.4.0)

Ab Version `1.4.0` prüft die App automatisch beim Start (sowie manuell über die Einstellungen) auf neue GitHub Releases von `fisch981/ConTrackAndroid`. Liegt eine neuere Version vor, kann die signierte APK direkt in der App heruntergeladen und installiert werden.

---

## 3. Die 4 Haupt-Tabs

Die untere Navigationsleiste nutzt eine **gleitende Pill-Animation** mit dezenter Haptik; die Seiten lassen sich zusätzlich per Wischgeste wechseln (im Graph-Tab deaktiviert, damit Pan/Zoom nicht kollidiert).

### 3.1 Container-Tab (Standardansicht)

<img src="../screenshots/01-containers.png" width="260" alt="Container-Tab" />

- **Gruppierung:** Wechsle oben per gleitendem Segmented-Umschalter (mit dezenter Haptik) zwischen `Stacks`, `Netze`, `Images` und `Flach`.
- **Live-Metriken:** Zeigt Status (`RUNNING`, `HEALTHY`, `EXITED`), Image, IP-Adresse sowie Live-CPU- und RAM-Auslastung. Beim initialen Verbindungsaufbau erscheinen ruhige Skeleton-Platzhalterkarten.
- **Suche:** Filtert direkt nach Container-Name, Stack, IP oder Image.
- Tippe auf einen Container, um den **Detail-Inspector** zu öffnen.

### 3.2 Graph-Tab (Topologie-Canvas)

<img src="../screenshots/02-graph.png" width="260" alt="Graph-Tab" />

- **Zoom & Pan:** Frei zoomen und verschieben mit Touch-Gesten.
- **Automatisches Korridor-Routing:** Verbindungen werden kreuzungsarm und mit kollisionsfreien Port-Labels (`TCP :443`, `TCP :6379 ×18`) geroutet.
- **Fokus & Mehrfachauswahl:**
  - Ein Tipp auf einen Knoten hebt ihn und seine direkten Nachbarn hervor und zeigt unten eine Fokus-Leiste mit **Details**.
  - Über den **Mehrfachauswahl**-Toggle lassen sich mehrere Knoten gleichzeitig auswählen und isolieren.

### 3.3 Traffic-Tab (Live- & Historien-Feed)

<img src="../screenshots/03-traffic.png" width="260" alt="Traffic-Tab" />

- **Zeitraum:** Wähle zwischen `Nur Live` und historischen Fenstern bis `7 Tage` (`HIST`).
- **Filter:** Kombiniere Richtungsfilter (`Alle`, `Nur aktive`, `Nur interne`, `Extern`) über den gleitenden Segmented-Umschalter (mit Haptik) mit dynamischen Port/Protokoll-Filtern (inkl. Dienstnamen wie `HTTPS`, `PostgreSQL`, `Redis`). Beim ersten Laden erscheinen dezente Skeleton-Platzhalter.
- **Gateway- & IP-Namen:** Vom Server automatisch erkannte `Docker-Gateway (<Netz>)`-Namen sowie eigene IP-Aliase (z. B. Tailscale-Geräte) werden direkt angezeigt.
- **Tailscale-Ziele (`TAILSCALE`):** Adressen in `100.64.0.0/10` und `fd7a:115c:a1e0::/48` werden separat violett mit dem Badge **`TAILSCALE`** dargestellt und bei aktivierter Option **„Internet bündeln“** bewusst nicht in den `Internet`-Block zusammengefasst.

### 3.4 Audit-Tab (Netzwerk- & Isolations-Audit)

<img src="../screenshots/04-audit.png" width="260" alt="Audit-Tab" />

- **KPI-Filterleiste:** Schneller Überblick über `Netze`, `Isolierbar`, `Internal`, `Paare` (netzwerkübergreifende Bridge-Container) und `Blockiert`. Das Zeitraum-Menü oben rechts öffnet sich kontextnah aus dem Auslöser.
- **Im Graph:** Über den Button **Im Graph** springst du direkt zur betroffenen Netzwerkgruppe im Topologie-Graphen.

---

## 4. Troubleshooting

- **Verbindung schlägt fehl:** Prüfe die Server-URL in den Einstellungen mit **Verbindung testen (`/api/health`)**. Bei selbstsignierten Zertifikaten im LAN muss **Lokale TLS-Zertifikate akzeptieren** aktiviert sein.
- **App pausiert im Hintergrund:** Um Akku und Datenvolumen zu sparen, trennt die App den WebSocket automatisch, sobald sie in den Hintergrund wechselt, und verbindet sich beim Öffnen sofort neu.
