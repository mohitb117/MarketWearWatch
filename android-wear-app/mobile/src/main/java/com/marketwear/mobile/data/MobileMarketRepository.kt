package com.marketwear.mobile.data

import com.marketwear.shared.model.DailyPerformanceEntry
import com.marketwear.shared.model.IndexQuote
import com.marketwear.shared.model.MarketRegistry
import com.marketwear.shared.model.MarketSnapshot
import com.marketwear.shared.model.PerformanceAccumulator
import com.marketwear.shared.model.PortfolioRegistry
import com.marketwear.shared.model.TickerIntradayData
import com.marketwear.shared.network.SharedMarketClient
import com.marketwear.shared.ui.MarketDashboardState
import com.marketwear.shared.ui.MarketUiStateBuilder
import com.marketwear.shared.ui.PortfolioWeightMode
import com.marketwear.shared.ui.RefreshPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Authoritative phone-side repository for market quotes and portfolio state.
 * Emits unified [MarketSnapshot] and pre-computed [MarketDashboardState] instances as a Single Source of Truth
 * for the mobile dashboard UI, live notifications, glance widget, and wear data sync.
 */
class MobileMarketRepository(
    private val client: KtorMarketClient = KtorMarketClient(),
    private val selectionStore: PortfolioSelectionStore? = null
) {
    private val initialQuotes: List<IndexQuote> =
        selectionStore?.cachedQuotes?.value?.ifEmpty { null } ?: emptyList()

    private val _quotes = MutableStateFlow<List<IndexQuote>>(initialQuotes)
    val quotes: StateFlow<List<IndexQuote>> = _quotes.asStateFlow()

    private val _snapshot = MutableStateFlow(buildSnapshot(initialQuotes))
    val snapshotFlow: StateFlow<MarketSnapshot> = _snapshot.asStateFlow()

    private val repoScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    /**
     * Single Authoritative Unified Data Flow for Android Mobile.
     * All calculations and dashboard building are performed right here at the persistence/repository layer.
     */
    val dashboardFlow: StateFlow<MarketDashboardState> = combine(
        quotes,
        selectionStore?.weightMode ?: MutableStateFlow(PortfolioWeightMode.NORMALIZED_100),
        selectionStore?.disabledHoldingIds ?: MutableStateFlow(emptySet()),
        selectionStore?.customWeights ?: MutableStateFlow(emptyMap()),
        selectionStore?.dailyPerformanceEntries ?: MutableStateFlow(emptyList())
    ) { currentQuotes, weightMode, disabledIds, customWeights, performanceEntries ->
        val cumulative = PerformanceAccumulator.summarize(
            entries = performanceEntries,
            currentYear = currentNyYear()
        )
        MarketUiStateBuilder.buildDashboardState(
            quotes = currentQuotes.ifEmpty { MarketRegistry.getFallbackQuotes() },
            weightMode = weightMode,
            disabledHoldingIds = disabledIds,
            customWeights = customWeights,
            cumulativePerformance = cumulative
        )
    }.stateIn(
        scope = repoScope,
        started = SharingStarted.Eagerly,
        initialValue = MarketUiStateBuilder.buildDashboardState(
            quotes = initialQuotes.ifEmpty { MarketRegistry.getFallbackQuotes() },
            weightMode = selectionStore?.weightMode?.value ?: PortfolioWeightMode.NORMALIZED_100,
            disabledHoldingIds = selectionStore?.disabledHoldingIds?.value ?: emptySet(),
            customWeights = selectionStore?.customWeights?.value ?: emptyMap(),
            cumulativePerformance = PerformanceAccumulator.summarize(
                entries = selectionStore?.dailyPerformanceEntries?.value ?: emptyList(),
                currentYear = currentNyYear()
            )
        )
    )

    companion object {
        @Volatile
        private var INSTANCE: MobileMarketRepository? = null

        fun getInstance(selectionStore: PortfolioSelectionStore? = null): MobileMarketRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: MobileMarketRepository(selectionStore = selectionStore).also { INSTANCE = it }
            }
        }
    }

    private fun buildSnapshot(
        quotes: List<IndexQuote>,
        intraday: Map<String, TickerIntradayData> = client.getCachedPortfolioTickerData(),
        disabledIds: Set<String> = selectionStore?.disabledHoldingIds?.value ?: emptySet(),
        customWeights: Map<String, Double> = selectionStore?.customWeights?.value ?: emptyMap(),
        weightMode: PortfolioWeightMode = selectionStore?.weightMode?.value ?: PortfolioWeightMode.NORMALIZED_100
    ): MarketSnapshot {
        val latestTs = quotes.maxOfOrNull { it.lastUpdated } ?: System.currentTimeMillis()
        return MarketSnapshot(
            quotes = quotes,
            timestampMillis = latestTs,
            disabledHoldingIds = disabledIds,
            customWeights = customWeights,
            weightMode = weightMode,
            tickerIntradayData = intraday
        )
    }

    /**
     * Atomically commits quotes into the single source of truth, persisting to
     * [PortfolioSelectionStore] and updating [snapshotFlow].
     */
    fun commitQuotes(
        quotes: List<IndexQuote>,
        intradayData: Map<String, TickerIntradayData> = emptyMap()
    ) {
        if (quotes.isEmpty()) return
        _quotes.value = quotes
        selectionStore?.saveCachedQuotes(quotes)
        quotes.firstOrNull { it.symbol == PortfolioRegistry.PORTFOLIO_SYMBOL }?.let { portfolioQuote ->
            val store = selectionStore
            if (store != null) {
                val activeRawWeight = PortfolioRegistry.rawWeightPercentFor(
                    store.disabledHoldingIds.value,
                    store.customWeights.value
                ).let { if (it > 0.0) it else PortfolioRegistry.TOTAL_RAW_WEIGHT_PERCENT }
                val unnormalized = PortfolioRegistry.toUnnormalizedQuote(portfolioQuote, rawWeightSum = activeRawWeight)
                val ts = if (portfolioQuote.lastUpdated > 0L) portfolioQuote.lastUpdated else System.currentTimeMillis()
                store.recordDailyPerformance(
                    DailyPerformanceEntry(
                        dateIso = formatNyDateIso(ts),
                        normalizedPercentChange = portfolioQuote.percentChange,
                        rawPercentChange = unnormalized.percentChange,
                        normalizedScore = portfolioQuote.price,
                        rawScore = unnormalized.price,
                        lastUpdatedMillis = ts
                    )
                )
            }
        }
        _snapshot.value = buildSnapshot(
            quotes = quotes,
            intraday = intradayData.ifEmpty { client.getCachedPortfolioTickerData() }
        )
    }

    private fun currentNyYear(): Int {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("America/New_York"))
        return cal.get(Calendar.YEAR)
    }

    private fun formatNyDateIso(epochMillis: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("America/New_York"))
        cal.timeInMillis = epochMillis
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    /**
     * Fetches fresh quotes from Yahoo Finance for Portfolio Score, major indices, and all 11 sectors.
     * Throws on total network failure so workers and callers are aware of failures
     * and NEVER syncs dummy/fake quotes to the watch.
     */
    suspend fun fetchAllQuotes(
        policy: RefreshPolicy = RefreshPolicy.CACHE_FIRST,
        disabledHoldingIds: Set<String> = selectionStore?.disabledHoldingIds?.value ?: emptySet(),
        customWeights: Map<String, Double> = selectionStore?.customWeights?.value ?: emptyMap()
    ): List<IndexQuote> = withContext(Dispatchers.IO) {
        val results = client.fetchAllQuotes(
            policy = policy,
            disabledHoldingIds = disabledHoldingIds,
            customWeights = customWeights
        )
        if (results.isEmpty()) {
            throw RuntimeException("Failed to fetch market quotes: empty result set")
        }
        val intraday = client.getCachedPortfolioTickerData()
        commitQuotes(results, intraday)
        backfillHistoricalPerformanceIfNeeded(disabledHoldingIds, customWeights)
        results
    }

    private suspend fun backfillHistoricalPerformanceIfNeeded(
        disabledHoldingIds: Set<String>,
        customWeights: Map<String, Double>
    ) {
        val store = selectionStore ?: return
        if (store.dailyPerformanceEntries.value.size >= 5) return
        try {
            val history = SharedMarketClient().fetchDailyPerformanceHistory(
                range = "ytd",
                disabledHoldingIds = disabledHoldingIds,
                customWeights = customWeights
            )
            if (history.isNotEmpty()) {
                store.insertMissingDailyPerformance(history)
            }
        } catch (_: Exception) {
            // Non-fatal: live daily tracking continues unaffected
        }
    }

    fun getCachedPortfolioTickerData(): Map<String, TickerIntradayData> =
        client.getCachedPortfolioTickerData()

    /**
     * Instantaneous offline recalculation of the Portfolio Score when toggled holdings or custom weights change.
     */
    fun recomputePortfolioForSelection(
        disabledHoldingIds: Set<String>,
        customWeights: Map<String, Double> = emptyMap()
    ): List<IndexQuote> {
        val current = _quotes.value.ifEmpty {
            selectionStore?.cachedQuotes?.value?.ifEmpty { null } ?: MarketRegistry.getFallbackQuotes()
        }
        val recomputed = client.recomputePortfolioQuote(disabledHoldingIds, customWeights) ?: return current
        val updated = listOf(recomputed) + current.filter { it.symbol != PortfolioRegistry.PORTFOLIO_SYMBOL }
        commitQuotes(updated)
        return updated
    }
}
