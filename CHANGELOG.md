# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] - 2026

### Added
- Pure Java (Java 17) Android 2FA authenticator using Android Views, XML layouts, and Material Components.
- **OTP Engine**: RFC 4648 Base32 codec, RFC 6238 TOTP generator, and RFC 4226 HOTP generator supporting SHA1, SHA256, SHA512, custom digits, and period/counter settings.
- **Encrypted Storage**: `AndroidKeyStore` AES-256-GCM vault encryption with atomic write/rename persistence.
- **App Security**: BiometricPrompt authentication, custom 4/6-digit PBKDF2WithHmacSHA256 PIN lock, configurable auto-lock timeout, `FLAG_SECURE` screen protection, auto-hide reveal toggle, and sensitive clipboard copy with auto-clear.
- **QR & Migrations**: CameraX + ML Kit barcode scanner, gallery QR picker, `otpauth://` URI parser, Google Authenticator `otpauth-migration://` protobuf decoder, selective import preview with duplicate handling, password-encrypted JSON backup/restore, Aegis JSON importer, and biometric/PIN-gated local ZXing QR export.
- **Organization & Tools**: Search, group filter chips, pinned accounts, drag-and-drop reordering, Group Manager, 30-day Recycle Bin, Security Checkup, manual SNTP clock drift checker, and backup reminder banner.
- **Brand & UX**: Custom geometric SVG logo, Android adaptive & themed monochrome launcher icons, SplashScreen API support, and Light/Dark/System themes.
- **Repository Hygiene**: Apache 2.0 license, security & privacy policies, contribution guide, issue/PR templates, and GitHub Actions CI workflow.

### Excluded from 1.0.0
- Multi-language / Bangla localization (English UI only).
- Cloud sync backends (Google Drive, etc.).
- Ads, analytics SDKs, crash trackers, and billing libraries.
