package com.marketwear.desktop.tui

import com.marketwear.shared.ui.MarketDashboardState
import com.marketwear.shared.ui.PortfolioLiveUpdateFormatter
import com.marketwear.shared.ui.PortfolioLiveUpdateSpec
import kotlin.math.abs
import kotlin.math.roundToInt

object TerminalDashboardRenderer {

    // Standard ANSI and 256-color escape sequences for universal terminal compatibility
    const val RESET = "\u001b[0m"
    const val BOLD = "\u001b[1m"
    const val DIM = "\u001b[2m"

    const val FG_GREEN = "\u001b[38;5;82m"       // Neon Green (Positive)
    const val FG_RED = "\u001b[38;5;196m"       // Neon Red (Negative)
    const val FG_CYAN = "\u001b[38;5;81m"       // Cyan Accent
    const val FG_MUTED = "\u001b[38;5;245m"     // Slate Muted
    const val FG_WHITE = "\u001b[38;5;255m"     // Crisp White
    const val FG_TRACK = "\u001b[38;5;239m"     // Visible Gray Track Line
    const val FG_TICK = "\u001b[38;5;244m"      // Milestone Tick

    private val SPARK_CHARS = charArrayOf(' ', '▂', '▃', '▄', '▅', '▆', '▇', '█')

    /**
     * Resamples or interpolates a series of doubles into a clean Unicode sparkline string.
     */
    fun renderSparkline(values: List<Double>, width: Int): String {
        if (width <= 0) return ""
        if (values.isEmpty()) return " ".repeat(width)
        if (values.size == 1) return "▄".repeat(width)

        val min = values.minOrNull() ?: 0.0
        val max = values.maxOrNull() ?: 1.0
        val span = max - min

        val resampled = if (values.size == width) {
            values
        } else {
            (0 until width).map { i ->
                val ratio = i.toDouble() / (width - 1).coerceAtLeast(1)
                val srcIdx = ratio * (values.size - 1)
                val low = srcIdx.toInt().coerceIn(0, values.size - 1)
                val high = (low + 1).coerceIn(0, values.size - 1)
                val frac = srcIdx - low
                values[low] * (1.0 - frac) + values[high] * frac
            }
        }

        val sb = StringBuilder(width)
        for (v in resampled) {
            val charIdx = if (span <= 1e-6) {
                3 // '▄'
            } else {
                val norm = ((v - min) / span).coerceIn(0.0, 1.0)
                (norm * (SPARK_CHARS.size - 1)).roundToInt()
            }
            sb.append(SPARK_CHARS[charIdx])
        }
        return sb.toString()
    }

    /**
     * Renders a 50%-origin bipolar fluctuation gauge in ANSI console characters
     * with center baseline tick, log-linear progress bar fill, and dynamic tracker emoji thumb.
     */
    fun renderBipolarGauge(spec: PortfolioLiveUpdateSpec, width: Int): String {
        val innerW = (width - 2).coerceAtLeast(20)
        val midIdx = innerW / 2
        val halfW = midIdx.coerceAtLeast(5)

        val pct = spec.percentChange
        val absPct = abs(pct)
        val halfFraction = PortfolioLiveUpdateFormatter.logLinearHalfFraction(absPct)
        val wingUnits = (halfW * halfFraction).roundToInt().coerceIn(0, halfW)

        val trackIdx = if (pct >= 0) {
            (midIdx + wingUnits).coerceIn(midIdx, innerW - 1)
        } else {
            (midIdx - wingUnits).coerceIn(0, midIdx)
        }

        val emoji = when {
            pct > 0.05 -> "🚀"
            pct < -0.05 -> "🚑"
            else -> "⚖️"
        }

        // Milestone tick positions at ±1%, ±5%, ±25%
        val tick1Frac = PortfolioLiveUpdateFormatter.logLinearHalfFraction(1.0)
        val tick5Frac = PortfolioLiveUpdateFormatter.logLinearHalfFraction(5.0)
        val tick25Frac = PortfolioLiveUpdateFormatter.logLinearHalfFraction(25.0)

        val tickIndices = setOf(
            (midIdx - halfW * tick25Frac).roundToInt(),
            (midIdx - halfW * tick5Frac).roundToInt(),
            (midIdx - halfW * tick1Frac).roundToInt(),
            (midIdx + halfW * tick1Frac).roundToInt(),
            (midIdx + halfW * tick5Frac).roundToInt(),
            (midIdx + halfW * tick25Frac).roundToInt()
        )

        val sb = StringBuilder()
        sb.append(FG_MUTED).append("[").append(RESET)

        for (i in 0 until innerW) {
            when {
                i == trackIdx -> {
                    sb.append(emoji)
                }
                trackIdx > midIdx && i in (midIdx + 1) until trackIdx -> {
                    sb.append(FG_GREEN).append("█").append(RESET)
                }
                trackIdx < midIdx && i in (trackIdx + 1) until midIdx -> {
                    sb.append(FG_RED).append("█").append(RESET)
                }
                i == midIdx -> {
                    sb.append(BOLD).append(FG_WHITE).append("|").append(RESET)
                }
                i in tickIndices -> {
                    sb.append(FG_TICK).append("┼").append(RESET)
                }
                else -> {
                    sb.append(FG_TRACK).append("─").append(RESET)
                }
            }
        }

        sb.append(FG_MUTED).append("]").append(RESET)
        return sb.toString()
    }

