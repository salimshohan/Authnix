# Contributing to Authnix

Thank you for your interest in contributing to Authnix!

## Core Principles

- **Pure Java Only**: All application source and test code must be written in **Java 17**. Do not introduce Kotlin files or Jetpack Compose.
- **Android Views & XML**: Use standard Android Views, XML layouts, and Material Components.
- **Offline-First & Private**: Do not add analytics, ads, crash trackers, or background network calls.
- **No Secrets**: Never commit keystores (`*.jks`, `*.keystore`), `key.properties`, `local.properties`, or real 2FA secrets. Use only RFC test vectors and dummy keys in tests.

## Branch Naming

- `feat/<short-description>` for new features
- `fix/<short-description>` for bug fixes
- `docs/<short-description>` for documentation changes
- `test/<short-description>` for test additions or improvements

## Running Checks Before Submitting a PR

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
```

## Pull Request Guidelines

1. Keep pull requests focused on a single logical change.
2. Add or update JVM unit tests for changes in `app.authnix.security` or `app.authnix.model`.
3. Follow the formatting rules in `.editorconfig` (4-space indentation for Java and XML, UTF-8, LF line endings).
4. Ensure CI passes all unit tests, lint checks, and the debug build.
