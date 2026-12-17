<h1 align="center">Oris</h1>

<p align="center">A free music player for Android. No ads, no tracking, no account.</p>

<p align="center">
  <img src="docs/images/home.jpg" width="190" alt="Home">
  <img src="docs/images/player.jpg" width="190" alt="Player">
  <img src="docs/images/lyrics.jpg" width="190" alt="Lyrics">
</p>

Grab the APK from [Releases](https://github.com/toilala/oris.music/releases/latest) and open it. Android 8.0 or newer.

Android warns you the first time, because the file did not come from the Play Store. Tap More details, then Install anyway. The signing key never changes, so a new version installs over the old one and your library stays. Each release page lists the APK's SHA-256 if you want to check the file.

Built from other open-source players, all GPL-3.0. See [CREDITS.md](CREDITS.md) for what came from where.

To build: JDK 17, the Android SDK, then `./gradlew :app:assembleFossDebug`
