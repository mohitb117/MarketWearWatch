# Agent Guidance — MarketWearWatch

Follow these architectural rules whenever editing portfolio tracking, performance calculations, persistence, or UI across Android, Wear OS, Desktop, and Web.

## 1. Single Source of Truth for Timeframe Performance (`DAILY`, `YTD`, `ITD`)
- **All** timeframe calculations (`DAILY`, `YTD`, `ITD`) live exclusively in:
  - `android-wear-app/shared/src/commonMain/kotlin/com/marketwear/shared/model/PerformanceSummary.kt`
- Always reuse:
  - `PerformanceTimeframe` (`DAILY`, `YTD`, `ITD`)
  - `TimeframePerformance` (`percent(useRaw)`, `formattedPercent(useRaw)`, `emoji(useRaw)`)
  - `PortfolioCumulativePerformance.forTimeframe(timeframe)`
  - `PerformanceAccumulator.summarize(entries)`
  - `PerformanceAccumulator.buildDailyEntry(...)`
  - `PerformanceAccumulator.epochSecondsToIsoDate(epochSeconds)`
- **Do NOT duplicate** date formatting (`Calendar`, `SimpleDateFormat`), year-prefix filtering, raw-weight conversion, or cumulative summing in repositories (`MarketRepository`, `MobileMarketRepository`), ViewModels, MVI stores, or Compose UI.
- **Propagate through MVI state**: whenever calling `MarketUiStateBuilder.buildDashboardState(...)` inside a store/reducer (`MarketStore`, `MobileMarketStore`, etc.), always pass `cumulativePerformance` so it is never silently reset to empty.

## 2. Non-Destructive Database & Persistence Migrations
- **Never** add `.fallbackToDestructiveMigration()` to `MarketDatabase`.
- Every Room schema change must include an explicit `Migration(oldVersion, newVersion)` using non-destructive SQL (`CREATE TABLE IF NOT EXISTS`, `ALTER TABLE`, etc.) so `index_quotes` and `daily_performance` rows are preserved across upgrades.
- Historical backfills (e.g., `SharedMarketClient.fetchDailyPerformanceHistory`) must insert with `OnConflictStrategy.IGNORE` (`insertMissing` / `insertMissingDailyPerformance`) so live-recorded days are never overwritten.

## 3. UI & Cross-Surface Conventions
- **Zero arrow ASCII** (`↗`, `↘`, `→`, `↑`, `↓`). Always use dynamic tracker emojis via `PerformanceAccumulator.emojiFor(...)` (`🚀`, `🚑`, `⚖️`).
- Keep Composables pure: consume `TimeframePerformance` helpers (`formattedPercent(useRaw)`, `emoji(useRaw)`) rather than inline branching or arithmetic.
- Always surface both `YTD` and `ITD` on portfolio cards, gracefully falling back to the active daily quote when `daily_performance` has not yet recorded its first row.

## 4. Verification Before Finishing
- From `android-wear-app/`, run:
  ```bash
  ./gradlew :shared:desktopTest :app:assembleDebug :mobile:assembleDebug
  ```
- When modifying `PerformanceSummary.kt`, add or update unit tests in `android-wear-app/shared/src/commonTest/kotlin/com/marketwear/shared/PerformanceAccumulatorTest.kt`.
