# Security

## Reporting a vulnerability
Please **don't open a public issue** for security problems. Use GitHub's private
[security advisory](../../security/advisories/new) form instead. You'll get a reply within a few days.

## How Wallet protects your data
| Area | What we do |
|---|---|
| Storage | All finance data and notes live in the app's private storage on your phone. No account, no server, no analytics, no ads. |
| App lock | Optional biometric / screen-lock gate; `FLAG_SECURE` hides the app from screenshots and the recent-apps preview while it's on. |
| AI keys | Your own key, typed in the app, encrypted with AES-256-GCM using a non-exportable **Android Keystore** key. Never bundled in the APK, never in the repo, never logged, excluded from Android backups. |
| Network | Used **only** for an opt-in cloud AI and the opt-in offline-model download. HTTPS only, no cleartext, system CAs only (`network_security_config.xml`). Cloud AI: no redirects, capped response size. |
| Offline AI model | Opt-in download of Gemma 3 1B. URL, size and **SHA-256 are pinned** in `gradle.properties` (public values) and compiled into the app. Redirects are followed manually and must stay on HTTPS; the download is written to a `.part` file, size-capped, resumable, and only renamed into place after the SHA-256 matches (otherwise deleted). "Import model file…" goes through the same hash check. Stored in app-private `files/models/`, never backed up. The model file is never committed to the repo. |
| What the AI sees | Aggregates computed on the device (totals, balances, budgets, category/account names). Never transaction notes, never Notes. Replies are validated on-device; numbers that don't match your data are rejected. |
| Prompt injection | Input guard, topic gate, data-is-not-instructions system prompt, output guard (no links/markdown, refusal sentinel, rule-leak check). |
| Backups / CSV | Treated as untrusted input: strict schema, enum whitelist, size limits, referential integrity, CSV formula-injection protection. |
| Release signing | Upload keystore and passwords exist only on the maintainer's machine and as encrypted GitHub Actions secrets. `.gitignore` blocks `*.jks`, `*.keystore`, `keystore.properties`, `.env`, etc. CI runs **gitleaks** on every push. |

## For maintainers: secrets checklist
- Never commit `keystore.properties`, `*.jks`, API keys or `.env` files (`git status` before every commit).
- Keep a backup of the upload keystore + passwords in a password manager. With Play App Signing, a lost upload key can be reset; a leaked one must be reset.
- If a key ever leaks: revoke it at the provider immediately, rotate the GitHub secret, and purge it from history.
