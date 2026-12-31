<h1 align="center">Oris</h1>

<p align="center">A free music player for Android. No ads, no tracking, no account.</p>

| <img src="docs/images/home.jpg" width="220" alt="Home"> | <img src="docs/images/player.jpg" width="220" alt="Player"> | <img src="docs/images/lyrics.jpg" width="220" alt="Lyrics"> |
|:--:|:--:|:--:|
| <b>home</b><br><sub>mixes, quick picks, moods</sub> | <b>player</b><br><sub>the colour comes from the cover</sub> | <b>lyrics</b><br><sub>line by line</sub> |

| <img src="docs/images/home-dark.png" width="220" alt="Home"> | <img src="docs/images/search-dark.png" width="220" alt="Search"> | <img src="docs/images/settings-dark.png" width="220" alt="Settings"> |
|:--:|:--:|:--:|
| <b>home</b> | <b>search</b> | <b>settings</b> |

<p align="center"><a href="https://github.com/toilala/oris.music/releases/latest"><b>Download the APK</b></a><br>Android 8.0 or newer</p>

Android warns you the first time, because the file did not come from the Play Store. Tap More details, then Install anyway. The signing key never changes, so a new version installs over the old one and your library stays. Each release page lists the APK's SHA-256 if you want to check the file.

Built from other open-source players, all GPL-3.0. See [CREDITS.md](CREDITS.md) for what came from where.

To build: JDK 17, the Android SDK, then `./gradlew :app:assembleFossDebug`
