# Wallet

A private personal finance app for Android. Track cash, cards and savings, see where your money goes, ask questions about your spending, and keep notes and to-do lists. No account, no ads, no tracking.

Made by [Zayan Zaman](https://github.com/zayanzaman).

## Download

Get the latest signed APK from the [Releases page](https://github.com/zayanzaman/Wallet/releases), or download it directly: **[Wallet.apk](https://github.com/zayanzaman/Wallet/releases/latest/download/Wallet.apk)**. Requires Android 8.0 or newer.

Each release lists the APK's SHA-256 in `SHA256SUMS.txt` so you can check the file before installing.

## Screenshots

### Highlights

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/home.png" width="230" alt="Home"><br><sub>Home</sub></td>
    <td align="center"><img src="docs/screenshots/activity.png" width="230" alt="Activity"><br><sub>Activity</sub></td>
    <td align="center"><img src="docs/screenshots/add_transaction.png" width="230" alt="Add a transaction"><br><sub>Add a transaction</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/ask_ai.png" width="230" alt="Ask AI"><br><sub>Ask AI</sub></td>
    <td align="center"><img src="docs/screenshots/todo_list.png" width="230" alt="To-do lists"><br><sub>To-do lists</sub></td>
    <td align="center"><img src="docs/screenshots/recurring.png" width="230" alt="Recurring income and bills"><br><sub>Recurring income and bills</sub></td>
  </tr>
</table>

## Features

- **Accounts:** cash, cards, bank, savings and transit passes, with transfers between them. Accounts can be left out of the total.
- **Quick entry:** keypad, categories, dates and notes. Category suggestions learn from your own history.
- **Activity:** transactions grouped by day, with search, filters and swipe to delete.
- **Stats:** week, month or year. Cash flow, categories, savings rate, spending pace, biggest changes, top expenses and a 12-month balance trend.
- **Budgets and recurring:** monthly budgets overall and per category. Rent, salary and subscriptions are added automatically.
- **Ask AI:** ask things like "How am I doing this month?" and get answers from your own data. Amounts in answers are checked against your data.
- **Notes and to-do lists:** with pinning and search.
- **Security:** optional app lock with fingerprint, face or screen lock.
- **Your data:** JSON backup and restore, CSV import and export. Light and dark themes.

### AI options

Ask AI answers common questions without any model. For open questions, pick one in **Settings → AI assistant**:

| Option | Where it runs | What you need |
|---|---|---|
| Gemini Nano | On the phone | A phone with Gemini Nano (recent Pixels and some Galaxy phones) |
| Offline model (Qwen 2.5 0.5B) | On the phone | A one-time 550 MB download, 64-bit phone with about 4 GB RAM |
| Google Gemini | Cloud | Your own free key from [Google AI Studio](https://aistudio.google.com/apikey) |
| Groq (Llama 3.3) | Cloud | Your own free key from the [Groq console](https://console.groq.com/keys) |

The app doesn't include any API key. Keys you add are encrypted on the phone. Cloud options only get your question and a summary of totals, never your notes. The offline model is downloaded from this repository's [releases](https://github.com/zayanzaman/Wallet/releases/tag/model-qwen2.5-0.5b-v1) and checked by SHA-256 before use. It's licensed under [Apache 2.0](https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct/blob/main/LICENSE).

## Requirements

- Android 8.0 (API 26) or newer
- To build: Android Studio (latest stable) and JDK 21

## Build

```bash
git clone https://github.com/zayanzaman/Wallet.git
cd Wallet
./gradlew assembleDebug        # Windows PowerShell: .\gradlew.bat assembleDebug
./gradlew testDebugUnitTest    # unit tests
```

The debug APK is written to `app/build/outputs/apk/debug/`. You can also open the folder in Android Studio and press Run.

### Release builds

Release builds are signed with a key that is **not** part of this repository. Copy `keystore.properties.example` to `keystore.properties`, fill in your own keystore details, and run:

```bash
./gradlew bundleRelease        # Play Store (.aab)
./gradlew assembleRelease      # installable .apk
```

If `keystore.properties` is missing, the release APK is built unsigned. GitHub releases are built from `v*` tags using repository secrets.

## Project layout

```
app/src/main/java/com/zxn/wallet/
  ai/        Ask AI, offline model, cloud providers, insights, category suggestions
  data/      Room database, repositories, backup and CSV, settings, notes, recurring engine
  security/  app lock and the Keystore-encrypted secret store
  ui/        Jetpack Compose screens, view models, theme and components
```

Built with Kotlin, Jetpack Compose, Material 3, Room, Hilt, DataStore, WorkManager, ML Kit GenAI (Gemini Nano) and MediaPipe LLM Inference. Charts are drawn with Compose Canvas, and networking uses plain `HttpsURLConnection`.

## Privacy

The app collects no data. See [PRIVACY.md](PRIVACY.md) for the full policy, including what the optional AI features send.

## Contributing

Bug reports and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md). To report a security problem, see [SECURITY.md](SECURITY.md).

## License

Released under the [MIT License](LICENSE). Third-party libraries and the optional AI model keep their own licenses, listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
