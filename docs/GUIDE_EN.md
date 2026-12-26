# ConTrack (Android) – Detailed User Guide (English)

> [Deutsche Anleitung](GUIDE_DE.md) | [Back to README](../README.md)

This guide covers installation, first-time setup, all 4 main tabs, the detail inspector, automatic updates, and troubleshooting for the **ConTrack Android app**.

---

## 1. Installation & First-Time Setup

1. Download the latest signed `ConTrack-release.apk` from [GitHub Releases](https://github.com/fisch981/ConTrackAndroid/releases/latest) and install it on your Android device (Android 8.0+).
2. Open the app and navigate to **Settings** (gear icon).
3. Enter your **ConTrack Server URL** (e.g. `https://contrack.example.local` or `http://192.168.1.10:8000`) and tap **Save**.
4. **Local TLS Certificates:** If your homelab server uses a self-signed certificate, enable **Trust local TLS certificates**.
5. Tap **Test Connection (`/api/health`)** to verify reachability and server version.
6. **Offline Mock Mode:** Enable **Mock Mode** if you want to explore the app without a running ConTrack server.

<img src="../screenshots/05-settings.png" width="260" alt="Settings" />

---

## 2. Automatic Updates (v1.4.0+)

Starting with `v1.4.0`, the app automatically checks GitHub Releases (`fisch981/ConTrackAndroid`) on startup (and manually from Settings). When a newer release is available, you can download and install the signed APK directly from within the app.

---

## 3. The 4 Main Tabs

The bottom navigation bar uses a **gliding pill indicator** with subtle haptic feedback, and pages can also be switched with swipe gestures (disabled inside the Graph tab so pan/zoom gestures never conflict).

### 3.1 Container Tab (Default View)

<img src="../screenshots/01-containers.png" width="260" alt="Container Tab" />

- **Grouping:** Switch between `Stacks`, `Netze`, `Images`, and `Flach` using the sliding segmented control (with subtle haptic feedback).
- **Live Metrics:** Displays status (`RUNNING`, `HEALTHY`, `EXITED`), image, IP address, and live CPU/RAM gauges. Subtle skeleton placeholder cards appear during initial connection setup.
- **Search:** Filter live by container name, stack, IP, or image.
- Tap any container to open the **Detail Inspector**.

### 3.2 Graph Tab (Topology Canvas)

<img src="../screenshots/02-graph.png" width="260" alt="Graph Tab" />

- **Zoom & Pan:** Smooth touch pan and pinch-to-zoom.
- **Automatic Corridor Routing:** Orthogonal smooth-step routing with collision-free port pills (`TCP :443`, `TCP :6379 ×18`).
- **Focus & Multi-Select:**
  - Tapping a node highlights it and its direct neighbors and shows a focus bar with a **Details** button.
  - Enable the **Multi-select** toggle to isolate multiple nodes together.

### 3.3 Traffic Tab (Live & Historical Feed)

<img src="../screenshots/03-traffic.png" width="260" alt="Traffic Tab" />

- **History Window:** Choose between `Live only` and historical windows up to `7d` (`HIST`).
- **Filters:** Combine direction filters (`All`, `Active`, `Internal only`, `External`) via the sliding segmented control (with haptics) with dynamic port/protocol filters (including service names like `HTTPS`, `PostgreSQL`, `Redis`). Subtle skeleton placeholders appear during initial loading.
- **Gateway & Custom IP Names:** Automatic `Docker-Gateway (<network>)` labels and custom IP aliases (e.g. Tailscale devices) configured on the server are displayed automatically.
- **Tailscale Targets (`TAILSCALE`):** Addresses in `100.64.0.0/10` and `fd7a:115c:a1e0::/48` are displayed separately in violet with a **`TAILSCALE`** badge and stay ungrouped when **“Internet bündeln”** is enabled.

### 3.4 Audit Tab (Network & Isolation Audit)

<img src="../screenshots/04-audit.png" width="260" alt="Audit Tab" />

- **KPI Filter Strip:** Quick overview of `Netze`, `Isolierbar`, `Internal`, `Paare` (cross-network bridge containers), and `Blockiert`. The timeframe dropdown in the top right opens directly from its trigger.
- **Jump to Graph:** Tap **Im Graph** to jump straight to the affected network group in the Topology Graph.

---

## 4. Troubleshooting

- **Connection fails:** Use **Test Connection (`/api/health`)** in Settings. For self-signed LAN certificates, make sure **Trust local TLS certificates** is enabled.
- **Background behavior:** To save battery and bandwidth, the app automatically pauses the WebSocket when moved to the background and reconnects immediately when reopened.
