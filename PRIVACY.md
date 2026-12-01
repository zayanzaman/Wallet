# Privacy policy — Wallet

_Last updated: 1 December 2026_

Wallet is a personal finance tracker. It is built so that **your data stays on your phone**.

**What we collect:** nothing. Wallet has no account system, no servers of its own, no analytics, no advertising and no crash reporting.

**Where your data is stored:** accounts, transactions, budgets, recurring items, settings and notes are stored in the app's private storage on your device. If you have Android backup enabled, Android may include the app's database in your own Google device backup; you can turn that off in Android settings. API keys are never included in backups.

**Files you export:** backups (JSON) and CSV exports are written only to a location you pick. Treat them as private, because they contain your financial data.

**Optional AI features:**
- *On-device (default):* questions are answered on your phone (Gemini Nano via Android AICore where supported, otherwise rule-based). Nothing is sent anywhere.
- *Offline AI model (opt-in):* if you tap *Enable AI and download*, Wallet downloads Google's Gemma 3 1B model file (about 550 MB) once from this project's GitHub release page over HTTPS. The request contains nothing about you or your data (GitHub, like any web server, sees your IP address; see the [GitHub privacy statement](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement)). The file is checked against a fixed SHA-256 fingerprint, kept only in the app's private storage, excluded from backups, and runs fully offline: your questions and data never leave the phone. You can delete it in Settings → AI assistant. The model is provided under the [Gemma Terms of Use](https://ai.google.dev/gemma/terms).
- *Cloud AI (opt-in):* if you choose Google Gemini or Groq in Settings → AI assistant and enter your **own** API key, then each time you ask a question Wallet sends that provider your question plus a short summary computed on your phone (totals per period and category, balances, budgets, recurring items, and category/account names). Transaction notes and your Notes are **never** sent. This data is processed by the provider under its own terms: [Google Gemini API terms](https://ai.google.dev/gemini-api/terms), [Groq privacy policy](https://groq.com/privacy-policy/). On free tiers providers may use submitted content to improve their services. You can switch back to On-device or remove your key at any time.

**Permissions:** notifications (reminders for recurring items), biometrics (optional app lock), internet (only used to download the optional offline AI model and for the optional cloud AI).

**Children:** Wallet is not directed at children under 13.

**Contact:** open an issue on the project's GitHub page.
