package com.marketwear.shared.model

import kotlinx.serialization.Serializable
import kotlin.math.abs

/**
 * Unified performance timeframe backed by the single `daily_performance` data pipeline.
 */
@Serializable
enum class PerformanceTimeframe(val label: String) {
    DAILY("1D"),
    YTD("YTD"),
    ITD("ITD")
}

/**
 * Computed return metrics for a single [PerformanceTimeframe].
 */
@Serializable
data class TimeframePerformance(
    val timeframe: PerformanceTimeframe,
    val normalizedPercent: Double = 0.0,
    val rawPercent: Double = 0.0,
    val startDateIso: String? = null,
    val daysTracked: Int = 0
) {
    fun percent(useRaw: Boolean): Double = if (useRaw) rawPercent else normalizedPercent
    fun formattedPercent(useRaw: Boolean): String = PerformanceAccumulator.formatSignedPercent(percent(useRaw))
    fun emoji(useRaw: Boolean): String = PerformanceAccumulator.emojiFor(percent(useRaw))
}

/**
 * Single daily tracking snapshot persisted non-destructively in Room (`daily_performance`)
 * or mobile preferences. Keyed by ISO-8601 calendar date (`YYYY-MM-DD`) so repeated intraday
 * refreshes update the same day's net move instead of double-counting.
 */
@Serializable
data class DailyPerformanceEntry(
    val dateIso: String,
    val normalizedPercentChange: Double,
    val rawPercentChange: Double,
    val normalizedScore: Double = 100.0 + normalizedPercentChange,
    val rawScore: Double = 100.0 + rawPercentChange,
    val lastUpdatedMillis: Long = 0L
)

/**
 * Unified portfolio performance summary derived from a single `daily_performance` stream
 * across [PerformanceTimeframe.DAILY], [PerformanceTimeframe.YTD], and [PerformanceTimeframe.ITD].
 */
@Serializable
data class PortfolioCumulativePerformance(
    val dailyNormalizedPercent: Double = 0.0,
    val dailyRawPercent: Double = 0.0,
    val inceptionNormalizedPercent: Double = 0.0,
    val inceptionRawPercent: Double = 0.0,
    val ytdNormalizedPercent: Double = 0.0,
    val ytdRawPercent: Double = 0.0,
    val trackingStartDateIso: String? = null,
    val latestDateIso: String? = null,
    val daysTracked: Int = 0,
    val ytdDaysTracked: Int = 0
) {
    val hasData: Boolean
        get() = daysTracked > 0

    fun forTimeframe(timeframe: PerformanceTimeframe): TimeframePerformance = when (timeframe) {
        PerformanceTimeframe.DAILY -> TimeframePerformance(
            timeframe = PerformanceTimeframe.DAILY,
            normalizedPercent = dailyNormalizedPercent,
            rawPercent = dailyRawPercent,
            startDateIso = latestDateIso,
            daysTracked = if (hasData) 1 else 0
        )
        PerformanceTimeframe.YTD -> TimeframePerformance(
            timeframe = PerformanceTimeframe.YTD,
            normalizedPercent = ytdNormalizedPercent,
            rawPercent = ytdRawPercent,
            startDateIso = trackingStartDateIso,
            daysTracked = ytdDaysTracked
        )
        PerformanceTimeframe.ITD -> TimeframePerformance(
            timeframe = PerformanceTimeframe.ITD,
            normalizedPercent = inceptionNormalizedPercent,
            rawPercent = inceptionRawPercent,
            startDateIso = trackingStartDateIso,
            daysTracked = daysTracked
        )
    }

    fun formattedInceptionNormalizedPercent(): String =
        PerformanceAccumulator.formatSignedPercent(inceptionNormalizedPercent)

    fun formattedInceptionRawPercent(): String =
        PerformanceAccumulator.formatSignedPercent(inceptionRawPercent)

    fun formattedYtdNormalizedPercent(): String =
        PerformanceAccumulator.formatSignedPercent(ytdNormalizedPercent)

    fun formattedYtdRawPercent(): String =
        PerformanceAccumulator.formatSignedPercent(ytdRawPercent)

    fun inceptionEmoji(useRaw: Boolean = false): String =
        PerformanceAccumulator.emojiFor(if (useRaw) inceptionRawPercent else inceptionNormalizedPercent)

    fun ytdEmoji(useRaw: Boolean = false): String =
        PerformanceAccumulator.emojiFor(if (useRaw) ytdRawPercent else ytdNormalizedPercent)
}

