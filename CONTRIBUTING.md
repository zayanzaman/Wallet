# Contributing

Thanks for your interest in improving Wallet.

## Getting started

1. Fork the repository and clone your fork.
2. Open it in Android Studio (JDK 21) and run the `app` configuration, or run `./gradlew assembleDebug`.
3. Create a branch for your change: `git checkout -b fix/short-description`.

## Guidelines

- Keep changes focused. One fix or feature per pull request.
- Money is stored as `Long` minor units (cents), never `Double`.
- One ViewModel per screen. UI strings go in `strings.xml`.
- Every Room schema change needs a version bump and a migration. Commit the exported schemas in `app/schemas`.
- The app is private and offline-first. Changes that add accounts, analytics or advertising won't be accepted.
- Never commit API keys, keystores, `keystore.properties` or model files. CI runs gitleaks.
- Before opening a pull request, run `./gradlew testDebugUnitTest lintDebug assembleDebug`.

## Reporting bugs

Open an issue with your Android version, device, the app version and steps to reproduce.

## License

By contributing you agree that your work is released under the project's [MIT License](LICENSE).
