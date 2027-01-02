package com.orismusic.client.ui.components

import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

/**
 * Material 3 Expressive's shapes, each as how far it reaches from its centre at 180 even angles.
 *
 * Every shape has the same number of points, so one turns into another by moving each point
 * straight to its new distance - that is how the open tab's shape folds from a cookie into a
 * clover as the selection travels, rather than cutting between two outlines.
 *
 * The corner points of the cookie and clover shapes are those of androidx's MaterialShapes
 * (androidx.compose.material3.MaterialShapes, Copyright 2024 The Android Open Source Project,
 * Apache License 2.0), traced to outlines around the centre the way southstar21-patches traces
 * them; this is the same trace in Kotlin.
 */
internal object ExpressiveShapes {
    const val POINTS = 180

    const val CIRCLE = 0
    const val COOKIE_4 = 1
    const val COOKIE_9 = 2
    const val COOKIE_12 = 3
    const val SUNNY = 4
    const val CLOVER = 5
    const val COOKIE_7 = 6

    private val shapes = arrayOfNulls<FloatArray>(7)

    /** The shape's distance from its centre at each even angle, the furthest reach along x or y being 1. */
    fun shape(shape: Int): FloatArray = shapes[shape] ?: make(shape).also { shapes[shape] = it }

    private fun make(shape: Int): FloatArray = when (shape) {
        COOKIE_4 -> trace(round(turned(arrayOf(
            doubleArrayOf(1.237, 1.236, 0.258),
            doubleArrayOf(0.5, 0.918, 0.233),
        ), 4)))
        COOKIE_7 -> trace(round(star(7, 0.75, 0.5, -90.0)))
        COOKIE_9 -> trace(round(star(9, 0.8, 0.5, -90.0)))
        COOKIE_12 -> trace(round(star(12, 0.8, 0.5, -90.0)))
        SUNNY -> trace(round(star(8, 0.8, 0.15, 0.0)))
        CLOVER -> trace(round(mirrored(arrayOf(
            doubleArrayOf(0.5, 0.074, 0.0),
            doubleArrayOf(0.725, -0.099, 0.476),
        ), 4)))
        else -> FloatArray(POINTS) { 1f }
    }

