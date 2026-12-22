# Player motion, measured

The player's motion is copied, not invented. This page holds the numbers as they are written in
the open-source players, so a value in `OrisMotion.kt` can always be traced back to a source line.

Read from Mochy's source on 2026-12-22 (github.com/realidkroo/Mochy-Music, package
`com.mochyy.mochymusic`). Paths below are relative to `app/src/main/kotlin/com/mochyy/mochymusic/`.

## Mochy's own tokens

`ui/utils/MochyMotion.kt`

| token | damping | stiffness | note |
| --- | --- | --- | --- |
| Sheet | 0.92 | 340 | sheets and overlays, visibility threshold 0.0005 |
| SheetSize | 0.92 | 340 | a sheet growing to fit new content |
| PlayerSheetDp | 0.98 | 240 | player expand and collapse, visibility threshold 0.05.dp |
| NavSlide | 0.92 | 420 | screen push and pop |
| NavFade | 1.00 | 480 | matched to NavSlide so slide and opacity never drift |
| Header | 0.90 | 360 | collapsing headers, chrome reveals |
| Morph | 0.88 | 300 | organic morphs, page switches |
| Snappy | 0.82 | 460 | press feedback, badges, micro-interactions |

## Player open, close and page switch

`ui/player/PlayerPageTransition.kt`

- Open: spring(damping 0.84, stiffness 290, visibility threshold 0.0005)
- Close: spring(damping 0.96, stiffness 340, visibility threshold 0.0005)
- Page to page: `MochyMotion.Morph` (0.88 / 300)

## Mini to full, and pulling the sheet away

`ui/player/BottomSheetPlayer.kt`

- The artwork grows from 0.7 to 1.0 as the sheet opens: `scale = 0.7f + 0.3f * openProgress`
- Pulling the page down shrinks it: `scale = 1f - 0.08f * pull`
- Chrome hiding and showing: `MochyMotion.Morph` (0.88 / 300)

## Every press and release

`ui/player/PlayerControls.kt`

- Press scale: `if (pressed) 0.86f else 1f`, spring(damping 0.54, stiffness 720) — the same spring
  down and back, no separate release curve
- A hold that repeats: spring(damping 0.6, stiffness 520)
- Unavailable control: alpha 0.36

## The artwork

`ui/player/MorphingCover.kt`

- Playing, edge to edge: 1.05. Playing, card: 1.0. Paused, card: 0.94. Paused, edge: 1.0
- Spec: tween(400, FastOutSlowIn)
- A song change slides the card out on tween(650, FastOutSlowIn)

## The lyric line

`ui/player/LyricsGlowLine.kt`

- Rest size by state: being sung 1.06, upcoming 0.98, past 0.93, other 0.95
- The line's own change: spring, with the fade on tween(350) and a slower tween(600) for the
  secondary motion; the sub-line expands on tween(SubTextFadeMs)
- Only lines without word timing move as a whole; word-timed lines rise word by word

## The seek

`ui/player/PlayerProgressSlider.kt`

- A grabbed bar stretches with the drag and thins: `scaleX = (width + |dx|) / width`,
  `scaleY = 1f - 0.18f * pull`
- Release springs back: spring(damping 0.45, stiffness 420)
- The time labels cross-fade: fadeIn(tween(220)) together with fadeOut(tween(160))
- A settle on tween(520)

## The like

`ui/player/LikeBurst.kt`

- Pop: scale to 1.32 on tween(110, LinearOutSlowIn), then spring(damping 0.3, stiffness 360) home
- Redness on tween(110); the burst on tween(620, LinearOutSlowIn); the fade on tween(520)
- Landing: 1.3 on tween(90, LinearOutSlowIn), then spring(damping 0.35, stiffness 520)
- The button's own visibility: tween(320) in, tween(460) out

## Still to measure

Echo, BitChord, Prism and Aether, for the places Mochy has no answer (the seek thumb's own travel,
the feather at the cover's edge, and the page entrance's stagger).
