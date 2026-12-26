package com.marketwear.shared.model

import kotlinx.serialization.Serializable
import kotlin.math.abs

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
 * Cumulative portfolio gains/losses computed by summing daily ups and downs
 * across both Year-to-Date (YTD) and Since Inception (tracking to date).
 */
@Serializable
data class PortfolioCumulativePerformance(
    val inceptionNormalizedPercent: Double = 0.0,
    val inceptionRawPercent: Double = 0.0,
    val ytdNormalizedPercent: Double = 0.0,
    val ytdRawPercent: Double = 0.0,
    val trackingStartDateIso: String? = null,
    val daysTracked: Int = 0,
    val ytdDaysTracked: Int = 0
) {
    val hasData: Boolean
        get() = daysTracked > 0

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
 * Pure KMP accumulator that deduplicates intraday snapshots by `dateIso` (keeping the latest
 * update per day) and sums daily percentage changes for YTD and Since Inception.
 */
object PerformanceAccumulator {
    private const val NEUTRAL_EPSILON = 0.005

    fun summarize(
        entries: List<DailyPerformanceEntry>,
        currentYear: Int
    ): PortfolioCumulativePerformance {
        if (entries.isEmpty()) {
            return PortfolioCumulativePerformance()
        }

        // Deduplicate by calendar day, keeping the latest snapshot per dateIso
        val dedupedByDate = LinkedHashMap<String, DailyPerformanceEntry>()
        for (entry in entries) {
            val existing = dedupedByDate[entry.dateIso]
            if (existing == null || entry.lastUpdatedMillis >= existing.lastUpdatedMillis) {
                dedupedByDate[entry.dateIso] = entry
            }
        }

        val sorted = dedupedByDate.values.sortedBy { it.dateIso }
        val yearPrefix = "$currentYear-"
        val ytdEntries = sorted.filter { it.dateIso.startsWith(yearPrefix) }

        return PortfolioCumulativePerformance(
            inceptionNormalizedPercent = sorted.sumOf { it.normalizedPercentChange },
            inceptionRawPercent = sorted.sumOf { it.rawPercentChange },
            ytdNormalizedPercent = ytdEntries.sumOf { it.normalizedPercentChange },
            ytdRawPercent = ytdEntries.sumOf { it.rawPercentChange },
            trackingStartDateIso = sorted.firstOrNull()?.dateIso,
            daysTracked = sorted.size,
            ytdDaysTracked = ytdEntries.size
        )
    }

    fun formatSignedPercent(value: Double): String {
        val sign = when {
            value > 0.0 -> "+"
            else -> ""
        }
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