    /**
     * Renders a complete Obsidian Terminal dashboard matching MarketWear design specs.
     */
    fun renderDashboard(state: MarketDashboardState, width: Int = 80, height: Int = 24): String {
        val p = state.portfolioState
        val spec = p.liveUpdateSpec
        val quote = p.activeQuote
        val secQuote = p.secondaryQuote
        val isPositive = quote.percentChange >= 0
        val signalColor = if (isPositive) FG_GREEN else FG_RED
        val trackerEmoji = when {
            quote.percentChange > 0.05 -> "🚀"
            quote.percentChange < -0.05 -> "🚑"
            else -> "⚖️"
        }

        val sb = StringBuilder()

        // 1. Header Box
        val titleText = " MARKETWEAR PORTFOLIO TERMINAL "
        val liveStatus = "[LIVE: 127.0.0.1:49172]"
        val headerInnerW = (width - 4).coerceAtLeast(40)
        sb.append(FG_CYAN).append("╔").append("═".repeat(headerInnerW + 2)).append("╗").append(RESET).append("\n")
        sb.append(FG_CYAN).append("║").append(RESET)
        sb.append(BOLD).append(FG_WHITE).append(titleText).append(RESET)
        val padSpaces = (headerInnerW - titleText.length - liveStatus.length).coerceAtLeast(1)
        sb.append(" ".repeat(padSpaces))
        sb.append(FG_MUTED).append(liveStatus).append(RESET)
        sb.append(FG_CYAN).append(" ║").append(RESET).append("\n")
        sb.append(FG_CYAN).append("╚").append("═".repeat(headerInnerW + 2)).append("╝").append(RESET).append("\n\n")

        // 2. Portfolio Hero Section
        sb.append("  ").append(BOLD).append(FG_MUTED).append("PORTFOLIO SCORE").append(RESET)
        val modePad = (width - 45).coerceAtLeast(4)
        sb.append(" ".repeat(modePad))
        sb.append(FG_CYAN).append("MODE: ").append(p.weightMode).append(RESET).append("\n")

        val priceStr = String.format("%.2f", quote.price)
        val deltaSign = if (quote.change >= 0) "+" else ""
        val deltaStr = String.format("%s%.2f (%s%.2f%%)", deltaSign, quote.change, deltaSign, quote.percentChange)

        sb.append("  ").append(BOLD).append(FG_WHITE).append(priceStr).append("  ").append(signalColor)
        sb.append(trackerEmoji).append(" ").append(deltaStr).append(RESET)
        val heroPad = (width - 40 - priceStr.length - deltaStr.length).coerceAtLeast(4)
        sb.append(" ".repeat(heroPad))
        sb.append(FG_MUTED).append("Raw: ").append(String.format("%.2f", secQuote.price))
        sb.append(" (").append(String.format("%+.2f%%", secQuote.percentChange)).append(")").append(RESET).append("\n")

        sb.append("  ").append(DIM).append(FG_MUTED)
        sb.append("Range: ").append(String.format("%.2f – %.2f", quote.dayLow, quote.dayHigh))
        val rangePad = (width - 55).coerceAtLeast(4)
        sb.append(" ".repeat(rangePad))
        sb.append("Holdings: ").append(p.enabledHoldingsCount).append("/").append(p.totalHoldingsCount).append(" active")
        sb.append(RESET).append("\n\n")

        // 3. Bipolar Fluctuation Gauge Section
        sb.append("  ").append(BOLD).append(FG_MUTED).append("BIPOLAR FLUCTUATION GAUGE").append(RESET).append("\n")
        val gaugeW = (width - 6).coerceAtLeast(30)

        // Scale tick annotations (-25%   -5%   -1%   100.0   +1%   +5%   +25%)
        val scaleLabels = " -25%       -5%      -1%        100.0         +1%      +5%      +25%"
        sb.append("  ").append(DIM).append(FG_MUTED).append(scaleLabels).append(RESET).append("\n")
        sb.append("  ").append(renderBipolarGauge(spec, gaugeW)).append("\n\n")

        // 4. Intraday Sparkline
        sb.append("  ").append(BOLD).append(FG_MUTED).append("INTRADAY SPARKLINE").append(RESET).append("\n")
        val sparkW = (width - 8).coerceAtLeast(20)
        val sparkline = renderSparkline(p.primarySparkline, sparkW)
        sb.append("  ").append(signalColor).append(sparkline).append(RESET).append("\n\n")

        // 5. Market Benchmarks Table
        sb.append("  ").append(BOLD).append(FG_MUTED).append("MARKET BENCHMARKS").append(RESET).append("\n")
        sb.append("  ").append(FG_MUTED).append("┌──────────────┬──────────────┬──────────────┬──────────────┐").append(RESET).append("\n")

        val b1 = state.indices.getOrNull(0)
        val b2 = state.indices.getOrNull(1)
        val b3 = state.sectors.getOrNull(0)
        val b4 = state.sectors.getOrNull(1)

        val name1 = (b1?.name ?: "S&P 500").take(12).padEnd(12)
        val name2 = (b2?.name ?: "NASDAQ 100").take(12).padEnd(12)
        val name3 = (b3?.name ?: "TECH XLK").take(12).padEnd(12)
        val name4 = (b4?.name ?: "ENERGY XLE").take(12).padEnd(12)

        sb.append("  ").append(FG_MUTED).append("│ ").append(FG_WHITE).append(name1).append(FG_MUTED).append(" │ ")
        sb.append(FG_WHITE).append(name2).append(FG_MUTED).append(" │ ")
        sb.append(FG_WHITE).append(name3).append(FG_MUTED).append(" │ ")
        sb.append(FG_WHITE).append(name4).append(FG_MUTED).append(" │").append(RESET).append("\n")

        fun fmtPrice(p: Double?) = if (p != null) String.format("%.2f", p).take(12).padEnd(12) else "---".padEnd(12)
        fun fmtDelta(pct: Double?): String {
            if (pct == null) return "---".padEnd(12)
            val sign = if (pct >= 0) "+" else ""
            val em = when {
                pct > 0.05 -> "🚀"
                pct < -0.05 -> "🚑"
                else -> "⚖️"
            }
            val clr = if (pct >= 0) FG_GREEN else FG_RED
            return "$clr$em $sign${String.format("%.2f%%", pct)}$RESET".padEnd(12)
        }

        val p1 = fmtPrice(b1?.price)
        val p2 = fmtPrice(b2?.price)
        val p3 = fmtPrice(b3?.price)
        val p4 = fmtPrice(b4?.price)

        sb.append("  ").append(FG_MUTED).append("│ ").append(FG_MUTED).append(p1).append(FG_MUTED).append(" │ ")
        sb.append(FG_MUTED).append(p2).append(FG_MUTED).append(" │ ")
        sb.append(FG_MUTED).append(p3).append(FG_MUTED).append(" │ ")
        sb.append(FG_MUTED).append(p4).append(FG_MUTED).append(" │").append(RESET).append("\n")

        val d1 = fmtDelta(b1?.percentChange)
        val d2 = fmtDelta(b2?.percentChange)
        val d3 = fmtDelta(b3?.percentChange)
        val d4 = fmtDelta(b4?.percentChange)

        sb.append("  ").append(FG_MUTED).append("│ ").append(d1).append(FG_MUTED).append(" │ ")
        sb.append(d2).append(FG_MUTED).append(" │ ")
        sb.append(d3).append(FG_MUTED).append(" │ ")
        sb.append(d4).append(FG_MUTED).append(" │").append(RESET).append("\n")

        sb.append("  ").append(FG_MUTED).append("└──────────────┴──────────────┴──────────────┴──────────────┘").append(RESET).append("\n\n")

        // 6. Interactive Controls Footer
        sb.append("  ").append(BOLD).append(FG_CYAN).append("KEYS: ").append(RESET)
        sb.append(FG_WHITE).append("[w]").append(RESET).append(FG_MUTED).append(" Toggle Weight Mode  ").append(RESET)
        sb.append(FG_WHITE).append("[r]").append(RESET).append(FG_MUTED).append(" Refresh  ").append(RESET)
        sb.append(FG_WHITE).append("[b/p]").append(RESET).append(FG_MUTED).append(" Bull/Bear Scenarios  ").append(RESET)
        sb.append(FG_WHITE).append("[q]").append(RESET).append(FG_MUTED).append(" Quit").append(RESET)

        return sb.toString()
    }
}
