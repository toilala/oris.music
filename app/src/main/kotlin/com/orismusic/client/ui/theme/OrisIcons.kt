package com.orismusic.client.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/*
 * The Oris icon set: chubby, hand-drawn geometry with round caps and joins, on a 24 grid.
 * Filled glyphs for the transport, outlined ones for everything else, so the play cluster
 * reads as the loudest thing on a screen.
 */
object OrisIcons {
    private fun build(name: String, w: Float, h: Float, paths: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, w, h).apply(paths).build()

    private fun p(b: ImageVector.Builder, d: String) {
        b.addPath(PathParser().parsePathString(d).toNodes(), fill = SolidColor(Color.Black))
    }

    private fun ps(b: ImageVector.Builder, d: String, w: Float = 2.0f) {
        b.addPath(
            PathParser().parsePathString(d).toNodes(),
            stroke = SolidColor(Color.Black), strokeLineWidth = w,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
    }

    val Home: ImageVector by lazy {
        build("Home", 24.0f, 24.0f) {
        ps(this, "M4.5 10.8 L12 4.5 L19.5 10.8 V18.6 A1.4 1.4 0 0 1 18.1 20 H14.6 V14.5 H9.4 V20 H5.9 A1.4 1.4 0 0 1 4.5 18.6 Z")
        }
    }

    val Search: ImageVector by lazy {
        build("Search", 24.0f, 24.0f) {
        ps(this, "M10.8 10.8 m-6.3 0 a6.3 6.3 0 1 0 12.6 0 a6.3 6.3 0 1 0 -12.6 0 M15.3 15.3 L20 20")
        }
    }

    // A play mark with no points on it: every corner is a curve, the body is heavy, and the two
    // long sides bow out a little so the mark reads as a solid object rather than a wedge.
    val PlayArrow: ImageVector by lazy {
        build("PlayArrow", 24.0f, 24.0f) {
        p(this, "M9.9 5.9 C8.5 5.1 6.8 6.1 6.8 7.7 L6.8 16.3 C6.8 17.9 8.5 18.9 9.9 18.1 L17.6 13.7 C18.9 12.9 18.9 11.1 17.6 10.3 Z")
        }
    }

    // Two blocks, not two strokes: a rounded bar each, as wide as the play mark is heavy.
    val Pause: ImageVector by lazy {
        build("Pause", 24.0f, 24.0f) {
        p(this, "M8.4 6.2 h1.9 a1.7 1.7 0 0 1 1.7 1.7 v8.2 a1.7 1.7 0 0 1 -1.7 1.7 h-1.9 a1.7 1.7 0 0 1 -1.7 -1.7 v-8.2 a1.7 1.7 0 0 1 1.7 -1.7 Z")
        p(this, "M13.7 6.2 h1.9 a1.7 1.7 0 0 1 1.7 1.7 v8.2 a1.7 1.7 0 0 1 -1.7 1.7 h-1.9 a1.7 1.7 0 0 1 -1.7 -1.7 v-8.2 a1.7 1.7 0 0 1 1.7 -1.7 Z")
        }
    }

    val SkipNext: ImageVector by lazy {
        build("SkipNext", 24.0f, 24.0f) {
        p(this, "M5.2 6.2 C5.2 5.0 6.5 4.3 7.6 5.0 L14.2 10.6 C15.3 11.3 15.3 12.7 14.2 13.4 L7.6 19.0 C6.5 19.7 5.2 19.0 5.2 17.8 Z")
        p(this, "M15.8 5 h2.2 a1.2 1.2 0 0 1 1.2 1.2 v11.6 a1.2 1.2 0 0 1 -1.2 1.2 h-2.2 a1.2 1.2 0 0 1 -1.2-1.2 V6.2 A1.2 1.2 0 0 1 15.8 5 Z")
        }
    }

    val SkipPrevious: ImageVector by lazy {
        build("SkipPrevious", 24.0f, 24.0f) {
        p(this, "M18.8 6.2 C18.8 5.0 17.5 4.3 16.4 5.0 L9.8 10.6 C8.7 11.3 8.7 12.7 9.8 13.4 L16.4 19.0 C17.5 19.7 18.8 19.0 18.8 17.8 Z")
        p(this, "M8.2 5 H6 A1.2 1.2 0 0 0 4.8 6.2 v11.6 A1.2 1.2 0 0 0 6 19 h2.2 a1.2 1.2 0 0 0 1.2-1.2 V6.2 A1.2 1.2 0 0 0 8.2 5 Z")
        }
    }

    val Shuffle: ImageVector by lazy {
        build("Shuffle", 24.0f, 24.0f) {
        ps(this, "M4 7.5 h2.6 c3.8 0 5 9 9.2 9 H19 M19 14 l2 2.5 -2 2.5 M4 16.5 h2.6 c1.5 0 2.7-1.5 3.6-3.1 M13.2 9.9 c0.8-1.7 1.9-2.4 3.6-2.4 H19 M19 5 l2 2.5 -2 2.5")
        }
    }

    val Repeat: ImageVector by lazy {
        build("Repeat", 24.0f, 24.0f) {
        ps(this, "M4.5 8.5 A3.5 3.5 0 0 1 8 5 h10.5 M15.5 2.5 L18.5 5.5 L15.5 8.5 M19.5 15.5 A3.5 3.5 0 0 1 16 19 H5.5 M8.5 21.5 L5.5 18.5 L8.5 15.5")
        }
    }

    val RepeatOne: ImageVector by lazy {
        build("RepeatOne", 24.0f, 24.0f) {
        ps(this, "M4.5 8.5 A3.5 3.5 0 0 1 8 5 h10.5 M15.5 2.5 L18.5 5.5 L15.5 8.5 M19.5 15.5 A3.5 3.5 0 0 1 16 19 H5.5 M8.5 21.5 L5.5 18.5 L8.5 15.5 M11 10.4 l1.3-0.9 V14.6", 1.8f)
        }
    }

    val Favorite: ImageVector by lazy {
        build("Favorite", 24.0f, 24.0f) {
        p(this, "M12 20.3 C6.4 16.3 3 12.9 3 9.4 C3 6.9 5 5 7.4 5 C9 5 10.6 5.9 12 7.4 C13.4 5.9 15 5 16.6 5 C19 5 21 6.9 21 9.4 C21 12.9 17.6 16.3 12 20.3 Z")
        }
    }

    val FavoriteBorder: ImageVector by lazy {
        build("FavoriteBorder", 24.0f, 24.0f) {
        ps(this, "M12 20.3 C6.4 16.3 3 12.9 3 9.4 C3 6.9 5 5 7.4 5 C9 5 10.6 5.9 12 7.4 C13.4 5.9 15 5 16.6 5 C19 5 21 6.9 21 9.4 C21 12.9 17.6 16.3 12 20.3 Z")
        }
    }

    val MoreVert: ImageVector by lazy {
        build("MoreVert", 24.0f, 24.0f) {
        p(this, "M12 5.6 m-1.7 0 a1.7 1.7 0 1 0 3.4 0 a1.7 1.7 0 1 0 -3.4 0")
        p(this, "M12 12 m-1.7 0 a1.7 1.7 0 1 0 3.4 0 a1.7 1.7 0 1 0 -3.4 0")
        p(this, "M12 18.4 m-1.7 0 a1.7 1.7 0 1 0 3.4 0 a1.7 1.7 0 1 0 -3.4 0")
        }
    }

    val Settings: ImageVector by lazy {
        build("Settings", 24.0f, 24.0f) {
        p(this, "M19.14,12.94c0.04-0.3,0.06-0.61,0.06-0.94c0-0.32-0.02-0.64-0.07-0.94l2.03-1.58c0.18-0.14,0.23-0.41,0.12-0.61 l-1.92-3.32c-0.12-0.22-0.37-0.29-0.59-0.22l-2.39,0.96c-0.5-0.38-1.03-0.7-1.62-0.94L14.4,2.81c-0.04-0.24-0.24-0.41-0.48-0.41 h-3.84c-0.24,0-0.43,0.17-0.47,0.41L9.25,5.35C8.66,5.59,8.12,5.92,7.63,6.29L5.24,5.33c-0.22-0.08-0.47,0-0.59,0.22L2.74,8.87 C2.62,9.08,2.66,9.34,2.86,9.48l2.03,1.58C4.84,11.36,4.8,11.69,4.8,12s0.02,0.64,0.07,0.94l-2.03,1.58 c-0.18,0.14-0.23,0.41-0.12,0.61l1.92,3.32c0.12,0.22,0.37,0.29,0.59,0.22l2.39-0.96c0.5,0.38,1.03,0.7,1.62,0.94l0.36,2.54 c0.05,0.24,0.24,0.41,0.48,0.41h3.84c0.24,0,0.44-0.17,0.47-0.41l0.36-2.54c0.59-0.24,1.13-0.56,1.62-0.94l2.39,0.96 c0.22,0.08,0.47,0,0.59-0.22l1.92-3.32c0.12-0.22,0.07-0.47-0.12-0.61L19.14,12.94z M12,15.6c-1.98,0-3.6-1.62-3.6-3.6 s1.62-3.6,3.6-3.6s3.6,1.62,3.6,3.6S13.98,15.6,12,15.6z")
        }
    }

    val QueueMusic: ImageVector by lazy {
        build("QueueMusic", 24.0f, 24.0f) {
        ps(this, "M4 6.5 h13 M4 11 h13 M4 15.5 h6.5 M17.5 18.8 m-2 0 a2 2 0 1 0 4 0 a2 2 0 1 0 -4 0 M17.5 18.8 V11.5 l3.5 1.1")
        }
    }

    val Close: ImageVector by lazy {
        build("Close", 24.0f, 24.0f) {
        ps(this, "M6 6 L18 18 M18 6 L6 18")
        }
    }

    val KeyboardArrowDown: ImageVector by lazy {
        build("KeyboardArrowDown", 24.0f, 24.0f) {
        ps(this, "M6 9.5 L12 15.5 L18 9.5", 2.2f)
        }
    }

    val KeyboardArrowUp: ImageVector by lazy {
        build("KeyboardArrowUp", 24.0f, 24.0f) {
        ps(this, "M6 14.5 L12 8.5 L18 14.5", 2.2f)
        }
    }

    val Download: ImageVector by lazy {
        build("Download", 24.0f, 24.0f) {
        ps(this, "M12 4.5 V14 M7.8 10.2 L12 14.4 L16.2 10.2 M5 16.5 V18.6 A1.4 1.4 0 0 0 6.4 20 h11.2 a1.4 1.4 0 0 0 1.4-1.4 v-2.1")
        }
    }

    val History: ImageVector by lazy {
        build("History", 24.0f, 24.0f) {
        ps(this, "M19.2 12 a7.2 7.2 0 1 1 -2.1-5.1 M17.5 3.4 v3.8 h-3.8 M12 8 V12.3 l3 1.8")
        }
    }

    val Timer: ImageVector by lazy {
        build("Timer", 24.0f, 24.0f) {
        ps(this, "M12 20.5 a7 7 0 1 1 0-14 a7 7 0 0 1 0 14 M12 11 v3.4 M9.6 3.5 h4.8 M12 3.5 V6.5")
        }
    }

    val Tune: ImageVector by lazy {
        build("Tune", 24.0f, 24.0f) {
        ps(this, "M4.5 8 h9 M18 8 h1.5 M16 8 m-2 0 a2 2 0 1 0 4 0 a2 2 0 1 0 -4 0 M4.5 16 h2.5 M11.5 16 h8 M9.5 16 m-2 0 a2 2 0 1 0 4 0 a2 2 0 1 0 -4 0")
        }
    }

    val PlaylistAdd: ImageVector by lazy {
        build("PlaylistAdd", 24.0f, 24.0f) {
        ps(this, "M4 6.5 h12 M4 11 h12 M4 15.5 h7 M16.8 12.5 v6.4 M13.6 15.7 h6.4")
        }
    }

    val Radio: ImageVector by lazy {
        build("Radio", 24.0f, 24.0f) {
        ps(this, "M12 12 m-1.8 0 a1.8 1.8 0 1 0 3.6 0 a1.8 1.8 0 1 0 -3.6 0 M8.2 8.2 a5.4 5.4 0 0 0 0 7.6 M15.8 8.2 a5.4 5.4 0 0 1 0 7.6 M5.5 5.5 a9.2 9.2 0 0 0 0 13 M18.5 5.5 a9.2 9.2 0 0 1 0 13", 1.8f)
        }
    }

    val Replay: ImageVector by lazy {
        build("Replay", 24.0f, 24.0f) {
        ps(this, "M19.2 12 a7.2 7.2 0 1 1 -2.1-5.1 M17.5 3.4 v3.8 h-3.8")
        }
    }

    val Check: ImageVector by lazy {
        build("Check", 24.0f, 24.0f) {
        ps(this, "M5 12.8 L10 17.5 L19 7", 2.2f)
        }
    }

    val Done: ImageVector by lazy {
        build("Done", 24.0f, 24.0f) {
        ps(this, "M5 12.8 L10 17.5 L19 7", 2.2f)
        }
    }

    val Info: ImageVector by lazy {
        build("Info", 24.0f, 24.0f) {
        ps(this, "M12 21 a9 9 0 1 1 0-18 a9 9 0 0 1 0 18 M12 10.8 V16 M12 7.4 v0.2")
        }
    }

    val Warning: ImageVector by lazy {
        build("Warning", 24.0f, 24.0f) {
        ps(this, "M12 4.8 L20.3 18.6 A1.4 1.4 0 0 1 19.1 20.7 H4.9 A1.4 1.4 0 0 1 3.7 18.6 Z M12 10.2 v4 M12 16.8 v0.2")
        }
    }

    val Refresh: ImageVector by lazy {
        build("Refresh", 24.0f, 24.0f) {
        ps(this, "M19.4 12 a7.4 7.4 0 1 1 -1.8-4.8 M17.9 3.6 v3.6 h-3.6")
        }
    }

    val MusicNote: ImageVector by lazy {
        build("MusicNote", 24.0f, 24.0f) {
        ps(this, "M9 17.9 m-2.7 0 a2.7 2.7 0 1 0 5.4 0 a2.7 2.7 0 1 0 -5.4 0 M11.7 17.9 V6 L19 4 V14 M19 14 m-2.4 0 a2.4 2.4 0 1 0 4.8 0 a2.4 2.4 0 1 0 -4.8 0 M19 14 V4")
        }
    }

    val Palette: ImageVector by lazy {
        build("Palette", 24.0f, 24.0f) {
        ps(this, "M12 3.6 a8.4 8.4 0 1 0 0 16.8 c1.3 0 2-0.8 2-1.9 c0-0.9 -0.7-1.5 -0.7-2.3 c0-1.1 0.9-1.9 2-1.9 h2.1 a3.6 3.6 0 0 0 3.6-3.6 C21 6.6 16.9 3.6 12 3.6")
        p(this, "M8.3 10.2 m-1.2 0 a1.2 1.2 0 1 0 2.4 0 a1.2 1.2 0 1 0 -2.4 0 M12.2 7.3 m-1.2 0 a1.2 1.2 0 1 0 2.4 0 a1.2 1.2 0 1 0 -2.4 0 M16.1 10.2 m-1.2 0 a1.2 1.2 0 1 0 2.4 0 a1.2 1.2 0 1 0 -2.4 0")
        }
    }

    val Speed: ImageVector by lazy {
        build("Speed", 24.0f, 24.0f) {
        ps(this, "M5.5 17.5 a7 7 0 1 1 13 0 M12 14 L15.3 10.3 M12 14.2 m-1.3 0 a1.3 1.3 0 1 0 2.6 0 a1.3 1.3 0 1 0 -2.6 0")
        }
    }

    val FastForward: ImageVector by lazy {
        build("FastForward", 24.0f, 24.0f) {
        p(this, "M4.8 6.9 C4.8 5.9 5.9 5.3 6.8 5.9 L12.4 10.4 C13.3 11 13.3 12.4 12.4 13 L6.8 17.5 C5.9 18.1 4.8 17.5 4.8 16.5 Z")
        p(this, "M12.2 6.9 C12.2 5.9 13.3 5.3 14.2 5.9 L19.8 10.4 C20.7 11 20.7 12.4 19.8 13 L14.2 17.5 C13.3 18.1 12.2 17.5 12.2 16.5 Z")
        }
    }

    val FastRewind: ImageVector by lazy {
        build("FastRewind", 24.0f, 24.0f) {
        p(this, "M19.2 6.9 C19.2 5.9 18.1 5.3 17.2 5.9 L11.6 10.4 C10.7 11 10.7 12.4 11.6 13 L17.2 17.5 C18.1 18.1 19.2 17.5 19.2 16.5 Z")
        p(this, "M11.8 6.9 C11.8 5.9 10.7 5.3 9.8 5.9 L4.2 10.4 C3.3 11 3.3 12.4 4.2 13 L9.8 17.5 C10.7 18.1 11.8 17.5 11.8 16.5 Z")
        }
    }

    val Moon: ImageVector by lazy {
        build("Moon", 24.0f, 24.0f) {
        ps(this, "M20 13.4 A8.2 8.2 0 0 1 10.6 4 a0.9 0.9 0 0 0 -1.1 -1.1 A9.2 9.2 0 1 0 21.1 14.5 a0.9 0.9 0 0 0 -1.1 -1.1 Z", 1.8f)
        }
    }

    val Lyrics: ImageVector by lazy {
        build("Lyrics", 24.0f, 24.0f) {
        ps(this, "M5.2 5 h13.6 a1.8 1.8 0 0 1 1.8 1.8 v7.6 a1.8 1.8 0 0 1 -1.8 1.8 H10.6 L6.4 19.8 v-3.6 H5.2 a1.8 1.8 0 0 1 -1.8-1.8 V6.8 a1.8 1.8 0 0 1 1.8-1.8 Z M10.6 12.6 m-1.4 0 a1.4 1.4 0 1 0 2.8 0 a1.4 1.4 0 1 0 -2.8 0 M12 12.4 V8.4 l3-0.7 V10.5", 1.7f)
        }
    }
}
