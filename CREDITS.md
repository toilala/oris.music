# Credits

Oris is a music player for Android. Some of it started from other open-source music
players. All of them are licensed under the GNU General Public License v3.0, the same
licence this project uses, and each is credited here with what was taken and what changed.

## Mochy Music

- Source: https://github.com/realidkroo/Mochy-Music
- Licence: GPL-3.0
- Taken: the like animation, and layout, motion and player-surface detail that was adapted
  into our own composables. The player-to-mini-player flight follows their
  `ExpandingCardSurface` (PlayerPageTransition.kt): the card's tint fades out as the window
  opens, a dim behind it peaks mid flight, the content stays clipped inside the window, and one
  shape instance is moved per frame rather than a new one allocated. Ported 2026-12-11.
- Changed: rebuilt against our player state, our theming and our data layer. Names, colours,
  sizes and behaviour follow Oris, not the original app.

## southstar21-patches

- Source: https://github.com/southstar21dev/southstar21-patches
- Licence: GPL-3.0. Its glass shader helpers are themselves derived from
  Kyant0/AndroidLiquidGlass under Apache-2.0, whose notice travels with it in that repo's
  LICENSES/ directory.
- Taken: the shape of the customization, and the motion it moves on. Its GlassLook's ranges and
  defaults are the ones our customization screen uses (blur 0-40dp, refraction, tint strength,
  colour boost, clear edges, bar height 56-80dp, side margins, gap below, roundness, space at the
  ends, selection shade, extra width and inset, size while pressed, the liquid drop, haptics, and
  the mini player's bar height, tint and progress ring). Its Goo.java is the liquid outline our
  selection mark is traced from, and its Spring, Melt, TabTrail and JellyFeel are the springs and
  the melt our bar moves on, with their numbers kept exactly: a settle at damping 0.62, a melt at
  stiffness 520 and damping 0.85, a neck whose waist is 14dp and parts at 0.8, and a tab drop that
  holds 0.1s, swells to 1.2, stretches 0.11 with speed and nudges the bar at 30.
- Changed: written again for Compose. Their code draws Views and Drawables inside other people's
  apps through runtime patches; ours are composables over our own state, with the values read from
  our settings rather than from a patch preference.

## Prism

- Source: https://github.com/Yigder/Prism
- Licence: GPL-3.0
- Taken: the shape of the Library, Settings and Home screens.
- Changed: rebuilt on our navigation, our state and our settings storage.

## Echo Music

- Source: https://github.com/EchoMusicApp/Echo-Music
- Licence: GPL-3.0
- Taken: the player layout and its behaviour, used as a model.
- Changed: the player is our own code, written against our service and our queue.

## Licence

Oris is released under the GNU General Public License v3.0. The full text is in `LICENSE`.
