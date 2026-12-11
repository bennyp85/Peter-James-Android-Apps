package com.webuilt.app.util

import androidx.compose.ui.geometry.Offset
import kotlin.math.hypot
import kotlin.math.pow

object SplineInterpolator {

    /**
     * Decimates micro-tremor points that fall within [minDistancePx] of the previous kept point,
     * preserving the start and end endpoints cleanly.
     */
    fun decimateTremorPoints(points: List<Offset>, minDistancePx: Float = 14f): List<Offset> {
        if (points.size <= 2) return points
        val kept = mutableListOf(points.first())
        for (i in 1 until points.size - 1) {
            val prev = kept.last()
            val curr = points[i]
            if (hypot(curr.x - prev.x, curr.y - prev.y) >= minDistancePx) {
                kept.add(curr)
            }
        }
        val last = points.last()
        if (kept.last() != last) {
            kept.add(last)
        }
        return kept
    }

    /**
     * Converts raw tremor-heavy touch coordinates into a smooth Centripetal Catmull-Rom spline
     * (alpha = 0.5), avoiding cusps, self-intersections, and NaN divisions on coincident points.
     */
    fun computeSpline(points: List<Offset>, subdivisions: Int = 12): List<Offset> {
        if (points.size < 3 || subdivisions <= 0) return points

        val clean = mutableListOf(points.first())
        for (i in 1 until points.size) {
            val prev = clean.last()
            val curr = points[i]
            if (hypot(curr.x - prev.x, curr.y - prev.y) > 0.001f) {
                clean.add(curr)
            }
        }
        if (clean.size < 3) return clean

        val result = mutableListOf<Offset>()
        for (i in 0 until clean.size - 1) {
            val p1 = clean[i]
            val p2 = clean[i + 1]
            // Extrapolate virtual endpoints cleanly so end tangents stay smooth
            val p0 = if (i == 0) Offset(2f * p1.x - p2.x, 2f * p1.y - p2.y) else clean[i - 1]
            val p3 = if (i + 2 >= clean.size) Offset(2f * p2.x - p1.x, 2f * p2.y - p1.y) else clean[i + 2]

            val t0 = 0f
            val t1 = t0 + knotInterval(p0, p1)
            val t2 = t1 + knotInterval(p1, p2)
            val t3 = t2 + knotInterval(p2, p3)

            for (step in 0 until subdivisions) {
                val u = step.toFloat() / subdivisions.toFloat()
                val t = t1 + u * (t2 - t1)

                val a1 = lerpOffset(p0, p1, safeRatio(t - t0, t1 - t0))
                val a2 = lerpOffset(p1, p2, safeRatio(t - t1, t2 - t1))
                val a3 = lerpOffset(p2, p3, safeRatio(t - t2, t3 - t2))

                val b1 = lerpOffset(a1, a2, safeRatio(t - t0, t2 - t0))
                val b2 = lerpOffset(a2, a3, safeRatio(t - t1, t3 - t1))

                val c = lerpOffset(b1, b2, safeRatio(t - t1, t2 - t1))
                result.add(c)
            }
        }
        result.add(clean.last())
        return result
    }

    private fun knotInterval(a: Offset, b: Offset): Float {
        val dist = hypot(b.x - a.x, b.y - a.y).coerceAtLeast(1e-3f)
        return dist.pow(0.5f) // Centripetal alpha = 0.5
    }

    private fun safeRatio(num: Float, den: Float): Float {
        if (kotlin.math.abs(den) < 1e-5f) return 0f
        return (num / den).coerceIn(0f, 1f)
    }

    private fun lerpOffset(a: Offset, b: Offset, fraction: Float): Offset {
        return Offset(
            x = a.x + (b.x - a.x) * fraction,
            y = a.y + (b.y - a.y) * fraction
        )
    }
}
