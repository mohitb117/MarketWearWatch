# Copilot Instructions — MarketWearWatch

Follow the canonical architecture guidelines in [AGENTS.md](../AGENTS.md):

1. **Single Source of Truth for Timeframes (`DAILY`, `YTD`, `ITD`)**: Use `PerformanceTimeframe`, `TimeframePerformance`, `PortfolioCumulativePerformance.forTimeframe(...)`, `PerformanceAccumulator.summarize(...)`, and `PerformanceAccumulator.buildDailyEntry(...)` in `android-wear-app/shared/src/commonMain/kotlin/com/marketwear/shared/model/PerformanceSummary.kt`. Do not duplicate timeframe math, date formatting, or raw-weight conversions in repositories, ViewModels, stores, or UI.
2. **Propagate `cumulativePerformance`**: Every `MarketUiStateBuilder.buildDashboardState(...)` call inside MVI stores/reducers must forward `cumulativePerformance`.
3. **Non-Destructive Migrations**: Never use `.fallbackToDestructiveMigration()` in `MarketDatabase`; use explicit Room `Migration` objects and `OnConflictStrategy.IGNORE` for historical backfills.
4. **Zero Arrow ASCII**: Use `PerformanceAccumulator.emojiFor(...)` (`🚀`, `🚑`, `⚖️`).
5. **Verify**: Run `./gradlew :shared:desktopTest :app:assembleDebug :mobile:assembleDebug` in `android-wear-app/`.
