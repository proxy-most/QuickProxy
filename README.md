# QuickProxy for Android

**100% Free • Open Source • No Ads • No Subscriptions**

Paste your **HTTP / HTTPS** or **SOCKS5** proxy and route all Android device traffic through it in one tap — powered by Android `VpnService` and the Rust [`tun2proxy`](https://github.com/tun2proxy/tun2proxy) engine.

---

## Features / Возможности

- **One-Tap Paste & Auto-Parse** — understands almost any proxy format:
  - `user:pass@1.2.3.4:8080`
  - `1.2.3.4:8080:user:pass`
  - `1.2.3.4:1080`
  - `socks5://user:pass@1.2.3.4:1080`
  - `http://user:pass@1.2.3.4:8080`
- **Built-in Proxy Tester & Auto-Detect** — tests HTTP `CONNECT` and SOCKS5 handshakes with latency (ms) and automatically detects the working protocol.
- **System-Wide VPN Tunnel (No Root)** — routes IPv4 + captures IPv6 + virtual DNS (`8.8.8.8`) through `tun2proxy`.
- **Lightweight & Battery-Friendly** — native Rust core, zero ads, zero telemetry, zero background bloat.
- **Recent Proxies History** & quick **Disconnect** button in the notification shade.

---

## Download / Скачать APK

Go to the **[Releases](../../releases)** page and download the latest `QuickProxy-v*.apk`.

1. Download the `.apk` on your Android phone (Android 7.0+).
2. Tap to install (allow installation from unknown sources if prompted).
3. Paste your proxy -> tap **Проверить** (Test) -> tap **Подключить** (Connect).

---

## Build From Source / Сборка из исходников

### Option 1: GitHub Actions (Automatic)
Push to `main` (or create a `v*` tag) — `.github/workflows/build-apk.yml` automatically downloads `libtun2proxy.so`, runs unit tests, builds the APK, and attaches it as an artifact (and to the GitHub Release for tags).

### Option 2: Locally (Android Studio / Gradle)
1. Download prebuilt `libtun2proxy.so` for Android ABIs:
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\scripts\fetch-tun2proxy.ps1
   ```
2. Open the project in Android Studio (JDK 17, Android SDK 35, NDK 27, CMake 3.22.1) and run **Build -> Build APK(s)** or `gradle assembleDebug`.

---

## Privacy / Приватность

QuickProxy collects **zero** user data, contains **no** analytics or ad SDKs, and only connects to the proxy server you explicitly enter.

## License

MIT License — see [LICENSE](LICENSE).