/**
 * Pure KMP single-pipeline accumulator that deduplicates intraday snapshots by `dateIso`
 * (keeping the latest update per day) and computes DAILY, YTD, and ITD metrics in one pass.
 */
object PerformanceAccumulator {
    private const val NEUTRAL_EPSILON = 0.005

    fun summarize(
        entries: List<DailyPerformanceEntry>,
        currentYear: Int? = null
    ): PortfolioCumulativePerformance {
        if (entries.isEmpty()) {
            return PortfolioCumulativePerformance()
        }

        val dedupedByDate = LinkedHashMap<String, DailyPerformanceEntry>()
        for (entry in entries) {
            val existing = dedupedByDate[entry.dateIso]
            if (existing == null || entry.lastUpdatedMillis >= existing.lastUpdatedMillis) {
                dedupedByDate[entry.dateIso] = entry
            }
        }

        val sorted = dedupedByDate.values.sortedBy { it.dateIso }
        val latest = sorted.last()
        val resolvedYear = currentYear ?: latest.dateIso.substringBefore("-").toIntOrNull() ?: 0
        val yearPrefix = "$resolvedYear-"
        val ytdEntries = sorted.filter { it.dateIso.startsWith(yearPrefix) }

        return PortfolioCumulativePerformance(
            dailyNormalizedPercent = latest.normalizedPercentChange,
            dailyRawPercent = latest.rawPercentChange,
            inceptionNormalizedPercent = sorted.sumOf { it.normalizedPercentChange },
            inceptionRawPercent = sorted.sumOf { it.rawPercentChange },
            ytdNormalizedPercent = ytdEntries.sumOf { it.normalizedPercentChange },
            ytdRawPercent = ytdEntries.sumOf { it.rawPercentChange },
            trackingStartDateIso = sorted.first().dateIso,
            latestDateIso = latest.dateIso,
            daysTracked = sorted.size,
            ytdDaysTracked = ytdEntries.size
        )
    }

    /**
     * Builds a canonical [DailyPerformanceEntry] from a normalized portfolio [IndexQuote]
     * using the active raw portfolio weight.
     */
    fun buildDailyEntry(
        normalizedQuote: IndexQuote,
        disabledHoldingIds: Set<String>,
        customWeights: Map<String, Double>,
        fallbackTimestampMillis: Long = 0L
    ): DailyPerformanceEntry {
        val activeRawWeight = PortfolioRegistry.rawWeightPercentFor(disabledHoldingIds, customWeights)
            .let { if (it > 0.0) it else PortfolioRegistry.TOTAL_RAW_WEIGHT_PERCENT }
        val unnormalized = PortfolioRegistry.toUnnormalizedQuote(normalizedQuote, rawWeightSum = activeRawWeight)
        val ts = if (normalizedQuote.lastUpdated > 0L) normalizedQuote.lastUpdated else fallbackTimestampMillis
        return DailyPerformanceEntry(
            dateIso = epochSecondsToIsoDate(ts / 1_000L),
            normalizedPercentChange = normalizedQuote.percentChange,
            rawPercentChange = unnormalized.percentChange,
            normalizedScore = normalizedQuote.price,
            rawScore = unnormalized.price,
            lastUpdatedMillis = ts
        )
    }

    fun formatSignedPercent(value: Double): String {
        val sign = if (value > 0.0) "+" else ""
        return "$sign${NumberFormatter.formatFixed(value, 2)}%"
    }

    fun emojiFor(value: Double): String = when {
        abs(value) < NEUTRAL_EPSILON -> "⚖️"
        value > 0.0 -> "🚀"
        else -> "🚑"
    }

    /**
     * Pure KMP conversion of Unix epoch seconds to ISO-8601 calendar date (`YYYY-MM-DD`, UTC)
     * using Howard Hinnant's civil-from-days algorithm.
     */
    fun epochSecondsToIsoDate(epochSeconds: Long): String {
        val z = (epochSeconds / 86_400L) + 719_468L
        val era = (if (z >= 0) z else z - 146_096L) / 146_097L
        val doe = (z - era * 146_097L).toInt()
        val yoe = (doe - doe / 1_460 + doe / 36_524 - doe / 146_096) / 365
        val y = yoe + era * 400L
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = mp + if (mp < 10) 3 else -9
        val year = y + if (m <= 2) 1L else 0L
        val ys = year.toString().padStart(4, '0')
        val ms = m.toString().padStart(2, '0')
        val ds = d.toString().padStart(2, '0')
        return "$ys-$ms-$ds"
    }
}
