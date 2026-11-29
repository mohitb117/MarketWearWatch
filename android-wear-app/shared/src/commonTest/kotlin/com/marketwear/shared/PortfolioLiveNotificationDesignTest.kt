package com.marketwear.shared

import com.marketwear.shared.ui.PortfolioLiveNotificationDesign
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PortfolioLiveNotificationDesignTest {

    @Test
    fun testBipolarProgressCalculation() {
        assertEquals(500, PortfolioLiveNotificationDesign.calculateProgress(0.0))
        assertEquals(550, PortfolioLiveNotificationDesign.calculateProgress(5.0))
        assertEquals(450, PortfolioLiveNotificationDesign.calculateProgress(-5.0))
        assertEquals(600, PortfolioLiveNotificationDesign.calculateProgress(10.0))
        assertEquals(400, PortfolioLiveNotificationDesign.calculateProgress(-10.0))
    }

    @Test
    fun testColorAndEmojiResolution() {
        assertEquals(PortfolioLiveNotificationDesign.COLOR_GAIN_GREEN, PortfolioLiveNotificationDesign.resolveColor(1.93))
        assertEquals("🚀", PortfolioLiveNotificationDesign.resolveTrackerEmoji(1.93))

        assertEquals(PortfolioLiveNotificationDesign.COLOR_LOSS_RED, PortfolioLiveNotificationDesign.resolveColor(-2.45))
        assertEquals("🚑", PortfolioLiveNotificationDesign.resolveTrackerEmoji(-2.45))

        assertEquals(PortfolioLiveNotificationDesign.COLOR_FLAT_SILVER, PortfolioLiveNotificationDesign.resolveColor(0.0))
        assertEquals("⚖️", PortfolioLiveNotificationDesign.resolveTrackerEmoji(0.0))
    }

    @Test
    fun testSegmentGenerationIncludesMidpointCheckpoint() {
        val gainSegments = PortfolioLiveNotificationDesign.buildSegments(550, PortfolioLiveNotificationDesign.COLOR_GAIN_GREEN)
        assertTrue(gainSegments.isNotEmpty())
        // Midpoint 0.50f must exist as a boundary
        assertTrue(gainSegments.any { kotlin.math.abs(it.startRatio - 0.50f) < 0.01f || kotlin.math.abs(it.endRatio - 0.50f) < 0.01f })

        val lossSegments = PortfolioLiveNotificationDesign.buildSegments(450, PortfolioLiveNotificationDesign.COLOR_LOSS_RED)
        assertTrue(lossSegments.isNotEmpty())
        assertTrue(lossSegments.any { kotlin.math.abs(it.startRatio - 0.50f) < 0.01f || kotlin.math.abs(it.endRatio - 0.50f) < 0.01f })
    }
}
