# Oris, ask by ask

Every ask from the product-vision notes and from 22 Dec, with what the code does about it.
Statuses are `done`, `half` (works, but not the whole ask), `missing`, and `dropped`
(on purpose, with the words that dropped it). Evidence is the file or symbol that carries
the ask, so a claim can be checked instead of trusted.

Read `half` as "the shape is there and something in the ask is not".

## Playback

| Ask | Status | Evidence | Note |
| --- | --- | --- | --- |
| Playback must not fail where Echo and Mochy play (17 Dec) | half | `playback/InnerTubeXResolver.kt`, `utils/potoken/PoTokenWebView.kt`, `utils/YTPlayerUtils.kt`, `playback/ResolveBehaviorTest.kt` | Several resolve routes and a client fallback. A failed resolve now retries twice from the player (`OrisApp` `onError` + `retryScope`) instead of sitting empty. |
| Stream quality: a ceiling per connection, stepped down on real failures (11 Dec, 22 Dec) | done | `playback/StreamQualityPicker.kt` `settingFor`, `settings/PlayerSettings.kt` `streamQuality`, `streamQualityMobile`, `downloadQuality`, `ui/screens/SoundSettingsPage.kt` | Wi-Fi and mobile data carry their own ceiling, all defaulting to Auto, and a download has its own default that falls back to the streaming choice. A song that fails to load still steps one tier down for ten minutes. |
| Pause when another app plays, one pause and one resume (5 Dec, 10 Dec, 17 Dec) | done | `playback/OrisMediaService.kt` (focus handling), `PlayerSettings.focusPause` | |
| Keep playing after swipe-away, background play off by default (17 Nov, 11 Dec) | done | `playback/OrisMediaService.kt`, `PlayerSettings` | |
| Sleep timer, and a stop that ends the track (11 Dec) | done | `playback/SleepTimer.kt`, `NowPlayingScreen` stop-after-song | |
| Crossfade and automix (9 Dec) | half | `playback/CrossfadeEngine.kt`, `OrisMediaService` automix | Crossfade is built; automix picks the next song but does not mix into it like the reference apps. |
| Gapless playback (11 Dec sweep) | missing | `OrisMediaService` mentions it only in a comment | |
| Offline like Echo: saved songs play from anywhere (5 Dec) | done | `playback/OfflineAudio.kt`, `playback/OfflineBatch` | |
| Quality chip can be hidden (3 Dec) | done | `PlayerSettings.showFormatBadge` | |
| No diagnostics on the player (17 Dec) | done | `NowPlayingScreen` plain failure line, `SettingsScreen` logs | The mini player still prints a short failure line. |

## The player

| Ask | Status | Evidence | Note |
| --- | --- | --- | --- |
| Five faces: Oris, Label, Poster, Type, Wash (17-19 Dec, 22 Dec) | done | `ui/player/skin/` `PlayerFace.kt`, `LabelFace.kt`, `PosterFace.kt`, `TypeFace.kt`, `WashFace.kt`; chooser in `SkinChooser.kt` | Each face previews itself in the chooser from a painted cover, so no network is needed to see it. |
| Tapping the artist name opens the artist (21 Nov) | done, today | `PlayerFace.kt` `artistTap`, used by all four skin faces; the default player already had it | Was dead on every skin face until 22 Dec. |
| Swipe up opens the words, swipe down closes, anywhere on the page (30 Nov, 1 Dec, 2 Dec) | half, today | `PlayerFace.kt` `facePull` on Wash and Type; Label and Poster carry their own | Wash and Type had no pull at all: the router only ran on the default player, so the one gesture every player has did nothing there. The gesture is wired now; the emulator proof still cannot run, because a tap on the mini player pill does not open the player in the harness and the pull is measured on Home instead. |
| Full artwork, edges melting into the page, no square seam (29 Nov, 1 Dec, 11 Dec) | done | `WashFace.kt` cover + `WashBackdrop`, `ui/components/Artwork.kt` | |
| Thumbnails never cropped (11 Dec) | done | `WashFace` cover `ContentScale.Fit`, `Artwork(uncropped = true)` on the detail banner | |
| Artwork motion, copied from the reference (11 Dec) | done | `skin/PlayerMotion.kt`, `docs/motion.md` | Numbers taken from the reference's own motion file, carried as tokens. |
| The cover's own colour is the page, text readable on it (3 Dec, 17 Dec) | done | `skin/WashColour.kt` | Ink is chosen from the page's luminance, not the cover's. |
| Volume bar built like the seek bar (11 Dec, 17 Dec) | done | `ui/player/HorizontalVolumeSlider.kt` | One control, two places. |
| The seek bar, drawn by the app rather than the toolkit (22 Dec) | done | `ui/player/skin/FaceChrome.kt` `SkinSeekRow`, `NowPlayingScreen.kt` `OrisSeekSection` | Same slim line, same weight, the played part in full ink, and the playhead read in the draw phase so a moving bar never recomposes. The shared row is verified by the `skin_poster` frame; Wash keeps its own bar, untouched. |
| Video in the player at its own aspect ratio, cut to the song (1 Dec, 10 Dec) | done | `NowPlayingScreen` `VideoModeSurface` | |
| Like animation in every player (9 Dec) | done | `ui/player/LikeBurst.kt`, `HeartBurstIcon` on the faces | |
| One lyric line on the player (9 Dec, 17 Dec) | done | `WashFace` `WashLyricLine`, `PlayerSettings.deckLyrics` | |
| Player opens and closes fast, motion to an iOS standard (17 Dec) | half | `ui/player/PlayerPageTransition.kt`, `ui/launch/LaunchIntro.kt` | Faster than it was; not measured against the reference. |
| No view counts on the player (17 Dec) | done | absent by construction | |

