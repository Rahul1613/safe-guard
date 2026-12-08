# Contributing to SafeGuard

Thank you for your interest in improving SafeGuard!

## Development Setup

1. Clone the repository:
   ```bash
   git clone https://github.com/Rahul1613/safe-guard.git
   cd safe-guard
   ```
2. Open in Android Studio (JDK 17, Android SDK 35).
3. Run unit tests and lint before submitting changes:
   ```bash
   ./gradlew testDebugUnitTest lintDebug
   ```

## Guidelines

- Keep safety-critical flows (SMS, PIN cancellation, Duress PIN, Foreground Services) covered by unit tests.
- Never commit signing keystores (`*.jks`, `*.keystore`), `google-services.json`, or `local.properties`.
- Keep PRs focused and clearly describe the problem, fix, and test results.

## License

By contributing, you agree that your contributions will be licensed under the [MIT License](LICENSE).
