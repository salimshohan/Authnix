# Privacy Policy

**Effective Date:** 2026

Authnix is built to protect your privacy by default.

## Data Storage

- **100% Local-First**: All 2FA secrets, issuer names, account labels, groups, and recycle bin items are stored strictly inside your device's private internal app storage, encrypted with `AndroidKeyStore` AES-256-GCM.
- **No Cloud Sync**: Authnix does not connect to Google Drive or any cloud backend.
- **No Accounts Required**: You do not need to sign in or provide an email address or phone number.

## Data Collection & Third-Party SDKs

- Authnix contains **zero ads**, **zero analytics SDKs**, **zero crash-reporting trackers**, and **zero billing/telemetry libraries**.
- We do not collect, transmit, sell, or share any personal information or OTP secrets.

## Permissions Used

| Permission | Purpose |
| ---------- | ------- |
| `CAMERA` | Used only while scanning a QR code in the in-app scanner. Frames are processed locally on-device by ML Kit and are never uploaded. |
| `USE_BIOMETRIC` | Used to unlock Authnix or reveal sensitive actions (like single-account QR export) via the Android BiometricPrompt API. |
| `INTERNET` | Used **strictly** when you manually tap **"Check Time Sync"** in Settings or Security Checkup to send a single SNTP UDP time query to detect local clock drift. Authnix makes **no automatic or background network requests**. |

## Backups

When you export a backup file, Authnix encrypts your vault with a password you choose using PBKDF2WithHmacSHA256 and AES-256-GCM. You control where the exported file is saved.

## Contact

For privacy questions, open an issue in the public Authnix repository.