## Lyrics

| Ask | Status | Evidence | Note |
| --- | --- | --- | --- |
| Word-by-word lyrics (6 Dec, 9 Dec) | done | `lyrics/TtmlLines.kt` (word spans), `lyrics/LyricsDocument.kt` `LyricWord`, `ui/player/LyricsPane.kt` karaoke row with AGSL bloom | Only where the source carries word timings; line timing elsewhere. |
| Lyrics animations in the main player too (9 Dec) | half | `WashFace` `WashLyricLine` animates the line and the sung word; `PlayerSettings.lyricsLineAnim` | The pane has the full motion; the face has a line fade and a moving highlight, not the karaoke rise. |
| Line to line animation stepped up (10 Dec) | half | `LyricsPane` `restingAlphaOf`, `restingScaleOf`, `LyricAnim` | Three modes (Calm, Rise, Glow) with blur stages. |
| Plain lyrics scroll (10 Dec) | done | `LyricsPane` | |
| Lyrics load with the song, not when the pane opens (10 Dec) | done | `NowPlayingScreen` `faceLyrics` `LaunchedEffect`, `lyrics/LyricsRepository.kt` | |
| White lyric text by default, tint as an opt-in (9 Dec) | done | `LyricsPreferences` | |
| Small, seamless source selector (6 Dec) | done | `LyricsPane` source line | |
| Romanized reading (11 Dec sweep) | done | `lyrics/romanize/` | |
| Translation (11 Dec sweep) | missing | none | Not started. |
| Lyrics share card (6 Dec) | done | `lyrics/share/` | |

## Home, search, library

| Ask | Status | Evidence | Note |
| --- | --- | --- | --- |
| Home is the Echo arrangement, logo top-left, logo becomes the page name on scroll (29-30 Nov, 5 Dec) | done | `ui/screens/EchoHome.kt`, `EchoTitleBar` | |
| Logo on Home only (17 Dec) | done | `EchoTitleBar(restLabel = "Oris")`, other tabs keep their own titles | |
| Community playlists at the bottom of Home (30 Nov) | done | `HomeScreen.kt` community shelves | |
| Recommendations that vary, not the same song in every shelf (17 Dec) | half | `music/MusicCandidates.kt`, `data/mixes/Variety.kt` | Variety is enforced inside a mix; shelves can still overlap. |
| Quick picks that are not the songs never played (5-6 Dec) | half | `HomeScreen` quick picks | |
| Podcasts on Home, with a switch to turn them off (7 Dec) | done | `HomeSettings.podcasts` | |
| Search like the reference: moods, genres, your artists, suggestions while typing (9-10 Dec) | done | `ui/screens/SearchScreen.kt` | |
| Search keeps its results when you come back (10 Dec) | done | `SearchScreen` state hoisting | |
| Library like Echo, settings inside it (5 Dec) | done | `ui/screens/LibraryScreen.kt`, `ui/screens/ProfilePage.kt` | |
| A single song plays on tap, no one-song page (18 Nov) | done | `DetailScreen` single-song shortcut | |

