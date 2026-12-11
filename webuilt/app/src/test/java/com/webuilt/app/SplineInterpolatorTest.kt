package com.webuilt.app

import androidx.compose.ui.geometry.Offset
import com.webuilt.app.util.SplineInterpolator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplineInterpolatorTest {

    @Test
    fun returnsInputUnchangedWhenFewerThanThreePoints() {
        val twoPoints = listOf(Offset(10f, 20f), Offset(100f, 200f))
        assertEquals(twoPoints, SplineInterpolator.computeSpline(twoPoints))

        val singlePoint = listOf(Offset(42f, 84f))
        assertEquals(singlePoint, SplineInterpolator.computeSpline(singlePoint))
    }

    @Test
    fun generatesContinuousCurveWithExactEndpoints() {
        val raw = listOf(
            Offset(0f, 0f),
            Offset(120f, 80f),
            Offset(240f, 40f),
            Offset(360f, 120f)
        )
        val smoothed = SplineInterpolator.computeSpline(raw, subdivisions = 12)
        assertTrue(smoothed.size > raw.size)
        assertEquals(raw.first().x, smoothed.first().x, 0.01f)
        assertEquals(raw.first().y, smoothed.first().y, 0.01f)
        assertEquals(raw.last().x, smoothed.last().x, 0.01f)
        assertEquals(raw.last().y, smoothed.last().y, 0.01f)
        assertTrue(smoothed.all { it.x.isFinite() && it.y.isFinite() })
    }

    @Test
    fun handlesCoincidentPointsWithoutNan() {
        val rawWithDuplicates = listOf(
            Offset(50f, 50f),
            Offset(50f, 50f),
            Offset(150f, 90f),
            Offset(150f, 90f),
            Offset(280f, 140f)
        )
        val smoothed = SplineInterpolator.computeSpline(rawWithDuplicates, subdivisions = 8)
        assertTrue(smoothed.isNotEmpty())
        assertTrue(smoothed.all { it.x.isFinite() && it.y.isFinite() })
    }

    @Test
    fun decimatesHighFrequencyTremorJitter() {
        val tremorBurst = listOf(
            Offset(100f, 100f),
            Offset(102f, 101f),
            Offset(99f, 103f),
            Offset(101f, 99f),
            Offset(160f, 140f),
            Offset(162f, 141f),
            Offset(240f, 200f)
        )
        val decimated = SplineInterpolator.decimateTremorPoints(tremorBurst, minDistancePx = 14f)
        assertEquals(3, decimated.size)
        assertEquals(Offset(100f, 100f), decimated.first())
        assertEquals(Offset(160f, 140f), decimated[1])
        assertEquals(Offset(240f, 200f), decimated.last())
    }
}
