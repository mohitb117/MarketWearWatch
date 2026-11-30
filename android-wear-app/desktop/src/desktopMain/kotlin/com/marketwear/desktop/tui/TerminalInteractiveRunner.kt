package com.marketwear.desktop.tui

import com.github.ajalt.mordant.input.KeyboardEvent
import com.github.ajalt.mordant.input.coroutines.receiveKeyEventsFlow
import com.github.ajalt.mordant.input.isCtrlC
import com.github.ajalt.mordant.terminal.Terminal
import com.marketwear.desktop.ui.DesktopMarketIntent
import com.marketwear.desktop.ui.DesktopMarketViewModel
import com.marketwear.desktop.ui.DesktopSimulationScenario
import com.marketwear.shared.ui.MarketDashboardState
import com.marketwear.shared.ui.MarketIntent
import com.marketwear.shared.ui.RefreshPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.net.HttpURLConnection
import java.net.URL

object TerminalInteractiveRunner {

    private const val BRIDGE_INTENT_URL = "http://127.0.0.1:49172/intent"

    /**
     * Executes the interactive terminal runner using Mordant for native raw mode and key handling.
     */
    fun run(args: Array<String>) {
        val terminal = Terminal()
        val isSnapshot = args.contains("--tui-snapshot") || args.contains("--smoke-test")
        val vm = DesktopMarketViewModel(mainContext = Dispatchers.Default)

        if (isSnapshot) {
            val state = fetchState(vm)
            val output = TerminalDashboardRenderer.renderDashboard(
                state = state,
                width = terminal.size.width.coerceAtLeast(80),
                height = 24
            )
            terminal.println(output)
            return
        }

        // Hide cursor with automatic restoration on exit
        terminal.cursor.hide(showOnExit = true)

        // Enter alternate screen buffer
        print("\u001b[?1049h\u001b[H")
        System.out.flush()

        try {
            runBlocking(Dispatchers.IO) {
                var running = true

                // 1. Launch keyboard listener via Mordant coroutines flow
                val inputJob = launch {
                    try {
                        terminal.receiveKeyEventsFlow()
                            .takeWhile { running && !it.isCtrlC }
                            .collect { event ->
                                val key = event.key
                                when {
                                    key.equals("q", ignoreCase = true) || event.isCtrlC -> {
                                        running = false
                                        cancel()
                                    }
                                    key.equals("w", ignoreCase = true) -> {
                                        dispatchAction(vm, "TOGGLE_MODE", DesktopMarketIntent.Core(MarketIntent.ToggleWeightMode))
                                    }
                                    key.equals("r", ignoreCase = true) -> {
                                        dispatchAction(vm, "REFRESH", DesktopMarketIntent.Core(MarketIntent.RequestRefresh(RefreshPolicy.FORCE_CORE_QUOTES)))
                                    }
                                    key.equals("b", ignoreCase = true) -> {
                                        dispatchAction(vm, "SCENARIO_BULL", DesktopMarketIntent.SelectScenario(DesktopSimulationScenario.BULL_RALLY))
                                    }
                                    key.equals("p", ignoreCase = true) -> {
                                        dispatchAction(vm, "SCENARIO_BEAR", DesktopMarketIntent.SelectScenario(DesktopSimulationScenario.BEAR_PULLBACK))
                                    }
                                    key.equals("d", ignoreCase = true) -> {
                                        dispatchAction(vm, "SCENARIO_DEFAULT", DesktopMarketIntent.SelectScenario(DesktopSimulationScenario.DEFAULT_BASKET))
                                    }
                                }
                            }
                    } catch (_: Exception) {}
                    running = false
                }

                // 2. Main render loop updating at ~10 FPS
                while (running) {
                    val state = fetchState(vm)
                    val frame = TerminalDashboardRenderer.renderDashboard(
                        state = state,
                        width = terminal.size.width.coerceAtLeast(80),
                        height = 24
                    )
                    print("\u001b[H$frame")
                    System.out.flush()
                    delay(100)
                }

                inputJob.cancel()
            }
        } finally {
            // Exit alternate screen buffer and restore cursor
            print("\u001b[?1049l\u001b[?25h\u001b[0m\n")
            System.out.flush()
        }
    }

    private fun dispatchAction(vm: DesktopMarketViewModel, code: String, intent: DesktopMarketIntent) {
        // 1. Immediately apply to local in-memory VM state
        vm.onIntent(intent)

        // 2. Asynchronously notify local bridge daemon so macOS Notch and Desktop Widgets stay in sync
        runCatching {
            val url = URL("$BRIDGE_INTENT_URL?code=$code")
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 150
            conn.readTimeout = 150
            conn.requestMethod = "GET"
            conn.responseCode
            conn.disconnect()
        }
    }

    private fun fetchState(vm: DesktopMarketViewModel): MarketDashboardState {
        val uiState = vm.uiState.value
        return MarketDashboardState(
            portfolioState = uiState.portfolioState,
            indices = uiState.indices,
            sectors = uiState.sectors,
            latestUpdatedMillis = uiState.portfolioState.activeQuote.lastUpdated
        )
    }
}
