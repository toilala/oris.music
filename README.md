<h1 align="center">Oris</h1>

<p align="center">A free music player for Android. No ads, no tracking, no account.</p>

<p align="center">
  <img src="docs/images/home.jpg" width="190" alt="Home">
  <img src="docs/images/player.jpg" width="190" alt="Player">
  <img src="docs/images/lyrics.jpg" width="190" alt="Lyrics">
</p>

## Download

Get the latest APK from [Releases](https://github.com/toilala/oris.music/releases/latest) and open it on your phone. Needs Android 8.0 or newer.

## Installing it

Android warns the first time, and the warning is about where the file came from rather than what it does. Play Protect shows "unsafe app blocked" or "this app was not scanned" for any app that did not come from the Play Store, which is every APK downloaded from a Releases page.

To get past it:

1. Tap **More details**, then **Install anyway**.
2. If Play Protect offers to scan the file first, you can let it or skip it.

Releases are signed with the same key every time, so a new version installs over the old one and keeps your library. Each release page lists the SHA-256 of its APK, so you can check that the file you downloaded is the one that was published.

## Credits

Parts of Oris started from other open-source music players, all GPL-3.0 like this project.
See [CREDITS.md](CREDITS.md) for what came from where and what changed.

## Build

You need JDK 17 and the Android SDK.

```
./gradlew :app:assembleFossDebug
```

The APK ends up in `app/build/outputs/apk/foss/debug/`.
