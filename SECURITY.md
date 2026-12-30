# Security Policy

## Supported Versions

| Version | Supported          |
| ------- | ------------------ |
| 1.0.x   | :white_check_mark: |

## Reporting a Vulnerability

If you discover a security vulnerability in Authnix, **please do not open a public GitHub issue**.

Instead, please report it responsibly by contacting the maintainers via a private security advisory on GitHub (**Security** tab -> **Report a vulnerability**). Include:

1. A clear description of the vulnerability and its potential impact.
2. Steps to reproduce (using dummy/test keys only).
3. Android version, device model, and Authnix version.

We aim to acknowledge reports within 72 hours and provide a remediation timeline once verified.

## Threat Model & Cryptographic Choices

Authnix is designed as an **offline-first** authenticator protecting TOTP/HOTP shared secrets at rest on an Android device.

### Cryptographic Primitives

- **TOTP**: RFC 6238 (`HMAC-SHA1`, `HMAC-SHA256`, `HMAC-SHA512`), 6/7/8 digits, configurable period (default 30s).
- **HOTP**: RFC 4226 (`HMAC-SHA1`, `HMAC-SHA256`, `HMAC-SHA512`), counter-based.
- **Base32**: RFC 4648 codec with whitespace/case tolerance.
- **Local Vault Encryption**: `AndroidKeyStore`-backed `AES/GCM/NoPadding` (256-bit key, random 12-byte IV per write, 128-bit authentication tag) with atomic temporary-file write + rename.
- **Encrypted Backup/Restore**: `PBKDF2WithHmacSHA256` (210,000 iterations, random 16-byte salt) deriving a 256-bit AES key used with `AES/GCM/NoPadding` (random 12-byte IV, 128-bit tag).
- **Custom PIN Lock**: `PBKDF2WithHmacSHA256` (120,000 iterations, random 16-byte salt) verified via constant-time comparison (`MessageDigest.isEqual`). Plaintext PINs are never persisted.

### Platform Hardening

- **Screen Protection**: Optional `FLAG_SECURE` across all vault screens (enabled by default), and forced unconditionally on single-account QR export.
- **Clipboard Hygiene**: Copied codes set `ClipDescription.EXTRA_IS_SENSITIVE` on Android 13+ (API 33+) and schedule automatic clearing.
- **App Backup Disabled**: `android:allowBackup="false"` prevents unencrypted or unintended OS cloud backups of internal storage.
- **Auto-Lock**: Tracks application foreground/background transitions via `ProcessLifecycleOwner` and locks after the configured timeout.
- **Zero Trackers / No Background Networking**: No analytics, crash reporting, ads, or silent network connections.

### Out of Scope

- Fully compromised devices with root/bootloader unlock or malicious accessibility services while the vault is actively unlocked.
- Physical coercion or shoulder-surfing when auto-hide is disabled.
