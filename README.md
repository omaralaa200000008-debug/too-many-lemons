# Too Many Lemons

A minimal Android app that puts the browser game [Too Many Lemons](https://patch.gg/play/jakey/too-many-lemons) on the home screen.

It is a single fullscreen `WebView` and nothing else: no game files are bundled, the site is simply loaded in the app.

- Package: `com.omar.lemons`
- minSdk 26, targetSdk 34, Kotlin
- JavaScript, DOM storage, database, media playback, mixed content and image loading all enabled
- A normal Chrome-on-Android user agent (the default WebView `; wv` marker makes some sites serve a broken page)
- A loading spinner while the page loads, and a readable error screen with the URL and the last error instead of a black screen
- Hardware back goes back inside the page and only exits when there is nothing to go back to
- WebView remote debugging enabled (`chrome://inspect`)

## Versions

- 2.0 - fixes the black screen: Chrome mobile user agent, complete WebView settings, loading spinner, on-screen error details with a retry button, WebView debugging.
- 1.0 - first build.

Every push to `main` builds the debug APK on GitHub Actions and publishes it to the [`latest` release](https://github.com/omaralaa200000008-debug/too-many-lemons/releases/latest).
