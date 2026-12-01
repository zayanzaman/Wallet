# Privacy Policy

**Wallet**, effective 1 December 2026

Wallet keeps your financial data on your phone. This policy explains what the app stores and the optional features that use the internet.

## Summary

- No account, no sign-in.
- No ads, no analytics, no crash reporting, no tracking.
- No data is sent to the developer or to any server operated by the developer.
- Your transactions and notes never leave your device unless you export them yourself.

## What is stored on your device

Accounts, transactions, budgets, recurring items, notes and settings are stored in the app's private storage. If Android backup is turned on, Android may include the app's database in your own Google device backup; you can turn this off in Android settings. API keys are never included in backups.

Backups (JSON) and CSV exports are only written to a location you choose. They contain your financial data, so keep them private.

## Optional AI features

- **On-device:** questions are answered on your phone, using Gemini Nano on supported phones or the built-in rules. Nothing is sent anywhere.
- **Offline AI model:** if you tap *Enable AI and download*, Wallet downloads the Qwen 2.5 0.5B Instruct model (about 550 MB) once from this project's GitHub releases over HTTPS. The request contains nothing about you or your data, although GitHub sees your IP address like any website ([GitHub privacy statement](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement)). After that the model runs offline and your questions stay on the phone. You can delete it in Settings → AI assistant. The model is released under the [Apache 2.0 licence](https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct/blob/main/LICENSE).
- **Cloud AI:** if you choose Google Gemini or Groq and enter your own API key, each question is sent to that provider together with a short summary made on your phone (totals, balances, budgets, recurring items and category and account names). Transaction notes and your Notes are never sent. The provider handles this data under its own terms ([Gemini API terms](https://ai.google.dev/gemini-api/terms), [Groq privacy policy](https://groq.com/privacy-policy/)). Free tiers may use what you send to improve their services. You can switch back to on-device or remove your key at any time.

## Permissions

Notifications (reminders for recurring items), biometrics (optional app lock) and internet (only for the optional offline model download and cloud AI).

## Children

Wallet is not directed at children under 13.

## Changes to this policy

Changes will be posted here with a new effective date.

## Contact

Open an issue on the project's GitHub page.