    /**
     * Sets [path] to the shape [t] of the way from [from] to [to], turned by [degrees], inside the
     * square of [radius] around the centre at [cx], [cy].
     */
    fun path(path: Path, from: Int, to: Int, t: Float, cx: Float, cy: Float, radius: Float, degrees: Float) {
        val a = shape(from)
        val b = shape(to)
        path.rewind()
        val turn = Math.toRadians(degrees.toDouble())
        val fit = radius / reach(a, b, t, turn)
        for (i in 0 until POINTS) {
            val angle = 2 * PI * i / POINTS - PI / 2 + turn
            val r = fit * (a[i] + (b[i] - a[i]) * t)
            val x = cx + r * cos(angle).toFloat()
            val y = cy + r * sin(angle).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }

    /** How far the turned shape goes along x or y, whichever is more. */
    private fun reach(a: FloatArray, b: FloatArray, t: Float, turn: Double): Float {
        var reach = 0.0
        for (i in 0 until POINTS) {
            val angle = 2 * PI * i / POINTS - PI / 2 + turn
            val r = (a[i] + (b[i] - a[i]) * t).toDouble()
            reach = max(reach, r * max(abs(cos(angle)), abs(sin(angle))))
        }
        return reach.toFloat()
    }

    private fun star(points: Int, inner: Double, rounding: Double, startDegrees: Double): Array<DoubleArray> {
        val out = ArrayList<DoubleArray>(2 * points)
        for (i in 0 until 2 * points) {
            val r = if (i % 2 == 0) 1.0 else inner
            val a = Math.toRadians(startDegrees) + PI * i / points
            out.add(doubleArrayOf(r * cos(a), r * sin(a), rounding))
        }
        return out.toTypedArray()
    }

    private fun turned(corners: Array<DoubleArray>, times: Int): Array<DoubleArray> {
        val out = ArrayList<DoubleArray>(corners.size * times)
        for (k in 0 until times) {
            val a = 2 * PI * k / times
            for (c in corners) {
                val x = c[0] - 0.5
                val y = c[1] - 0.5
                out.add(doubleArrayOf(x * cos(a) - y * sin(a), x * sin(a) + y * cos(a), c[2]))
            }
        }
        return out.toTypedArray()
    }

    /** As [turned], every other repeat mirrored about the first corner's axis. */
    private fun mirrored(corners: Array<DoubleArray>, times: Int): Array<DoubleArray> {
        val out = ArrayList<DoubleArray>()
        val n = corners.size
        val section = PI / times
        val first = atan2(corners[0][1] - 0.5, corners[0][0] - 0.5)
        for (k in 0 until times * 2) {
            val even = k % 2 == 0
            for (j in 0 until n) {
                val i = if (even) j else n - 1 - j
                if (i == 0 && !even) continue
                val x = corners[i][0] - 0.5
                val y = corners[i][1] - 0.5
                val own = atan2(y, x)
                val r = hypot(x, y)
                val a = section * k + (if (even) own else section - own + 2 * first)
                out.add(doubleArrayOf(r * cos(a), r * sin(a), corners[i][2]))
            }
        }
        return out.toTypedArray()
    }

    /** The outline of the polygon with its corners rounded; two that don't fit an edge share it. */
    private fun round(corners: Array<DoubleArray>): Array<DoubleArray> {
        val n = corners.size
        val cut = DoubleArray(n)
        val half = DoubleArray(n)
        val fit = DoubleArray(n) { 1.0 }
        for (i in 0 until n) {
            val c = corners[i]
            val a = corners[(i + n - 1) % n]
            val b = corners[(i + 1) % n]
            val l1 = hypot(a[0] - c[0], a[1] - c[1])
            val l2 = hypot(b[0] - c[0], b[1] - c[1])
            val cosv = ((a[0] - c[0]) * (b[0] - c[0]) + (a[1] - c[1]) * (b[1] - c[1])) / (l1 * l2)
            half[i] = acos(max(-1.0, min(1.0, cosv))) / 2
            cut[i] = if (half[i] < PI / 2 - 1e-4) c[2] / tan(half[i]) else 0.0
        }
        for (i in 0 until n) {
            val j = (i + 1) % n
            val edge = hypot(corners[j][0] - corners[i][0], corners[j][1] - corners[i][1])
            val wanted = cut[i] + cut[j]
            if (wanted <= edge) continue
            fit[i] = min(fit[i], edge / wanted)
            fit[j] = min(fit[j], edge / wanted)
        }
        val steps = 12
        val out = ArrayList<DoubleArray>()
        for (i in 0 until n) {
            val c = corners[i]
            val a = corners[(i + n - 1) % n]
            val b = corners[(i + 1) % n]
            val take = cut[i] * fit[i]
            if (take < 1e-6) {
                out.add(doubleArrayOf(c[0], c[1]))
                continue
            }
            val l1 = hypot(a[0] - c[0], a[1] - c[1])
            val l2 = hypot(b[0] - c[0], b[1] - c[1])
            val ux = (a[0] - c[0]) / l1
            val uy = (a[1] - c[1]) / l1
            val vx = (b[0] - c[0]) / l2
            val vy = (b[1] - c[1]) / l2
            val radius = take * tan(half[i])
            val mid = hypot(ux + vx, uy + vy)
            val away = radius / sin(half[i])
            val ccx = c[0] + (ux + vx) / mid * away
            val ccy = c[1] + (uy + vy) / mid * away
            val start = atan2(c[1] + uy * take - ccy, c[0] + ux * take - ccx)
            val end = atan2(c[1] + vy * take - ccy, c[0] + vx * take - ccx)
            val sweep = Math.IEEEremainder(end - start, 2 * PI)
            for (k in 0..steps) {
                val t = start + sweep * k / steps
                out.add(doubleArrayOf(ccx + radius * cos(t), ccy + radius * sin(t)))
            }
        }
        return out.toTypedArray()
    }

    /** How far the outline is from the centre at each of the even angles, clockwise from the top. */
    private fun trace(outline: Array<DoubleArray>): FloatArray {
        var reach = 0.0
        for (p in outline) reach = max(reach, max(abs(p[0]), abs(p[1])))
        val out = FloatArray(POINTS)
        for (k in 0 until POINTS) {
            val a = 2 * PI * k / POINTS - PI / 2
            val dx = cos(a)
            val dy = sin(a)
            var best = 0.0
            for (i in outline.indices) {
                val p = outline[i]
                val q = outline[(i + 1) % outline.size]
                val ex = q[0] - p[0]
                val ey = q[1] - p[1]
                val cross = dx * ey - dy * ex
                if (abs(cross) < 1e-12) continue
                val along = (p[0] * ey - p[1] * ex) / cross
                val u = (p[0] * dy - p[1] * dx) / cross
                if (along > best && u >= -1e-6 && u <= 1 + 1e-6) best = along
            }
            out[k] = (best / reach).toFloat()
        }
        return out
    }
}
