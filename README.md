<div align="center">

<img src="assets/quickproxy-banner.jpg" alt="QuickProxy Banner" width="100%" />

# QuickProxy for Android

**Paste your HTTP/HTTPS or SOCKS5 proxy and route all phone traffic in one tap.**

**100% Free • Open Source • No Ads • No Subscriptions • No Telemetry**

[![Latest Release](https://img.shields.io/github/v/release/proxy-most/QuickProxy?style=for-the-badge&color=38BDF8)](https://github.com/proxy-most/QuickProxy/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/proxy-most/QuickProxy/total?style=for-the-badge&color=22C55E)](https://github.com/proxy-most/QuickProxy/releases)
[![Android 7.0+](https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/proxy-most/QuickProxy/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue?style=for-the-badge)](LICENSE)

<h3><a href="https://github.com/proxy-most/QuickProxy/releases/latest">Download Latest APK (Android 7.0+)</a></h3>

</div>

---

## Why QuickProxy? / Зачем нужен QuickProxy?

Most proxy apps on Google Play charge \$10–\$15/month or inject ads just to connect to **your own** proxy server, while open-source power-user tools are cluttered with dozens of settings.

**QuickProxy** does one job cleanly: **copy your proxy → paste → connect.**

Большинство приложений в Play Маркете просят подписку или показывают рекламу только за то, чтобы подключиться к **вашему же** прокси. **QuickProxy** — полностью бесплатный, лёгкий клиент с открытым исходным кодом: **вставил прокси → нажал «Подключить» → работает.**

---

## Features / Возможности

- **Smart Universal Parser** — paste almost any proxy string format from any provider:
  - `user:pass@1.2.3.4:8080`
  - `1.2.3.4:8080:user:pass`
  - `1.2.3.4:1080`
  - `socks5://user:pass@1.2.3.4:1080`
  - `http://user:pass@1.2.3.4:8080`
- **Built-in Proxy Tester & Auto-Detect** — verifies HTTP `CONNECT` & SOCKS5 handshakes, checks credentials, measures ping (ms), and automatically switches to the working protocol.
- **System-Wide VPN Tunnel (No Root)** — uses Android `VpnService` + native Rust [`tun2proxy`](https://github.com/tun2proxy/tun2proxy) core with IPv4 + IPv6 capture and virtual DNS (`8.8.8.8`).
- **Lightweight & Battery-Friendly** — near-zero idle CPU, ~15–30 MB RAM, no encryption overhead.
- **Recent Proxies History** & quick **Disconnect** button right in the Android notification shade.

---

## Installation / Установка

1. Download **`QuickProxy-v1.0.3-release.apk`** from the **[Releases](https://github.com/proxy-most/QuickProxy/releases/latest)** page.
2. Open the APK on your Android phone (Android 7.0+) and tap **Install**.
3. Paste your proxy → tap **Проверить** (Test) → tap **Подключить** (Connect).

---

## Build From Source / Сборка из исходников

### Option 1: GitHub Actions
Fork this repo and run the **Build QuickProxy APK** workflow in the **Actions** tab.

### Option 2: Locally (Android Studio / Gradle)
```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\fetch-tun2proxy.ps1
```
Then open the project in Android Studio (JDK 17, Android SDK 35, NDK 27, CMake 3.22.1) and run **Build → Build APK(s)**.

---

## Privacy / Приватность

QuickProxy collects **zero** user data, contains **no** ads, analytics, or third-party trackers, and only connects to the proxy server you explicitly enter.

## License

MIT License — see [LICENSE](LICENSE).
