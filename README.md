# DragSense AI

Native Android aim trainer (Kotlin, Jetpack Compose) for Free Fire-style drag practice, General
sensitivity calibration and muscle memory. Offline: no network permission, no accounts.

Independent personal project, not affiliated with Garena or Free Fire.

## Modules

| Module | Contents |
| --- | --- |
| `app` | Activity, navigation graph |
| `core:model` | Pure Kotlin: drag engine, analysis rules, calibration |
| `core:data` | Room (history) and DataStore (settings) |
| `core:ui` | Aurora Glass theme, shared components and plots |
| `feature:*` | home, training, calibration, analysis, history, settings |

## Run

Open the folder in Android Studio and run the `app` configuration (minSdk 26, JDK 17).
The Gradle wrapper script and jar are not committed yet; run `gradle wrapper` once to add them
for command-line builds.

CI (`.github/workflows/android.yml`) runs the unit tests, builds a debug APK (downloadable from
the run's artifacts) and runs the UI flow tests on an emulator.

## How the numbers work

- The crosshair moves `finger travel × sensitivity / 100`. This is the trainer's own linear model,
  not the game's curve, so treat a calibrated value as a starting point.
- "AI" coaching is currently rule-based analysis on the device; there is no machine-learning model.
