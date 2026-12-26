package com.marketwear.shared

import com.marketwear.shared.model.DailyPerformanceEntry
import com.marketwear.shared.model.PerformanceAccumulator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PerformanceAccumulatorTest {

    @Test
    fun emptyEntriesReturnsNoData() {
        val summary = PerformanceAccumulator.summarize(emptyList(), currentYear = 2026)
        assertFalse(summary.hasData)
        assertEquals(0, summary.daysTracked)
        assertEquals(0, summary.ytdDaysTracked)
        assertNull(summary.trackingStartDateIso)
        assertEquals(0.0, summary.inceptionNormalizedPercent, 0.0001)
        assertEquals(0.0, summary.ytdNormalizedPercent, 0.0001)
    }

    @Test
    fun summarizesInceptionAndYtdSeparatelyAcrossYears() {
        val entries = listOf(
            DailyPerformanceEntry("2025-12-30", normalizedPercentChange = 1.25, rawPercentChange = 0.74, lastUpdatedMillis = 100L),
            DailyPerformanceEntry("2025-12-31", normalizedPercentChange = -0.50, rawPercentChange = -0.30, lastUpdatedMillis = 200L),
            DailyPerformanceEntry("2026-01-02", normalizedPercentChange = 0.80, rawPercentChange = 0.48, lastUpdatedMillis = 300L),
            DailyPerformanceEntry("2026-01-03", normalizedPercentChange = -0.20, rawPercentChange = -0.12, lastUpdatedMillis = 400L)
        )

        val summary = PerformanceAccumulator.summarize(entries, currentYear = 2026)
        assertTrue(summary.hasData)
        assertEquals("2025-12-30", summary.trackingStartDateIso)
        assertEquals(4, summary.daysTracked)
        assertEquals(2, summary.ytdDaysTracked)

        assertEquals(1.35, summary.inceptionNormalizedPercent, 0.0001)
        assertEquals(0.80, summary.inceptionRawPercent, 0.0001)
        assertEquals(0.60, summary.ytdNormalizedPercent, 0.0001)
        assertEquals(0.36, summary.ytdRawPercent, 0.0001)

        assertEquals("+1.35%", summary.formattedInceptionNormalizedPercent())
        assertEquals("+0.60%", summary.formattedYtdNormalizedPercent())
        assertEquals("🚀", summary.inceptionEmoji())
        assertEquals("🚀", summary.ytdEmoji())
    }

    @Test
    fun deduplicatesSameDayKeepingLatestUpdate() {
        val entries = listOf(
            DailyPerformanceEntry("2026-12-26", normalizedPercentChange = 0.50, rawPercentChange = 0.30, lastUpdatedMillis = 1000L),
            DailyPerformanceEntry("2026-12-26", normalizedPercentChange = -0.40, rawPercentChange = -0.24, lastUpdatedMillis = 2000L),
            DailyPerformanceEntry("2026-12-26", normalizedPercentChange = 0.20, rawPercentChange = 0.12, lastUpdatedMillis = 1500L)
        )

        val summary = PerformanceAccumulator.summarize(entries, currentYear = 2026)
        assertEquals(1, summary.daysTracked)
        assertEquals(1, summary.ytdDaysTracked)
        assertEquals(-0.40, summary.inceptionNormalizedPercent, 0.0001)
        assertEquals(-0.24, summary.inceptionRawPercent, 0.0001)
        assertEquals("-0.40%", summary.formattedInceptionNormalizedPercent())
        assertEquals("🚑", summary.inceptionEmoji())
    }

    @Test
    fun neutralEmojiAndFormatting() {
        assertEquals("⚖️", PerformanceAccumulator.emojiFor(0.0))
        assertEquals("⚖️", PerformanceAccumulator.emojiFor(0.004))
        assertEquals("0.00%", PerformanceAccumulator.formatSignedPercent(0.0))
        assertEquals("+1.20%", PerformanceAccumulator.formatSignedPercent(1.2))
        assertEquals("-1.20%", PerformanceAccumulator.formatSignedPercent(-1.2))
    }

    @Test
    fun convertsEpochSecondsToIsoDate() {
        assertEquals("1970-01-01", PerformanceAccumulator.epochSecondsToIsoDate(0L))
        assertEquals("2026-12-26", PerformanceAccumulator.epochSecondsToIsoDate(1798243200L))
    }

    @Test
    fun unifiedTimeframePipelineReturnsDailyYtdAndItd() {
        val entries = listOf(
            DailyPerformanceEntry("2025-12-31", normalizedPercentChange = 1.0, rawPercentChange = 0.6, lastUpdatedMillis = 100L),
            DailyPerformanceEntry("2026-01-05", normalizedPercentChange = 2.0, rawPercentChange = 1.2, lastUpdatedMillis = 200L),
            DailyPerformanceEntry("2026-12-26", normalizedPercentChange = -0.5, rawPercentChange = -0.3, lastUpdatedMillis = 300L)
        )

        val summary = PerformanceAccumulator.summarize(entries, currentYear = 2026)
        val daily = summary.forTimeframe(com.marketwear.shared.model.PerformanceTimeframe.DAILY)
        val ytd = summary.forTimeframe(com.marketwear.shared.model.PerformanceTimeframe.YTD)
        val itd = summary.forTimeframe(com.marketwear.shared.model.PerformanceTimeframe.ITD)

        assertEquals("-0.50%", daily.formattedPercent(useRaw = false))
        assertEquals("-0.30%", daily.formattedPercent(useRaw = true))
        assertEquals("🚑", daily.emoji(useRaw = false))
        assertEquals("+1.50%", ytd.formattedPercent(useRaw = false))
        assertEquals("+0.90%", ytd.formattedPercent(useRaw = true))
        assertEquals("+2.50%", itd.formattedPercent(useRaw = false))
        assertEquals("+1.50%", itd.formattedPercent(useRaw = true))
    }
}
