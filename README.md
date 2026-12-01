<p align="center">
  <img src="docs/assets/logo.svg" width="96" alt="Wallet logo">
</p>

<h1 align="center">Wallet</h1>

<p align="center">
  A private, offline-first personal finance app for Android, with an AI assistant, rich stats and built-in to-do notes.
</p>

<p align="center">
  <a href="../../releases/latest/download/Wallet.apk"><b>⬇ Download the latest APK</b></a>
  &nbsp;·&nbsp; <a href="../../releases">All releases</a>
  &nbsp;·&nbsp; <a href="PRIVACY.md">Privacy</a>
</p>

<p align="center">
  <img src="docs/screenshots/home.png" width="200" alt="Home">
  <img src="docs/screenshots/stats.png" width="200" alt="Stats">
  <img src="docs/screenshots/ai.png" width="200" alt="Ask AI">
  <img src="docs/screenshots/notes.png" width="200" alt="Notes">
</p>

## Features
- **Accounts**: cash, cards, bank, transit passes and savings, with an *include in total* switch and transfers between accounts.
- **Fast entry**: keypad, category suggestions learned on your device, notes, dates, swipe to delete with undo.
- **Stats**: week / month / year, cash-flow bars, category donut, savings rate, no-spend days, projected spending, spending pace vs last period, biggest category changes, spending by weekday, top expenses and a 12-month balance trend.
- **Budgets & recurring**: monthly limits overall and per category; rent, salary and subscriptions added automatically with reminders.
- **Ask AI**: ask "How am I doing this month?" or "Where could I cut spending?". It runs on-device (Gemini Nano on supported phones, or an optional **offline AI model** you can download, rule-based otherwise) or, if you choose, on a **free** cloud model (Google Gemini or Groq) with **your own** API key.
- **Notes & to-dos**: notes and checklists with pinning, search and progress bars, right inside the app.
- **Security**: biometric app lock, screenshot blocking while locked, encrypted API keys, validated backups.
- **Your data**: JSON backup/restore and CSV import/export. No account, no ads, no analytics.

## Install
1. On your Android phone, open **[Wallet.apk](../../releases/latest/download/Wallet.apk)** (Android 8.0+).
2. Allow "Install unknown apps" for your browser when asked, then install.
3. Optional: compare the file's SHA-256 with `SHA256SUMS.txt` on the release page.

## Offline AI (optional, recommended)
The first time you open **Ask AI**, Wallet offers to enable a small AI model that runs entirely on your phone:

- **Model:** Google's [Gemma 3 1B](https://huggingface.co/litert-community/Gemma3-1B-IT) (instruction-tuned, 4-bit, `.task` format) running through MediaPipe LLM Inference. One-time download of about **550 MB**, Wi-Fi recommended.
- **Private:** once downloaded it works without internet; your questions and data never leave the phone.
- **Safe download:** the URL, size and **SHA-256 are pinned** in the build. A file that doesn't match is deleted, never loaded.
- **Requirements:** 64-bit phone with about 6 GB RAM. Answers take a few seconds. On phones with Gemini Nano built in, Wallet uses that instead with no download.
- **Delete it** at any time in **Settings → AI assistant**. Testers can also use **Import model file…** there.
- **Licence:** the model isn't part of this repository and isn't covered by its licence. It's provided under the [Gemma Terms of Use](https://ai.google.dev/gemma/terms) and is redistributed unmodified in this project's GitHub releases.

For maintainers: set `wallet.modelUrl` in `gradle.properties` to the release asset URL (HTTPS). `wallet.modelSha256` and `wallet.modelBytes` must match the file exactly.

## Setting up a free cloud AI (optional)
Wallet never ships with an API key. You use your own free key, which stays on your phone.

| Provider | Get a key | Notes |
|---|---|---|
| Google Gemini (recommended) | [aistudio.google.com/apikey](https://aistudio.google.com/apikey) → *Create API key* | Free tier, best answers |
| Groq | [console.groq.com/keys](https://console.groq.com/keys) | Free tier, very fast (Llama 3.3 70B) |

In the app: **Settings → AI assistant**, pick a provider, paste the key, then tap **Save key and test**.

What's sent: your question plus totals, balances, budgets and category/account names computed on the phone. **Never** transaction notes or your Notes. The key is encrypted with the Android Keystore, excluded from backups and never logged. See [SECURITY.md](SECURITY.md).

## Build from source
Requirements: Android Studio (latest stable), JDK 21.

```bash
git clone <this repo>
cd Wallet
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # unit tests
```

### Signed release builds (maintainers)
Secrets are **never** stored in the repository.

**Locally:** create `keystore.properties` in the project root (git-ignored):
```properties
storeFile=/absolute/path/to/upload-keystore.jks
storePassword=...
keyAlias=upload
keyPassword=...
```
then run `./gradlew assembleRelease bundleRelease`.

**On GitHub (automatic releases):** add these repository secrets (*Settings → Secrets and variables → Actions*):

| Secret | Value |
|---|---|
| `WALLET_KEYSTORE_BASE64` | `base64 -w0 upload-keystore.jks` (PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("upload-keystore.jks"))`) |
| `WALLET_KEYSTORE_PASSWORD` | keystore password |
| `WALLET_KEY_ALIAS` | key alias |
| `WALLET_KEY_PASSWORD` | key password |

Then push a tag: `git tag v1.0.0 && git push origin v1.0.0`. The *Release* workflow tests, signs and publishes `Wallet.apk` to GitHub Releases. The Play Store bundle (`Wallet.aab`) is attached to the workflow run.

## Tech
Kotlin · Jetpack Compose · Material 3 · Room · Hilt · DataStore · WorkManager · ML Kit GenAI (Gemini Nano) · MediaPipe LLM Inference (Gemma, opt-in) · custom Canvas charts (no chart library) · no networking library (plain `HttpsURLConnection`).

```
app/src/main/java/com/zxn/wallet
├── ai/          assistant engine, guards, cloud providers, insights, category suggester
├── data/        Room entities/DAOs, repositories, backup, settings, notes
├── security/    app lock, Keystore-encrypted secret store
└── ui/          Compose screens (home, activity, stats, assistant, notes, settings…)
```

## License
[MIT](LICENSE)
