# Security Policy

## Supported versions

Only the latest release receives security fixes.

## Reporting a vulnerability

Please do not open a public issue for a security problem. Use GitHub's private reporting instead: open the **Security** tab of this repository and choose **Report a vulnerability**.

Include what you found, the steps to reproduce it, and the Android version and device you tested on. You can expect an acknowledgement within a few days.

## Scope notes

- The app has no server component. Everything is stored in the app's private storage.
- API keys for the optional cloud AI are entered by the user, encrypted with an Android Keystore key, excluded from backups and never logged. The app does not ship with any key.
- Network access is HTTPS only. It is used for the optional cloud AI and for downloading the optional offline model.
- The offline model's URL, size and SHA-256 are fixed in `gradle.properties`. A downloaded or imported file is only used if its hash matches.
- Backup and CSV files are treated as untrusted input and validated before anything is imported.
- Release signing keys (`*.jks`, `*.keystore`, `keystore.properties`) are never committed. If you find one in this repository's history, please report it.
