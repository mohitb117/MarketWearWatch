package com.marketwear.desktop.tui

import com.marketwear.desktop.ui.DesktopMarketIntent
import com.marketwear.desktop.ui.DesktopMarketViewModel
import com.marketwear.desktop.ui.DesktopSimulationScenario
import com.marketwear.shared.ui.HoldingSelectionPreset
import com.marketwear.shared.ui.MarketDashboardState
import com.marketwear.shared.ui.MarketIntent
import com.marketwear.shared.ui.RefreshPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

object TerminalInteractiveRunner {

    private const val BRIDGE_STATE_URL = "http://127.0.0.1:49172/state"
    private const val BRIDGE_INTENT_URL = "http://127.0.0.1:49172/intent"

    /**
     * Executes the interactive terminal runner or outputs a single frame snapshot.
     */
    fun run(args: Array<String>) {
        val isSnapshot = args.contains("--tui-snapshot") || args.contains("--smoke-test")
        val vm = DesktopMarketViewModel()

        if (isSnapshot) {
            val state = fetchBridgeOrLocalState(vm)
            val output = TerminalDashboardRenderer.renderDashboard(state, width = 80, height = 24)
            println(output)
            return
        }

        // Enter Alternate Screen Buffer and hide cursor
        print("\u001b[?1049h\u001b[?25l\u001b[H")
        System.out.flush()

        // Shutdown hook to ensure terminal restoration
        val restoreHook = Thread {
            restoreTerminal()
        }
        Runtime.getRuntime().addShutdownHook(restoreHook)

        try {
            runBlocking(Dispatchers.IO) {
                var running = true
                val input: InputStream = System.`in`

                while (running) {
                    // 1. Process keyboard inputs (non-blocking)
                    while (input.available() > 0) {
                        val ch = input.read().toChar()
                        when (ch) {
                            'q', 'Q', '\u0003' -> { // 'q' or Ctrl+C
                                running = false
                                break
                            }
                            'w', 'W' -> {
                                dispatchAction(vm, "TOGGLE_MODE", DesktopMarketIntent.Core(MarketIntent.ToggleWeightMode))
                            }
                            'r', 'R' -> {
                                dispatchAction(vm, "REFRESH", DesktopMarketIntent.Core(MarketIntent.RequestRefresh(RefreshPolicy.FORCE_CORE_QUOTES)))
                            }
                            'b', 'B' -> {
                                dispatchAction(vm, "SCENARIO_BULL", DesktopMarketIntent.SelectScenario(DesktopSimulationScenario.BULL_RALLY))
                            }
                            'p', 'P' -> {
                                dispatchAction(vm, "SCENARIO_BEAR", DesktopMarketIntent.SelectScenario(DesktopSimulationScenario.BEAR_PULLBACK))
                            }
                            'd', 'D' -> {
                                dispatchAction(vm, "SCENARIO_DEFAULT", DesktopMarketIntent.SelectScenario(DesktopSimulationScenario.DEFAULT_BASKET))
                            }
                        }
                    }

                    if (!running) break

                    // 2. Render frame
                    val state = fetchBridgeOrLocalState(vm)
                    val frame = TerminalDashboardRenderer.renderDashboard(state, width = 80, height = 24)

                    // Draw to terminal top-left without clearing to prevent flicker
                    print("\u001b[H$frame")
                    System.out.flush()

                    // 3. Sleep 250ms (~4 FPS tick for terminal responsiveness)
                    delay(250)
                }
            }
        } finally {
            runCatching { Runtime.getRuntime().removeShutdownHook(restoreHook) }
            restoreTerminal()
        }
    }

    private fun restoreTerminal() {
        print("\u001b[?1049l\u001b[?25h\u001b[0m")
        System.out.flush()
    }

    private fun dispatchAction(vm: DesktopMarketViewModel, code: String, intent: DesktopMarketIntent) {
        // Send to local bridge if running
        runCatching {
            val url = URL("$BRIDGE_INTENT_URL?code=$code")
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 300
            conn.readTimeout = 300
            conn.requestMethod = "GET"
            conn.responseCode
            conn.disconnect()
        }
        // Always apply to in-memory VM for immediate local response
        vm.onIntent(intent)
    }

    private fun fetchBridgeOrLocalState(vm: DesktopMarketViewModel): MarketDashboardState {
        val uiState = vm.uiState.value
        return MarketDashboardState(
            portfolioState = uiState.portfolioState,
            indices = uiState.indices,
            sectors = uiState.sectors,
            latestUpdatedMillis = uiState.portfolioState.activeQuote.lastUpdated
        )
    }
}
