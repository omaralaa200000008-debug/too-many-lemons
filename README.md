# Too Many Lemons

A minimal Android app that puts the browser game [Too Many Lemons](https://patch.gg/play/jakey/too-many-lemons) on the home screen.

It is a single fullscreen `WebView` and nothing else: no game files are bundled, the site is simply loaded in the app.

- Package: `com.omar.lemons`
- minSdk 26, targetSdk 34, Kotlin
- JavaScript, DOM storage and media playback enabled, wide viewport
- Hardware back goes back inside the page and only exits when there is nothing to go back to
- Offline shows a "no connection, try again" screen

Every push to `main` builds the debug APK on GitHub Actions and publishes it to the [`latest` release](https://github.com/omaralaa200000008-debug/too-many-lemons/releases/latest).
