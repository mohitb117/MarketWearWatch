package com.marketwear.shared.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BipolarGaugeMathTest {
    @Test
    fun spotClampNeutral() {
        assertEquals(500, BipolarGaugeMath.clampProgressUnits(0))
    }

    @Test
    fun spotClampUpperBound() {
        assertEquals(1000, BipolarGaugeMath.clampProgressUnits(900))
    }

    @Test
    fun spotClampLowerBound() {
        assertEquals(0, BipolarGaugeMath.clampProgressUnits(-900))
    }

    @Test
    fun spotSentimentBullish() {
        assertEquals(1, BipolarGaugeMath.classifySentimentCode(25))
    }

    @Test
    fun spotSentimentBearish() {
        assertEquals(-1, BipolarGaugeMath.classifySentimentCode(-25))
    }

    @Test
    fun spotSentimentNeutralBoundary() {
        assertEquals(0, BipolarGaugeMath.classifySentimentCode(5))
        assertEquals(0, BipolarGaugeMath.classifySentimentCode(-5))
        assertEquals(1, BipolarGaugeMath.classifySentimentCode(6))
        assertEquals(-1, BipolarGaugeMath.classifySentimentCode(-6))
    }

    @Test
    fun clampProgressAlwaysInRange() {
        for (delta in -1000..1000 step 17) {
            val result = BipolarGaugeMath.clampProgressUnits(delta)
            assertTrue(result in 0..1000, "Expected $result in 0..1000 for delta=$delta")
        }
    }
}
