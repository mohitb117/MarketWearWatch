package com.marketwear.mobile.notification

import com.marketwear.shared.model.IndexQuote
import com.marketwear.shared.model.PortfolioRegistry
import com.marketwear.shared.ui.PortfolioLiveUpdateFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class PortfolioLiveGaugeRendererTest {

    private fun portfolioQuoteWithPct(score: Double, pct: Double): IndexQuote {
        return IndexQuote(
            symbol = PortfolioRegistry.PORTFOLIO_SYMBOL,
            name = "Portfolio Score",
            price = score,
            change = score - 100.0,
            percentChange = pct,
            dayHigh = maxOf(score, 100.0),
            dayLow = minOf(score, 100.0),
            lastUpdated = 1700000000000L,
            category = "PORTFOLIO"
        )
    }

    @Test
    fun testGaugeFractionCalculation() {
        val specGain = PortfolioLiveUpdateFormatter.buildSpec(portfolioQuoteWithPct(105.0, 5.0))
        val fractionGain = PortfolioLiveGaugeRenderer.calculateProgressFraction(specGain)
        assertEquals(0.55f, fractionGain, 0.001f)

        val specLoss = PortfolioLiveUpdateFormatter.buildSpec(portfolioQuoteWithPct(95.0, -5.0))
        val fractionLoss = PortfolioLiveGaugeRenderer.calculateProgressFraction(specLoss)
        assertEquals(0.45f, fractionLoss, 0.001f)

        val specFlat = PortfolioLiveUpdateFormatter.buildSpec(portfolioQuoteWithPct(100.0, 0.0))
        val fractionFlat = PortfolioLiveGaugeRenderer.calculateProgressFraction(specFlat)
        assertEquals(0.50f, fractionFlat, 0.001f)
    }
}
