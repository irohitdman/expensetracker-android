# Kharcha (working name: Expenses Log)

Android app that turns Indian bank, card and UPI SMS into a categorised expense and income log.
See `PROJECT_CONTEXT.md` for goals and decisions, `docs/UI_STYLE.md` for the visual rules.

## Install on your phone
1. Download the latest APK from this repo's Releases page (or `adb install Kharcha-<version>-release.apk`).
2. Open it and allow "Install unknown apps" for the app you opened it from.
3. Open Kharcha, tap **Get started**, then **Allow SMS access**. The last 6 months of SMS are imported in the background.

## Build
Needs Android Studio installed (its bundled JDK and SDK are used).

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew test                 # parser, categorizer and projection tests
./gradlew :app:assembleRelease # app/build/outputs/apk/release/app-release.apk
```

## Layout
| Module | What |
|---|---|
| `core/sms-parser` | Pure Kotlin SMS parser + fixture tests (also runs on `samples/*.sms`) |
| `core/categorizer` | Category seed, merchant dictionary, keyword hints, user rules |
| `core/insights` | Projection and "vs last 30 days" maths |
| `app` | Room + SQLCipher database, SMS receiver, backfill worker, notifications, Compose UI |

Designs: `design/kharcha-screens/` (approved .dc.html sources and PNG renders). Real-app screenshots: `docs/kharcha-app/`.
