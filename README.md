<p align="center">
  <img src="assets/logo/authnix-logo.svg" alt="Authnix Logo" width="120" height="120" />
</p>

<h1 align="center">Authnix</h1>

<p align="center">
  Open-source, offline-first native Android 2FA authenticator built in <strong>pure Java</strong>.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android%208.0%2B%20(API%2026)-14B8A6" alt="Platform Android 8.0+" />
  <img src="https://img.shields.io/badge/Language-Java%2017-0F172A" alt="Language Java 17" />
  <img src="https://img.shields.io/badge/License-Apache%202.0-2DD4BF" alt="License Apache 2.0" />
  <img src="https://img.shields.io/badge/Version-v1.0.0-1E293B" alt="Version v1.0.0" />
</p>

---

## Overview

**Authnix** is a privacy-first, open-source two-factor authentication (2FA) authenticator for Android written strictly in **pure Java** using Android Views, XML layouts, and Material Components (no Kotlin, no Jetpack Compose, no ads, no analytics, and no cloud sync backend).

All secrets stay strictly on your device inside an `AndroidKeyStore`-backed AES-256-GCM encrypted vault.

## Features (v1.0.0)

- **Standards-Compliant OTP Generation**: Full **TOTP (RFC 6238)** and **HOTP (RFC 4226)** support with `SHA1`, `SHA256`, and `SHA512`, configurable digits (`6` / `7` / `8`), custom period (TOTP), and counter increment (HOTP).
- **Encrypted Local Vault**: Atomic persistence encrypted with hardware-backed **AndroidKeyStore AES-256-GCM**.
- **App Lock & Privacy**:
  - Biometric unlock (`BIOMETRIC_STRONG` / `DEVICE_CREDENTIAL`)
  - Custom 4- or 6-digit PIN lock (`PBKDF2WithHmacSHA256` with random salt and constant-time comparison)
  - Configurable auto-lock timeout
  - Screenshot / screen-recording protection (`FLAG_SECURE`)
  - Auto-hide OTP codes (tap to reveal)
  - Clipboard copy with `EXTRA_IS_SENSITIVE` (Android 13+) and automatic clipboard clearing
- **QR Scanning & Import/Export**:
  - Live CameraX + ML Kit QR scanner and gallery photo picker
  - Single `otpauth://` URI parsing and generation
  - **Google Authenticator** `otpauth-migration://offline?data=...` protobuf decoder
  - Password-encrypted JSON backup/restore (`PBKDF2WithHmacSHA256` + `AES-256-GCM`)
  - **Aegis** JSON backup importer
  - Selective import preview with duplicate detection
  - Biometric/PIN-gated single-account QR export (local ZXing encoding, forced `FLAG_SECURE`)
- **Organization & Usability**:
  - Search bar, group/category filter chips, pinned accounts, and drag-and-drop reordering
  - Custom Canvas countdown ring with amber/red warning during the last 5 seconds
  - Manual add and full account editing with live OTP preview
  - 30-day **Recycle Bin** (soft-delete, restore, permanent delete, empty bin)
  - **Group Manager** (create, rename, delete categories)
  - **Security Checkup** auditing vault backup age, short/weak secrets, SHA-1 usage, lock status, `FLAG_SECURE`, and optional clock drift
  - Manual **SNTP Clock Drift Check** (no background network calls)
  - Light, Dark, and System theme support with Material 3 styling & splash screen

## Screenshots

> Screenshots will be added in a future release after device captures are prepared.
>
> - _Home Screen (Dark & Light)_
> - _QR Scanner & Migration Preview_
> - _Security Checkup & Settings_

## Architecture

```text
app/src/main/java/app/authnix/
├── AuthnixApp.java          # Theme init & ProcessLifecycleOwner auto-lock observer
├── model/                   # Pure Java models (OtpAccount, OtpType, OtpAlgorithm, AccountGroup, AppSettings)
├── security/                # Base32, TOTP, HOTP, URI parser, Google migration protobuf, Keystore, Backup, PIN, Biometric, SNTP
├── storage/                 # VaultData, atomic encrypted AccountRepository, SettingsStore
├── ui/                      # Activities, OtpAdapter, CountdownRingView, BaseSecureActivity
└── util/                    # ClipboardHelper, IconCatalog, QrCodeGenerator
```

Crypto and URI/migration parsing classes in `app.authnix.security` are pure Java and unit-tested directly on the JVM without requiring an Android emulator.

## Build & Test

Prerequisites: **JDK 17** and **Android SDK (API 35)**.

```bash
# Run JVM unit tests (RFC 4226 / RFC 6238 / Base32 / URI / Migration / Backup / PIN)
./gradlew testDebugUnitTest

# Run Android Lint checks
./gradlew lintDebug

# Build debug APK
./gradlew assembleDebug
```

## Security & Privacy

- Read [SECURITY.md](SECURITY.md) for the cryptographic specification and vulnerability disclosure process.
- Read [PRIVACY.md](PRIVACY.md) for data-handling details, including why `INTERNET` permission exists (strictly manual SNTP clock check).

## Roadmap (Excluded from v1.0.0)

The following items are intentionally excluded from `v1.0.0` to keep the initial release focused and minimal:

- Multi-language localization (e.g., Bangla and additional languages)
- Optional end-to-end encrypted cloud sync backends (e.g., Google Drive / WebDAV)
- Home-screen widgets and Wear OS companion app

## License

Licensed under the [Apache License 2.0](LICENSE). Copyright 2026 Authnix Contributors.