## Queue

| Ask | Status | Evidence | Note |
| --- | --- | --- | --- |
| One live queue, dragging to reorder (3 Dec, 17 Dec) | done | `ui/screens/QueueScreen.kt` drag rows | |
| Queue top bar blurred like the rest (5 Dec) | done | `QueueScreen` | |
| Multi-select, swipe to remove with undo (22 Dec) | done | `ui/screens/QueueScreen.kt` selection state, bar above the first row, `QueueUndo` | Long press starts selection, a tap adds or drops a row, the bar above the first row carries the count, Done and Remove, the playing song is never removed, and both the bar and a swipe left keep what they took with its place so Undo restores it where it was. |
| Keep this queue: save queue, song and position, restore after a close (17 Dec) | missing | none | Agreed on 17 Dec, never built. |

## Artist page

| Ask | Status | Evidence | Note |
| --- | --- | --- | --- |
| Going through an artist's songs works (7 Dec) | half | `ui/screens/DetailScreen.kt` artist branch, `ui/screens/ArtistHero.kt` | Hero with a moving clip, subscriber count, subscribe, play and shuffle, the top five songs numbered one to five with this phone's play counts, then shelves of albums and singles. The shelf headings are still whatever the source calls them. |
| Subscribe to an artist (10 Dec) | done | `DetailScreen` `YouTube.subscribeChannel` | |
| No invented numbers on the page (10 Dec) | done | play counts come from `LibraryStore.playCounts` | Nothing shows a count the app did not measure. |

## Settings and customisation

| Ask | Status | Evidence | Note |
| --- | --- | --- | --- |
| Nav customisation (20 Nov, 9 Dec) | done | `settings/NavSettings.kt` | |
| Mini player styles (9 Dec) | done | `MiniStyle` in `settings/`, `MiniPlayer.kt` | |
| Every option previewed where it is changed (19 Nov, 9 Dec) | half | `skin/SkinOptions.kt` face sheet, `SkinChooser` previews, nav preview | Face and nav do; not every page. |
| No setting that does nothing (9 Dec, 10 Dec) | half | audited the rows reachable in `SettingsScreen.kt` | Rows exist for every feature below; a full pass over each row's effect is not done. |
| Defaults are the best option (10-11 Dec) | half | `PlayerSettings.defaults()` | Applied where he named one; not audited across every option. |
| Fonts parked (17 Dec) | dropped | "idk fonts leave it right now" | Bundled fonts stay; no font picker work. |
| Icon set, round and consistent (3 Dec, 10 Dec) | done | `ui/theme/OrisIcons.kt`, app icon variants | Wobble, Sprout and Ribbon removed as asked. |

## Platform

| Ask | Status | Evidence | Note |
| --- | --- | --- | --- |
| In-app updater (10 Dec) | done | `utils/OrisUpdater.kt`, `utils/InstallResultReceiver.kt` | |
| Widgets (5 Dec) | done | `playback/OrisWidget.kt`, `playback/OrisReplayWidget.kt` | |
| Predictive back (5 Dec) | done | `ui/components/PredictiveBack.kt`, `MainActivity` | |
| Playback notification with the artwork (21 Nov) | done | `playback/OrisMediaService.kt` | |
| Nothing vivo-specific, no package spoofing (21 Nov, 9 Dec) | done | no vivo code in the tree | Origin Island dropped on his word: "skip origin island go with others". |
| README short, no licence text (6 Dec, 17 Dec) | done | `README.md` | Licence text stays out until he writes it. |
| Release notes short, plain, no preamble (17 Dec) | done | `release.yml` inputs | Three sentences at most. |
| Lights-out lyrics (6 Dec) | dropped | "work on other things first remove lights out for this build", "totally" (7 Dec) | The page, the drift and the AOD handling are out of the build. |
| Equalizer (18 Nov) | dropped | "not in great shape" (18 Nov) | `EqualizerController` is still in the tree but no setting opens it. |

## 22 Dec, today

