# DaySurplus

An Android app for tracking daily surplus, expenses and income: categorised history,
global date-range filtering, and expense/income analytics with charts. All data stays
on the device — there is no account and no network access.

## Requirements

- **JDK 17** (AGP 8.13.1 requires 17; JDK 8 and JDK 21+ fail)
- Android SDK with API 36 platform and build-tools
- Android Studio (optional) or the Gradle wrapper

The SDK path lives in the git-ignored `local.properties`.

## Build and test

```powershell
# Windows helper: resolves JDK 17 and runs the Gradle wrapper
powershell -ExecutionPolicy Bypass -File scripts\android\build.ps1 -Variant debug
powershell -ExecutionPolicy Bypass -File scripts\android\build.ps1 -Variant debug -Test
powershell -ExecutionPolicy Bypass -File scripts\android\build.ps1 -Variant release
```

Or directly with the wrapper, as long as `JAVA_HOME` points at JDK 17:

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

APKs land in `app/build/outputs/apk/<variant>/`.

## Install on a device

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb install -r app\build\outputs\apk\debug\app-debug.apk

# Launch, verify the focused window and capture a screenshot + logcat
powershell -ExecutionPolicy Bypass -File scripts\android\verify-app.ps1 `
    -Serial <serial> -Package com.daysurp.app
```

`verify-app.ps1` handles the OxygenOS wake/unlock sequence and the Windows
binary-redirect trap: it wakes the screen, dismisses the keyguard, launches the
activity, checks the focused window, captures a screenshot and scans logcat for
crashes. A screenshot under ~30 KB is a cached black framebuffer, not success.

## Features

- daily surplus tracking driven by an idempotent WorkManager chain (no double-apply
  after a restart or reboot)
- expense and income categorisation with keyword-based inference
- custom categories per type: create, rename, delete
- collapsible history grouped by category, with search, scope and category filters
- global date-range filter with 7/30/90/180/365-day presets plus a custom range
- `%`-based grouping with ISO week keys for weekly analytics
- expense and income pie charts, a surplus/income/expense line chart, and analytics
  for saving ratio, monthly averages, top descriptions and top spending days
- JSON backup export/import (replace or merge) and CSV export
- daily automatic backup with 7-file rotation into the app's external files directory
- structured logging to Logcat and to a daily file under `files/logs/`
- English and Italian localisation
- dark theme by default, with a System / Light / Dark setting and dynamic colour
- the running total and daily surplus accumulate in exact integer cents
- an explicit warning instead of an empty list when stored data cannot be read

## Project layout

```
app/src/main/java/com/daysurp/app/
├── data/            DataStore repository + backup codec/validator
├── domain/          pure Kotlin logic (date ranges, schedule, CSV, models)
├── ui/screen/       Compose screens
├── ui/viewmodel/    state holders
├── ui/theme/        Material 3 colour schemes
├── utils/           logging, amount parsing, math
└── worker/          WorkManager workers (daily surplus, auto backup)
scripts/android/     build and device-verification helpers
```

## Data and privacy

State is persisted locally with DataStore Preferences and JSON serialisation. Model
fields are normalised on load so taxonomy changes never lose existing entries, and
every write that touches the running total is a single atomic DataStore edit. Backups
are validated (schema version, finite values, non-negative dates) before import. The
app requests no network permission and no runtime storage permission.

## Money

The two values the app *accumulates* — the running total and the daily surplus — are
persisted as integer minor units (cents) under `total_amount_minor` /
`daily_increase_minor`, and every one of their updates is integer arithmetic. The
legacy `Double` keys are still written, rounded to whole cents, so a store remains
readable by an older build, and a store that only has them is read back through the
same cent rounding.

Per-entry amounts stay `Double` on disk (the backup format depends on it) but are
canonicalised to whole cents on write, so the aggregates they feed round correctly at
display time. Moving the persisted entries to minor units as well is the remaining
step; it changes the backup schema and is tracked in the handoff notes.

## Launcher icon

The icon is generated, not hand-edited, so it can never drift from the source art:

```bash
python scripts/android/build-launcher-icons.py
```

It reads `scripts/android/launcher-icon-source.jpg` and writes every adaptive
`ic_launcher_foreground` plus the API<26 `ic_launcher` / `ic_launcher_round`
bitmaps into `app/src/main/res/mipmap-*dpi/`. The subject is centred and scaled to
**56 %** of the 108 dp canvas because an adaptive icon is masked to roughly its
central 61 % — anything larger loses its edges. The background layer is the flat
brand green in `res/drawable/ic_launcher_background.xml`.

## Release builds

Releases run R8. Gson deserialises the persisted models by field-name reflection and
resolves `TypeToken<List<Foo>>` through a generic signature at runtime, so
[proguard-rules.pro](app/proguard-rules.pro) keeps those models and the `Signature`
attribute. **R8 fails silently here**: a stripped signature renders as an empty
history and zeroed charts, not as an error. Re-verify any change to the persistence
layer on a release build, not only in debug.

Release signing is opt-in and secret-free in the repository: copy
[keystore.properties.template](keystore.properties.template) to `keystore.properties`
(both it and the `*.jks` keystore are git-ignored) and fill in `storeFile`,
`storePassword`, `keyAlias` and `keyPassword`. With that file present
`assembleRelease` produces a signed `app-release.apk`; without it the APK is left
unsigned. Generating the key once and backing it up matters — losing it means no
future update can be published for this application id.

## License

MIT — see [LICENSE](LICENSE).
