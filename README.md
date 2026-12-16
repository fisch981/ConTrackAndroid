# DockerNet (Android)

[Deutsch](#-deutsch) | [English](#-english)

![Release](https://img.shields.io/github/v/release/fisch981/DockerNet?style=flat-square&color=00F0FF)
![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-00E676?style=flat-square)
![UI](https://img.shields.io/badge/Jetpack%20Compose-Material%203-818CF8?style=flat-square)

---

## 🇩🇪 Deutsch

**DockerNet** für Android ist ein nativer Jetpack-Compose-Client für den DockerNet-Topologie-Server (`https://dockernet.server1.lokal`). Die App visualisiert laufende Docker-Container, Compose-Stacks, Netzwerke sowie aktive und historische TCP/UDP-Verbindungen in Echtzeit.

### ⚡ Funktionen
- **Stacks & Container (Standardansicht):** Aufklappbare Compose-Stacks, Netze, Images oder flache Liste mit Live-CPU/RAM-Balken und Status-Badges.
- **Hardware-beschleunigter Topologie-Graph (Compose Canvas):** Flüssiges Pinch-to-Zoom & Panning mit Links-nach-Rechts-Korridor-Layout, Touch-Mehrfachauswahl zur Verbindungsisolation und farblicher Trennung zwischen aktiven (Cyan/Pink) und historischen (Indigo/Amber) Verbindungen.
- **Live- & Historien-Traffic-Feed:** Einstellbarer Zeitraum (`Nur Live` bis `24 Std`), Richtungsfilter (`Alle`, `Nur aktive`, `Nur interne`, `Extern`) und dynamischer Port/Protokoll-Filter inkl. Dienstnamen (`HTTPS`, `QUIC`, `DNS`, `PostgreSQL`, `Redis`, ...).
- **Inspector-Details:** Tippen auf Container, Verbindungen oder externe Ziele öffnet ein Bottom-Sheet mit offenen Ports, Reverse-DNS-Domains, Mounts (`RO`/`RW`) und Zeitstempeln.
- **Heimnetz- & Mock-Modus:** Konfigurierbare Server-URL, optionale Akzeptanz lokaler Self-Signed-TLS-Zertifikate (`*.server1.lokal`), `/api/health`-Verbindungstest sowie eingebauter Offline-Mock-Modus.

### 📥 Download & Installation
Die aktuellste signierte Release-APK (`DockerNet-release.apk`) steht unter den GitHub Releases bereit:
- **[Neueste Version herunterladen](https://github.com/fisch981/DockerNet/releases/latest)**

### 🛠️ Entwicklung & Build
```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleRelease
```

---

## 🇬🇧 English

**DockerNet** for Android is a native Jetpack Compose client for the DockerNet topology server (`https://dockernet.server1.lokal`). It visualizes running Docker containers, Compose stacks, networks, and active/historical TCP/UDP connections in real time.

### ⚡ Features
- **Stacks & Containers (Default View):** Collapsible Compose stacks, networks, images, or flat list with live CPU/RAM gauges and status badges.
- **Hardware-Accelerated Topology Graph (Compose Canvas):** Smooth pinch-to-zoom & pan with left-to-right corridor routing, touch multi-selection to isolate edges, and color coding for active (Cyan/Pink) vs. historical (Indigo/Amber) links.
- **Live & Historical Traffic Feed:** Configurable history window (`Live only` up to `24h`), direction filters (`All`, `Active`, `Internal only`, `External`), and dynamic port/protocol filter with well-known service names (`HTTPS`, `QUIC`, `DNS`, `PostgreSQL`, `Redis`, ...).
- **Detail Inspector:** Tap any container, connection, or external target to inspect open ports, reverse-DNS domains, mounts (`RO`/`RW`), and timestamps.
- **Homelab TLS & Mock Mode:** Configurable server URL, optional trust for local self-signed TLS certificates (`*.server1.lokal`), `/api/health` check, and built-in offline mock mode.

### 📥 Download & Installation
The latest signed release APK (`DockerNet-release.apk`) is available on GitHub Releases:
- **[Download Latest Release](https://github.com/fisch981/DockerNet/releases/latest)**

### 🛠️ Development & Build
```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleRelease
```

---

## 📄 Lizenz / License
Privates Projekt / Private Project – © fisch981