| Ask | Status | Evidence | Note |
| --- | --- | --- | --- |
| A link opens Oris and plays it (17:09) | done | `playback/PlayLink.kt`, `PlayLinkTest.kt`, `MainActivity` VIEW and SEND filters | |
| Cold cache must not leave the artwork blank; a failed fetch retries (17:17) | half | `OrisApp` `onError` retry twice, `WashFace` two-layer cover | Fixed in code, not seen on his phone yet. |
| The page backdrop is the artwork itself (17:11) | reverted on his word | `WashFace` `WashBackdrop`, `PlayerBackgroundStyle` | He saw 3.2.46 and said the player still looks wrong and that the live gradient read better. He is right: a hard blurred photograph behind the page is a smudge on a photographic cover. The drifting glow in the cover's own hue is the default again, and the blurred artwork is now its own choice in the face sheet, "Cover art", where a flat graphic cover can use it. |
| The cover is the page, full bleed, to his reference (07:09) | done | `NowPlayingScreen` `ArtworkCarousel(sleeve = false)`, `deckTop` | The sleeve card goes: the cover now runs to both screen edges with no inset, corner radius, border or shadow, its foot dissolves into the cover's own colour, and the title and artist sit on that dissolve. A wide cover leaves page colour above and below, and that colour is the cover's own, so it reads as one image. |
| The seek draws as a squiggle (17:34) | done | `PlayerSettings` `SeekDesign`, `WashFace` | The Wave design was mine, not a port: a sine with a fixed twenty radians across the bar and an amplitude of sixteen percent of the row height. Deleted rather than tuned, and a saved Wave reads back as the straight line. |
| The faces I drew are out (17:34) | done | `SkinChooser` `availableSkins`, `PlayerSkin` | Wash, Poster, Label and Type are no longer offered and a saved one reads back as the default. The picker offers the Oris face and the first copied face only. |
| The first copied face (18:00) | done | `skin/MetrolistFace.kt` | A copy of that player's default now-playing screen: blurred cover page, centred square cover, title and artist centred, a thin straight track with the times under the ends, three transport controls at its weights, its action row. GPL credit in the file header. |
| Artwork never cropped (17:11) | done | `ContentScale.Fit` on the cover and the detail banner | |
| Thumbnails at the size they are drawn, never upscaled (17:11) | done | `ui/components/Components.kt` `ytimgRung`, `Precision.INEXACT` | 320, 480, 640, 1280 rungs; the request asks for the nearest available. |
| Dead taps across the player, mini player, Home and the sheets (17:23) | done, today | `PlayerFace.kt` `artistTap`, `facePull`; `EchoHome` logo tap draws no ripple | The artist name was the dead one, on every skin face. The sweep found no other control that looks tappable and does nothing. The swipe was the same class of bug and is fixed with it. |
| Lyric motion with a measured frame cost (17:23) | not measured, closed | `.github/runtime/lyric_frames_check.py` | The check runs, the emulator cannot measure: it reports 245 frames since launch and 8 in a twelve second window, so any percentile from it would describe the software renderer rather than the app. A real number needs a Macrobenchmark frame timing run or a profileable build on a phone. |
| The Material set (17:09) | missing, out of this build | `app/build.gradle.kts` compose BOM, `gradle/libs.versions.toml` AGP | The app runs material3 1.3.0 because the Compose BOM pins it; the catalog's 1.5.0 line is read by nothing. The BOM bump reaches 1.5.0 and needs two things this build did not have: both seek bars redrawn without a composable in the track lambda (done, below), and Android Gradle plugin 9.1.0 because Compose 1.13.1 refuses 9.0.0. Raising the plugin also failed before compiling, so the set waits for its own pass with the build toolchain. |
| One consolidated build in the morning (17:24) | done | release v3.2.46, versionCode 226 | Everything above is in it except the Material set, which needs its own toolchain pass, and the lyric frame measurement, which is evidence rather than a feature. |
| The lyric line reads the OS remove animations switch (21:47) | done | `MiniLyricsTicker.kt`, `LyricsPane.kt` `LyricRow` | With the switch on, the sung word still lights at its moment; nothing rises, swells, blurs or slides, and a line change is a plain swap. Every other piece of motion in the app already read the switch, so this closes an accessibility gap and gives him an off switch for word by word. |
