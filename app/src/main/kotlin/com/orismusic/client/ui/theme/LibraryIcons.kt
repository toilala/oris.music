package com.orismusic.client.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Glyphs for the Library header and its entries, drawn like the rest of the set. */
object LibraryIcons {
    private fun draw(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { d ->
                addPath(
                    PathParser().parsePathString(d).toNodes(),
                    stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val Grid: ImageVector by lazy {
        draw("Grid",
            "M5 5 H10 V10 H5 Z", "M14 5 H19 V10 H14 Z", "M5 14 H10 V19 H5 Z", "M14 14 H19 V19 H14 Z")
    }
    val Rows: ImageVector by lazy { draw("Rows", "M5 7 H19", "M5 12 H19", "M5 17 H19") }
    val Plus: ImageVector by lazy { draw("Plus", "M12 5 V19", "M5 12 H19") }
    val Phone: ImageVector by lazy {
        draw("Phone", "M8 3.5 H16 A1.5 1.5 0 0 1 17.5 5 V19 A1.5 1.5 0 0 1 16 20.5 H8 A1.5 1.5 0 0 1 6.5 19 V5 A1.5 1.5 0 0 1 8 3.5 Z", "M11 17.5 H13")
    }
    val Import: ImageVector by lazy { draw("Import", "M12 4 V15", "M7.5 10.5 L12 15 L16.5 10.5", "M5 19 H19") }
}
