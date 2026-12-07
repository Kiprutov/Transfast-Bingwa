# Security & Secret Management Policy

## Zero-Secrets Repository Policy

This repository is strictly public and open source. **No secrets, signing keys, or user PII may ever be committed to Git history.**

The following files are blocked via `.gitignore`:
- `.env` and `.env.*` (only `.env.example` with commented placeholders is tracked)
- Release signing keystores (`*.jks`, `*.keystore`, `*.p12`, `*.pem`, `keystore.properties`)
- `local.properties`
- `google-services.json`
- Build artifacts (`*.apk`, `*.aab`, `.build-outputs/`)

> **Note on `debug.keystore.base64`:** If you fork this repo for local development or Play release, generate your own upload keystore locally and pass `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` via environment variables or GitHub Actions Encrypted Secrets—never commit production keys.

## Data & Permission Transparency

Bingwa Sokoni requests sensitive Android permissions (`RECEIVE_SMS`, `READ_SMS`, `CALL_PHONE`, `READ_PHONE_STATE`, Accessibility Service, Notification Listener) **solely** to automate M-Pesa confirmation parsing and `*180*5#` bundle dialing locally on the user's device.

- All parsed orders and logs are stored locally in the app's private sandbox (`bingwa_auto_db`).
- No SMS messages, phone numbers, or balances are transmitted off-device.

## Reporting a Vulnerability

If you discover a security or privacy vulnerability (for example, an SMS spoofing bypass, duplicate-fulfillment race condition, or unintended data exposure), please **do not** disclose it in a public issue before a fix is ready. Instead, contact the repository maintainer privately via GitHub Security Advisories (**Security → Advisories → Report a vulnerability**).
