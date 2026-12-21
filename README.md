# ConTrack (Android)

[Deutsch](#-deutsch) | [English](#-english) | [Screenshots](#-screenshots)

![Release](https://img.shields.io/github/v/release/fisch981/ConTrackAndroid?style=flat-square&color=00F0FF)
![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-00E676?style=flat-square)
![UI](https://img.shields.io/badge/Jetpack%20Compose-Material%203-818CF8?style=flat-square)

---

## 🇩🇪 Deutsch

**ConTrack** für Android ist ein nativer Jetpack-Compose-Client für den [ConTrack](https://github.com/fisch981/ConTrack)-Topologie-Server. Die App visualisiert laufende Docker-Container, Compose-Stacks, Netzwerke sowie aktive und historische TCP/UDP-Verbindungen in Echtzeit.

📖 **[Ausführliche Anleitung (Deutsch)](docs/GUIDE_DE.md)**

### ⚡ Funktionen
- **Container (Standardansicht):** Aufklappbare Compose-Stacks, Netze, Images oder flache Liste mit Live-CPU/RAM-Balken, Status-Badges und direkter Suchfilterung.
- **Hardware-beschleunigter Topologie-Graph (Compose Canvas):** Direkter Darstellungs-Umschalter (`Stacks`, `Netze`, `Images`, `Flach`), kreuzungsarmes DAG-/Barycenter-Layout wie in der Web-GUI, rechtwinkliges Smooth-Step-Routing mit gepackten Korridor-Bahnen, nicht-blockierende Knoten-Auswahl (Fokus-Leiste mit *Details*-Button), Touch-Mehrfachauswahl sowie kollisionsfreie Label-Pills.
- **Live- & Historien-Traffic-Feed:** Einstellbarer Zeitraum (`Nur Live` bis `7 Tage`), Richtungsfilter (`Alle`, `Nur aktive`, `Nur interne`, `Extern`) und dynamischer Port/Protokoll-Filter, die jeweils echte Teilmengen filtern (inkl. Dienstnamen wie `HTTPS`, `QUIC`, `DNS`, `PostgreSQL`, `Redis`).
- **Netzwerk- & Isolations-Audit (Mobil-optimiert):** Eigener Audit-Tab mit horizontaler KPI-Filterleiste (`Netze`, `Isolierbar`, `Internal`, `Paare`, `Blockiert`), aufklappbaren Isolations-Karten, netzwerkübergreifenden Bridge-Paaren, Erkennung blockierter Routen/Verbindungsversuche (`OutNoRoutes`, `AttemptFails`, `SYN_SENT`) sowie direktem *Im Graph*-Sprung.
- **Inspector-Details:** Tippen auf Container, Verbindungen oder externe Ziele öffnet ein Bottom-Sheet mit offenen Ports, Reverse-DNS-Domains, Mounts (`RO`/`RW`) und Zeitstempeln.
- **Heimnetz- & Mock-Modus:** Konfigurierbare Server-URL, optionale Akzeptanz lokaler Self-Signed-TLS-Zertifikate, `/api/health`-Verbindungstest sowie eingebauter Offline-Mock-Modus.

### 📥 Download & Installation
> [!IMPORTANT]
> **Voraussetzung:** Diese App ist ein reiner Client und benötigt einen laufenden **[ConTrack-Server](https://github.com/fisch981/ConTrack)** (Docker). Ohne eigenen Server kannst du die App im eingebauten **Offline-Mock-Modus** testen.

Die aktuellste signierte Release-APK (`ConTrack-release.apk`) steht unter den GitHub Releases bereit:
- **[Neueste Version herunterladen](https://github.com/fisch981/ConTrackAndroid/releases/latest)**
- **Automatische Updates über [Obtainium](https://github.com/ImranR98/Obtainium):** `https://github.com/fisch981/ConTrackAndroid` als App-Quelle hinzufügen.

### 🛠️ Entwicklung & Build
```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleRelease
```

---

## 🇬🇧 English

**ConTrack** for Android is a native Jetpack Compose client for the [ConTrack](https://github.com/fisch981/ConTrack) topology server. It visualizes running Docker containers, Compose stacks, networks, and active/historical TCP/UDP connections in real time.

📖 **[Detailed User Guide (English)](docs/GUIDE_EN.md)**

### ⚡ Features
- **Container (Default View):** Collapsible Compose stacks, networks, images, or flat list with live CPU/RAM gauges, status badges, and live search filtering.
- **Hardware-Accelerated Topology Graph (Compose Canvas):** Inline view mode switcher (`Stacks`, `Netze`, `Images`, `Flach`), Web-GUI-style DAG/barycenter layout to minimize crossings, orthogonal smooth-step routing with interval-packed corridor tracks, non-blocking node focus pill with a *Details* button, touch multi-select, and collision-free label pills.
- **Live & Historical Traffic Feed:** Configurable history window (`Live only` up to `7d`), direction filters (`All`, `Active`, `Internal only`, `External`), and dynamic port/protocol filtering that truly filters matching nodes and edges (with service labels such as `HTTPS`, `QUIC`, `DNS`, `PostgreSQL`, `Redis`).
- **Network & Isolation Audit (Mobile-Optimized):** Dedicated Audit tab with horizontal KPI filter strip (`Netze`, `Isolierbar`, `Internal`, `Paare`, `Blockiert`), expandable isolation cards, cross-network bridge pairs, blocked route/connection detection (`OutNoRoutes`, `AttemptFails`, `SYN_SENT`), and direct *Im Graph* jump.
- **Detail Inspector:** Tap any container, connection, or external target to inspect open ports, reverse-DNS domains, mounts (`RO`/`RW`), and timestamps.
- **Homelab TLS & Mock Mode:** Configurable server URL, optional trust for local self-signed TLS certificates, `/api/health` check, and built-in offline mock mode.

### 📥 Download & Installation
> [!IMPORTANT]
> **Prerequisite:** This app is a companion client and requires a running **[ConTrack server](https://github.com/fisch981/ConTrack)** (Docker). Without a server, you can try the app using the built-in **offline mock mode**.

The latest signed release APK (`ConTrack-release.apk`) is available on GitHub Releases:
- **[Download Latest Release](https://github.com/fisch981/ConTrackAndroid/releases/latest)**
- **Automatic updates via [Obtainium](https://github.com/ImranR98/Obtainium):** Add `https://github.com/fisch981/ConTrackAndroid` as an app source.

### 🛠️ Development & Build
```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleRelease
```

---

## 📸 Screenshots

| Container / *Containers* | Topologie-Graph / *Topology Graph* | Traffic-Feed / *Traffic Feed* | Netzwerk-Audit / *Network Audit* |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/01-containers.png" width="210" alt="Containers" /> | <img src="screenshots/02-graph.png" width="210" alt="Topology Graph" /> | <img src="screenshots/03-traffic.png" width="210" alt="Traffic Feed" /> | <img src="screenshots/04-audit.png" width="210" alt="Network Audit" /> |
| Gruppierte Container mit Live-Metriken<br>*Grouped containers with live metrics* | Hardware-beschleunigter DAG-Graph<br>*Hardware-accelerated DAG graph* | Live- & Historien-Verbindungen<br>*Live & historical connections* | Isolations-Analyse & blockierte Routen<br>*Isolation analysis & blocked routes* |

---

## 📄 Lizenz / License

MIT License — see [LICENSE](LICENSE).
