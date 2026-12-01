# Contributing

1. Fork, create a branch, keep PRs small.
2. `./gradlew testDebugUnitTest lintDebug assembleDebug` must pass.
3. Conventions:
   - Money is stored as `Long` minor units (cents). Never `Double`.
   - One ViewModel per screen exposing `StateFlow<UiState>`, collected with `collectAsStateWithLifecycle`. Repositories return `Flow`.
   - No business logic in composables. No hard-coded UI strings (use `strings.xml`).
   - Every Room schema change bumps the version and ships a real `Migration`. Commit the exported schemas in `app/schemas`.
   - Versions live only in `gradle/libs.versions.toml`.
4. **Never commit secrets** (API keys, keystores, `keystore.properties`, `.env`) or model files (`*.task`). CI runs gitleaks and will fail.
