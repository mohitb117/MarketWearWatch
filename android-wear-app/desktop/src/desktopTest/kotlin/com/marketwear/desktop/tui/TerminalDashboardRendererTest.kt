package com.marketwear.desktop.tui

import com.marketwear.desktop.ui.DesktopMarketViewModel
import com.marketwear.desktop.ui.DesktopSimulationScenario
import com.marketwear.shared.ui.MarketDashboardState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TerminalDashboardRendererTest {

    @Test
    fun testSparklineRendering() {
        val emptySpark = TerminalDashboardRenderer.renderSparkline(emptyList(), width = 10)
        assertEquals("          ", emptySpark)

        val flatSpark = TerminalDashboardRenderer.renderSparkline(listOf(100.0, 100.0, 100.0), width = 6)
        assertEquals("▄▄▄▄▄▄", flatSpark)

        val risingSpark = TerminalDashboardRenderer.renderSparkline(listOf(10.0, 20.0, 30.0, 40.0, 50.0), width = 5)
        assertEquals(" ▃▅▆█", risingSpark)
    }

    @Test
    fun testBipolarGaugeContainsTrackerEmojisAndZeroArrows() {
        val vm = DesktopMarketViewModel()
        val defaultState = vm.uiState.value
        val defaultSpec = defaultState.portfolioState.liveUpdateSpec

        val gaugeDefault = TerminalDashboardRenderer.renderBipolarGauge(defaultSpec, width = 60)
        assertTrue(gaugeDefault.contains("🚀") || gaugeDefault.contains("⚖️"))
        assertFalse(gaugeDefault.contains("↗") || gaugeDefault.contains("↘") || gaugeDefault.contains("↑") || gaugeDefault.contains("↓") || gaugeDefault.contains("→"))

        // Switch to BEAR_PULLBACK
        vm.onIntent(com.marketwear.desktop.ui.DesktopMarketIntent.SelectScenario(DesktopSimulationScenario.BEAR_PULLBACK))
        val bearSpec = vm.uiState.value.portfolioState.liveUpdateSpec
        val gaugeBear = TerminalDashboardRenderer.renderBipolarGauge(bearSpec, width = 60)
        assertTrue(gaugeBear.contains("🚑"), "Bearish gauge should display ambulance tracker emoji")
        assertFalse(gaugeBear.contains("↗") || gaugeBear.contains("↘") || gaugeBear.contains("↑") || gaugeBear.contains("↓") || gaugeBear.contains("→"))
    }

    @Test
    fun testRenderFullDashboard() {
        val vm = DesktopMarketViewModel()
        val uiState = vm.uiState.value
        val dashboardState = MarketDashboardState(
            portfolioState = uiState.portfolioState,
            indices = uiState.indices,
            sectors = uiState.sectors,
            latestUpdatedMillis = uiState.portfolioState.activeQuote.lastUpdated
        )

        val rendered = TerminalDashboardRenderer.renderDashboard(dashboardState, width = 80, height = 24)
        assertTrue(rendered.contains("PORTFOLIO"))
        assertTrue(rendered.contains("100.84") || rendered.contains("100.50"))
        assertTrue(rendered.contains("BIPOLAR FLUCTUATION GAUGE"))
        assertTrue(rendered.contains("MARKET BENCHMARKS"))
        assertTrue(rendered.contains("S&P 500"))
        assertFalse(rendered.contains("↗") || rendered.contains("↘") || rendered.contains("↑") || rendered.contains("↓") || rendered.contains("→"))
    }
}
