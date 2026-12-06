# Contributing to Motorola Music

Thank you for considering a contribution.

## Before you start

1. Search existing issues to avoid duplicate reports.
2. For substantial changes, open an issue first to discuss the approach.
3. Keep changes focused and consistent with the existing Kotlin and Jetpack Compose architecture.

## Development setup

- Android Studio
- A compatible JDK and Android SDK
- Android SDK Platform 37, as configured by the project
- An Android 7.0 (API 24) or newer emulator/device for runtime testing

Clone the repository and open it in Android Studio, or build from the command line:

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat test
```

## Pull request checklist

- [ ] The change has a clear purpose and description.
- [ ] The project builds successfully.
- [ ] Relevant unit tests pass.
- [ ] UI changes have been checked on an emulator or physical device.
- [ ] Permissions and lifecycle behavior have been considered.
- [ ] No signing keys, credentials, local configuration, generated build outputs, or personal data are included.
- [ ] Documentation is updated where needed.

## Code guidelines

- Prefer clear, descriptive names.
- Follow existing Kotlin formatting and Compose patterns.
- Keep UI state and playback/service responsibilities appropriately separated.
- Handle Android runtime permissions and lifecycle changes explicitly.
- Avoid introducing dependencies without explaining why they are needed.

## Submitting changes

Create a feature branch, commit your changes with a descriptive message, push the branch, and open a pull request against `main`. Include screenshots for visual changes when practical.

By submitting a contribution, you agree that it is provided under the project's Apache License 2.0, unless a separate written agreement says otherwise.
