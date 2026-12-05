<h1 align="center">Oris</h1>

<p align="center">A free music player for Android. No ads, no tracking, no account.</p>

<p align="center">
  <a href="https://github.com/toilala/oris.music/releases/latest"><b>Download the latest release</b></a>
</p>

<p align="center"><img src="docs/player.webp" alt="Oris player" width="260"></p>

## Screenshots

<p align="center">
  <img src="docs/images/home.jpg" width="190" alt="Home">
  <img src="docs/images/player.jpg" width="190" alt="Player">
  <img src="docs/images/vinyl.jpg" width="190" alt="Vinyl player">
  <img src="docs/images/lyrics.jpg" width="190" alt="Lyrics">
</p>

## What it does

- Search and play music, with a queue, liked songs, playlists, and album and artist pages
- Synced lyrics from several sources that you can switch on, off and reorder
- Save songs for offline listening, a sleep timer, playback speed
- Colours that follow the album artwork, plus dark, light and pure black themes
- Different player styles and a few app icons to pick from
- Everything you like or play stays on your phone

## Download and install

1. Open the [latest release](https://github.com/toilala/oris.music/releases/latest) and download the `.apk` file.
2. Open the file on your phone. Android will ask you to allow installs from your browser or file manager. Allow it for this one install.
3. Tap Install.

Oris needs Android 8.0 (API 26) or newer.

### About the Play Protect warning

When you install, Google Play Protect may say the app is unsafe or "unrecognised". That does not mean it found anything wrong. It shows up because:

- the app is not installed from the Play Store,
- the APK is not signed with a key registered with Google Play, and
- the developer is new, so Google has no history for it.

Oris is not audited or verified by Google or anyone else. The source code is in this repository, so you can read it or build it yourself.

To install anyway:

1. On the warning, tap **More details**.
2. Tap **Install anyway**.
3. If asked, turn on **Allow from this source** in the settings screen that opens, then go back and install again.

If you would rather not use the warning flow at all, build the app from source (below).

## Build from source

You need JDK 17 and the Android SDK.

```
./gradlew :app:assembleFossDebug
```

The APK ends up in `app/build/outputs/apk/foss/debug/`.

## Licence

Oris is free software under the GNU General Public License v3. See [LICENSE](LICENSE).

### Credits

Parts of the library, settings and home structure follow Prism (https://github.com/Yigder/Prism, GPL-3.0), ported with its developer's blessing and adapted to Oris's own theme and data layer. Thanks to the Prism contributors.

The even-volume gain math and its audio-chain processor are adapted from Metrolist (https://github.com/MetrolistGroup/Metrolist, GPL-3.0), reworked for Oris's own playback engine. Thanks to the Metrolist contributors.
