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
