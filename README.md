# Minimal Launcher

- Home: black screen, clock + date, nothing else.
- Swipe up: search, Favorites, Recent, "All apps". Long-press an app to favorite it.
- Swipe down (at top of list) or Back: close the drawer.
- Double-tap home: dim clock screen (tap to change style, Back to exit).

Build: open this folder in Android Studio, let Gradle sync, press Run.
Then: Settings > Apps > Default apps > Home app > Minimal Launcher.

## Getting an APK without Android Studio
Push this folder to a GitHub repo. The "Build APK" workflow runs automatically;
download `MinimalLauncher-debug-apk` from the run's Artifacts, unzip it, and install app-debug.apk.
