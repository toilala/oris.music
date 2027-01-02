package com.orismusic.client.ui.components

import androidx.compose.ui.graphics.Path

/**
 * Shapes of one liquid: capsules whose edges flow into each other, and the one outline around
 * them.
 *
 * Ported from southstar21-patches' Goo.java (GPL-3.0, the same licence this app carries), numbers
 * and trace kept: the field is a smooth union of capsules, and the outline is found by walking a
 * grid cell by cell, taking the edge between a corner inside and its neighbour outside, then
 * drawing a curve from middle to middle through what was found. That outline is what makes the
 * selected tab's mark read as a drop of liquid moving rather than as a rectangle sliding.
 */
internal class Goo {
    companion object {
        /** Three pieces, two necks of up to two stubs each, one to spare. */
        const val MAX = 8
    }

    var count = 0
        private set

    /** Per shape: centre x and y, half width and half height. */
    private val box = FloatArray(4 * MAX)

    /** Per shape: scale x and y, how far it reaches into the ones before it, and its fill. */
    private val look = FloatArray(4 * MAX)

    fun clear() {
        count = 0
    }

    /**
     * Adds a capsule (a circle when as wide as tall).
     *
     * @param reach how far it flows into the shapes added before it, px; 0 only overlaps them
     */
    fun add(
        cx: Float, cy: Float, halfWidth: Float, halfHeight: Float,
        sx: Float = 1f, sy: Float = 1f, reach: Float = 0f, fill: Float = 1f,
    ) {
        if (count >= MAX || halfWidth <= 0.5f || halfHeight <= 0.5f || sx <= 0f || sy <= 0f) return
        val i = 4 * count++
        box[i] = cx
        box[i + 1] = cy
        box[i + 2] = halfWidth
        box[i + 3] = halfHeight
        look[i] = sx
        look[i + 1] = sy
        look[i + 2] = maxOf(0f, reach)
        look[i + 3] = fill
    }

    /** From (x, y) to the edge of the whole, px: negative inside. */
    fun distance(x: Float, y: Float): Float {
        var d = 1e4f
        var n = 0
        var i = 0
        while (n < count) {
            val sx = look[i]
            val sy = look[i + 1]
            val k = look[i + 2]
            val hw = box[i + 2]
            val hh = box[i + 3]
            val r = minOf(hw, hh)
            val qx = kotlin.math.abs((x - box[i]) / sx) - hw + r
            val qy = kotlin.math.abs((y - box[i + 1]) / sy) - hh + r
            val ox = maxOf(qx, 0f)
            val oy = maxOf(qy, 0f)
            var e = if (ox == 0f) oy else if (oy == 0f) ox else kotlin.math.sqrt(ox * ox + oy * oy)
            e = (e + minOf(maxOf(qx, qy), 0f) - r) * minOf(sx, sy)
            val h = if (k > 0f) maxOf(k - kotlin.math.abs(d - e), 0f) / k else 0f
            d = minOf(d, e) - h * h * k * 0.25f
            n++
            i += 4
        }
        return d
    }

    // region bounds

    private var left = 0f
    private var top = 0f
    private var right = 0f
    private var bottom = 0f

    /** Works out the box around the whole, bulges included. False when there is nothing to draw. */
    private fun measure(): Boolean {
        left = Float.MAX_VALUE
        top = Float.MAX_VALUE
        right = -Float.MAX_VALUE
        bottom = -Float.MAX_VALUE
        var bulge = 0f
        var n = 0
        var i = 0
        while (n < count) {
            val w = box[i + 2] * look[i]
            val h = box[i + 3] * look[i + 1]
            left = minOf(left, box[i] - w)
            right = maxOf(right, box[i] + w)
            top = minOf(top, box[i + 1] - h)
            bottom = maxOf(bottom, box[i + 1] + h)
            // Two edges meeting swell by at most a quarter of the reach.
            bulge += look[i + 2] * 0.25f
            n++
            i += 4
        }
        left -= bulge
        top -= bulge
        right += bulge
        bottom += bulge
        return count > 0 && right > left && bottom > top
    }

    // endregion

    // region outline

    private var grid = FloatArray(0)
    /** Per grid edge the outline crosses: the crossing after it plus one, 0 for none; and where it is. */
    private var next = IntArray(0)
    private var px = FloatArray(0)
    private var py = FloatArray(0)
    private var crossed = IntArray(64)
    private var crossings = 0
    private var cols = 0
    private var rows = 0
    private var gridX = 0f
    private var gridY = 0f
    private var step = 0f

