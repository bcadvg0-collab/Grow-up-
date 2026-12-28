# Growth Tracker

## Android APK

The APK includes the tracker UI and a bundled offline mode. To use the full
existing feature set (SQLite sync, custom ringtone, and AI Developer Mode),
keep the Python server running in Termux on the same Android device:

1. In Termux, run `python ~/growth/server.py` as usual.
2. In Growth Tracker, choose **Options → Connect to local Termux server** and
   use `http://127.0.0.1:8000`.

Server mode continues to use the existing `tracker.db`, `ringtone.bin`, and
`OPENAI_API_KEY` environment configuration. The APK never exposes a remote
server URL; cleartext traffic is allowed only for localhost. Offline mode keeps
its data in the app's private WebView storage and is separate from the Termux
database.

To build locally, open this project in Android Studio or run
`gradle assembleDebug` with JDK 17 and Android SDK platform 35 installed. The
debug APK is created at `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions also builds the debug APK on pushes, pull requests, or manual
workflow dispatch. Download it from the `growth-tracker-debug-apk` workflow
artifact.
