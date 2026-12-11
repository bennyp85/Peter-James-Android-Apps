package com.webuilt.app

import com.webuilt.app.ui.canvas.computeBottom75GridMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GridLayoutMetricsTest {

    @Test
    fun redmiPad2Pro12InchLandscapeMeetsClinicalErgonomics() {
        // Xiaomi Redmi Pad 2 Pro: 12.1-inch 2560x1600 landscape (~249 ppi, ~1.55x density scale -> ~1651x1032 dp)
        val metrics = computeBottom75GridMetrics(
            viewportWidthDp = 1651f,
            viewportHeightDp = 1032f,
            dpiForPhysicalEstimate = 249f,
            densityScale = 1.55f
        )

        assertEquals(258f, metrics.topReservedHeightDp, 0.5f)
        assertEquals(774f, metrics.gridContainerHeightDp, 0.5f)

        // Minimum target standard: 34mm height (approx 130dp) x 44mm width
        assertTrue(
            "Cell height dp ${metrics.cellHeightDp} should exceed 130dp",
            metrics.cellHeightDp >= 130f
        )
        assertTrue(
            "Estimated cell height ${metrics.estimatedCellHeightMm}mm should be >= 34mm",
            metrics.estimatedCellHeightMm >= 34f
        )
        assertTrue(
            "Estimated cell width ${metrics.estimatedCellWidthMm}mm should be >= 44mm",
            metrics.estimatedCellWidthMm >= 44f
        )
        // Entire bottom 75% grid comfortably within ~122mm vertical reach zone
        assertTrue(
            "Estimated grid height ${metrics.estimatedGridHeightMm}mm should be <= 125mm",
            metrics.estimatedGridHeightMm <= 125f
        )
    }

    @Test
    fun scalesConsistentlyAcross10And11InchTablets() {
        val tablet10 = computeBottom75GridMetrics(
            viewportWidthDp = 1280f,
            viewportHeightDp = 800f,
            dpiForPhysicalEstimate = 224f,
            densityScale = 1.5f
        )
        val tablet11 = computeBottom75GridMetrics(
            viewportWidthDp = 1480f,
            viewportHeightDp = 920f,
            dpiForPhysicalEstimate = 240f,
            densityScale = 1.5f
        )

        assertTrue(tablet10.cellHeightDp >= 130f)
        assertTrue(tablet10.cellWidthDp > tablet10.cellHeightDp)
        assertTrue(tablet11.cellHeightDp >= 130f)
        assertTrue(tablet11.cellWidthDp > tablet11.cellHeightDp)
    }
}