    /**
     * Traces the outline into [out].
     *
     * @param grow how far outside the edge to go, px; negative for inside
     * @param cell the grid's step, px: about 4dp follows a round end to a fraction of a pixel
     * @return the number of loops: 1 while everything is joined
     */
    fun trace(out: Path, cell: Float, grow: Float = 0f): Int {
        if (!measure() || cell <= 0f) return 0
        step = cell
        val margin = maxOf(0f, grow) + 1.5f * step
        gridX = left - margin
        gridY = top - margin
        cols = kotlin.math.ceil((right + margin - gridX) / step).toInt() + 1
        rows = kotlin.math.ceil((bottom + margin - gridY) / step).toInt() + 1
        if (cols < 2 || rows < 2 || cols.toLong() * rows > 60_000L) return 0
        val size = cols * rows
        if (grid.size < size) grid = FloatArray(size)
        if (next.size < 2 * size) {
            next = IntArray(2 * size)
            px = FloatArray(2 * size)
            py = FloatArray(2 * size)
        }
        fill(grow)
        crossings = 0
        for (j in 0 until rows - 1) {
            for (i in 0 until cols - 1) cell(i, j)
        }
        out.reset()
        var loops = 0
        for (c in 0 until crossings) {
            val start = crossed[c]
            if (next[start] == 0) continue
            if (loop(out, start)) loops++
        }
        for (c in 0 until crossings) next[crossed[c]] = 0
        return loops
    }

    /** The distance at each grid point; far from the edge only its sign matters, and that is kept. */
    private fun fill(grow: Float) {
        var j = 0
        while (j < rows) {
            val y = gridY + j * step
            val at = j * cols
            var i = 0
            while (i < cols) {
                val d = distance(gridX + i * step, y) - grow
                grid[at + i] = d
                i++
                // The edge is at least this far away: the points before it are on the same side.
                val skip = (kotlin.math.abs(d) / step).toInt() - 2
                if (skip > 0) {
                    val end = minOf(cols, i + skip)
                    java.util.Arrays.fill(grid, at + i, at + end, d)
                    i = end
                }
            }
            j++
        }
    }

    private fun across(i: Int, j: Int): Int = j * cols + i

    private fun down(i: Int, j: Int): Int = cols * rows + j * cols + i

    /** Joins the crossings of one cell, the inside always on the same hand. */
    private fun cell(i: Int, j: Int) {
        val at = j * cols + i
        val a = grid[at]
        val b = grid[at + 1]
        val c = grid[at + cols + 1]
        val d = grid[at + cols]
        val mask = (if (a < 0f) 1 else 0) or (if (b < 0f) 2 else 0) or (if (c < 0f) 4 else 0) or (if (d < 0f) 8 else 0)
        if (mask == 0 || mask == 15) return
        val top = across(i, j)
        val right = down(i + 1, j)
        val bottom = across(i, j + 1)
        val left = down(i, j)
        when (mask) {
            1 -> join(top, left)
            2 -> join(right, top)
            3 -> join(right, left)
            4 -> join(bottom, right)
            6 -> join(bottom, top)
            7 -> join(bottom, left)
            8 -> join(left, bottom)
            9 -> join(top, bottom)
            11 -> join(right, bottom)
            12 -> join(left, right)
            13 -> join(top, right)
            14 -> join(left, top)
            // Two opposite corners: joined through the middle or not, as the middle says.
            5 -> if (a + b + c + d < 0f) {
                join(top, right); join(bottom, left)
            } else {
                join(top, left); join(bottom, right)
            }
            else -> if (a + b + c + d < 0f) {
                join(right, bottom); join(left, top)
            } else {
                join(right, top); join(left, bottom)
            }
        }
    }

    private fun join(from: Int, to: Int) {
        cross(from)
        next[from] = to + 1
        if (crossings == crossed.size) crossed = crossed.copyOf(crossings * 2)
        crossed[crossings++] = from
    }

    /** Where the edge crosses the grid edge [e]. */
    private fun cross(e: Int) {
        val size = cols * rows
        val vertical = e >= size
        val at = if (vertical) e - size else e
        val i = at % cols
        val j = at / cols
        val a = grid[at]
        val b = grid[if (vertical) at + cols else at + 1]
        var t = a / (a - b)
        if (!(t >= 0f && t <= 1f)) t = 0.5f
        px[e] = gridX + (i + (if (vertical) 0f else t)) * step
        py[e] = gridY + (j + (if (vertical) t else 0f)) * step
    }

    /** Draws the loop through [start]: curves from middle to middle, bent towards each crossing. */
    private fun loop(out: Path, start: Int): Boolean {
        var e = start
        val second = next[start] - 1
        if (second < 0) return false
        out.moveTo((px[start] + px[second]) / 2f, (py[start] + py[second]) / 2f)
        do {
            var n = next[e] - 1
            next[e] = 0
            if (n < 0) break
            var after = next[n] - 1
            if (after < 0) after = if (n == start) second else start
            out.quadraticBezierTo(px[n], py[n], (px[n] + px[after]) / 2f, (py[n] + py[after]) / 2f)
            e = n
        } while (e != start)
        out.close()
        return true
    }

    // endregion
}
