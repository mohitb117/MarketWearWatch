# Dynamic Bipolar Gauge & Tracker Icon Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Refactor the mobile live notification gauge renderer and data model to implement a 50%-origin bipolar progress bar (where 100 score = 50%, -5% = 45% in red leaning left, +5% = 55% in green leaning right) and dynamic state tracker icons using `🚀` (rocket) for gains and `🚑` (ambulance) for losses.

**Architecture:** 
1. `PortfolioLiveUpdateSpec` and `PortfolioLiveUpdateFormatter` in `:shared` map portfolio score and percentage changes directly to a 50%-origin scale (`progress = 500 + round(pct * 10)`), with `trackerEmoji` set to `🚀` (positive), `🚑` (negative), or `⚖️` (flat).
2. `PortfolioLiveGaugeRenderer` in `:mobile` draws an Android Canvas bitmap with Slate 700 background track, 50% center baseline (100.0 Open), green rightward fill (`50% -> 55%`) for gains, red leftward fill (`45% <- 50%`) for losses, and elevated thumb needle displaying the tracker emoji (`🚀` or `🚑`) and tick marks at 45% (-5%), 50% (Open), and 55% (+5%).
3. `PortfolioLiveNotificationManager` binds the dynamic tracker emoji and colors to the status bar chip, RemoteViews trend badge, notification titles, and Samsung One UI 7 Ongoing Activity extras.

**Tech Stack:** Kotlin Multiplatform (KMP), Android Canvas & Paint, RemoteViews, Samsung One UI 7 Ongoing Activity SystemUI contract, Gradle, JUnit.

**Spec:** User request:
- Green for upward trend, red for downward trend
- Gauge starts at 50% for 100 score
- Negative trend leans to the left of the progress bar: -5% shows `50% - 5% = 45%` (in red)
- Positive trend: +5% shows `50% + 5% = 55%` (in green)
- Dynamic tracker icons: rocket up emoji (`🚀`) for up, ambulance tracker icon (`🚑`) for negative

## Global Constraints
- Baseline score 100.0 (0.0% change) maps to exactly 50% (500 out of 1000).
- Progress formula: `progress = (500 + round(percentChange * 10.0).toInt()).coerceIn(20, 980)`.
- Green upward color: Luminous Mint/Emerald (`#34D399` / `#22C55E`).
- Red downward color: Vibrant Coral/Red (`#FF6B6B` / `#EF4444`).
- Tracker emojis: `🚀` for positive, `🚑` for negative, `⚖️` for neutral/flat.
- RemoteViews bitmap allocation must remain below 100KB to avoid Samsung `CustomViewMemorySizeExceededException`.
- Android 16 and Samsung One UI 7 compatibility (`requestPromotedOngoing(true)`, `android.ongoingActivityNoti.progress`).

## Review Focus
1. Score 100.0 (0.0% change): Must position at exactly 50% with neutral baseline and no directional fill.
2. Moderate Loss (-5.0% change): Must position at exactly 45% (450 units), red fill spanning [45%, 50%], tracker emoji `🚑`.
3. Moderate Gain (+5.0% change): Must position at exactly 55% (550 units), green fill spanning [50%, 55%], tracker emoji `🚀`.
4. Large Swings (+15% or -15%): Progress clamped safely to track bounds without needle clipping.
5. Canvas Text Alignment: Emojis and milestone labels must render cleanly within canvas bounds without clipping across compact (44dp) and expanded (84dp) views.

---

### Task 1: Update KMP Shared Model & Formatter for 50%-Origin Bipolar Mapping and Tracker Emojis

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/marketwear/shared/ui/PortfolioLiveUpdateModel.kt`
- Test: `shared/src/commonTest/kotlin/com/marketwear/shared/PortfolioLiveUpdateFormatterTest.kt`

**Interfaces:**
- Consumes: `IndexQuote` (price, change, percentChange)
- Produces: `PortfolioLiveUpdateSpec` with `percentChange: Double`, `trackerEmoji: String`, and 50%-origin `progress: Int` (where 0% = 500, -5% = 450, +5% = 550)

- [ ] **Step 1: Write the failing tests in `PortfolioLiveUpdateFormatterTest.kt`**
Add tests asserting:
- `score100_0MapsTo50PercentAndNeutralEmoji`: score 100.0 (0.0% pct) -> `progress == 500`, `trackerEmoji == "⚖️"`.
- `negativeFivePercentMapsTo45PercentAndAmbulanceEmoji`: score 95.0 (-5.0% pct) -> `progress == 450`, `trackerEmoji == "🚑"`, red accent.
- `positiveFivePercentMapsTo55PercentAndRocketEmoji`: score 105.0 (+5.0% pct) -> `progress == 550`, `trackerEmoji == "🚀"`, green accent.
- `positiveTenPercentMapsTo60Percent`: score 110.0 (+10.0% pct) -> `progress == 600`.

- [ ] **Step 2: Run test to verify it fails**
Run: `./gradlew :shared:testDebugUnitTest --tests "com.marketwear.shared.PortfolioLiveUpdateFormatterTest"`
Expected: FAIL (unresolved reference `trackerEmoji` or progress mismatch 750 vs 550).

- [ ] **Step 3: Update `PortfolioLiveUpdateModel.kt`**
1. Add `val percentChange: Double = 0.0` and `val trackerEmoji: String = ""` to `PortfolioLiveUpdateSpec`.
2. In `PortfolioLiveUpdateFormatter.buildSpec(...)`:
   - Calculate `val trackerEmoji = when { absPct < FLAT_EPSILON_PERCENT -> "⚖️"; pct > 0.0 -> "🚀"; else -> "🚑" }`.
   - Calculate 50%-origin progress:
     ```kotlin
     val progress = when {
         absPct < FLAT_EPSILON_PERCENT -> MIDPOINT
         pct > 0.0 -> (MIDPOINT + round(pct * 10.0).toInt()).coerceIn(MIDPOINT + 1, MAX_PROGRESS)
         else -> (MIDPOINT + round(pct * 10.0).toInt()).coerceIn(0, MIDPOINT - 1)
     }
     ```
   - Update `collapsedTitle` and `expandedTitle` to embed `trackerEmoji`:
     - `collapsedTitle = "Portfolio ${activeQuote.formattedScore} · $trackerEmoji $shortCriticalText"`
     - `expandedTitle = "Portfolio Daily Score · ${activeQuote.formattedScore} $trackerEmoji (${activeQuote.formattedPercent})"`
   - Pass `percentChange = pct` and `trackerEmoji = trackerEmoji` to `PortfolioLiveUpdateSpec`.

- [ ] **Step 4: Run test to verify it passes**
Run: `./gradlew :shared:testDebugUnitTest --tests "com.marketwear.shared.PortfolioLiveUpdateFormatterTest"`
Expected: PASS.

- [ ] **Step 5: Commit**
```bash
git add shared/src/commonMain/kotlin/com/marketwear/shared/ui/PortfolioLiveUpdateModel.kt shared/src/commonTest/kotlin/com/marketwear/shared/PortfolioLiveUpdateFormatterTest.kt
git commit -m "feat(shared): implement 50%-origin bipolar progress mapping and rocket/ambulance tracker emojis"
```

---

### Task 2: Refactor `PortfolioLiveGaugeRenderer` for Bipolar Fill, Needle Tracker Emoji, and 45%/55% Milestones

**Files:**
- Modify: `mobile/src/main/java/com/marketwear/mobile/notification/PortfolioLiveGaugeRenderer.kt`
- Create: `mobile/src/test/java/com/marketwear/mobile/notification/PortfolioLiveGaugeRendererTest.kt`

**Interfaces:**
- Consumes: `spec: PortfolioLiveUpdateSpec` (with `progress`, `percentChange`, `trackerEmoji`, `trendDirection`)
- Produces: `renderGaugeBitmap(spec, width, height, isCompact): Bitmap`

- [ ] **Step 1: Write the failing unit tests in `PortfolioLiveGaugeRendererTest.kt`**
Verify:
- `renderGaugeBitmap_forPositiveFivePercent_rendersValidBitmapWithGreenFill`: Bitmap is non-null, size is 640x84, pixel at 52.5% x is green (`#34D399`).
- `renderGaugeBitmap_forNegativeFivePercent_rendersValidBitmapWithRedFill`: Bitmap is non-null, pixel at 47.5% x is red (`#FF6B6B`).
- `renderGaugeBitmap_compactMode_returnsCorrectHeight`: Height is 44px.

- [ ] **Step 2: Run test to verify it fails**
Run: `./gradlew :mobile:testDebugUnitTest --tests "com.marketwear.mobile.notification.PortfolioLiveGaugeRendererTest"`
Expected: FAIL (file or method not found).

- [ ] **Step 3: Implement new rendering logic in `PortfolioLiveGaugeRenderer.kt`**
1. Track & Background:
   - Rounded rect Slate 700 (`#334155`) with Slate 500 border (`#475569`).
2. 50% Center Baseline:
   - Crisp white vertical indicator line at `centerX = width * 0.5f`.
3. Bipolar Active Fill:
   - Calculate `currentX = width * (spec.progress.toFloat() / spec.maxProgress.toFloat()).coerceIn(0.04f, 0.96f)`.
   - If `currentX >= centerX` (gain):
     - Draw green fill (`#34D399`) from `centerX` rightward to `currentX`.
   - Else (loss):
     - Draw red fill (`#FF6B6B`) from `currentX` rightward to `centerX` (leaning to the left of the progress bar!).
4. Tick Marks:
   - 45% mark (`width * 0.45f` representing -5%): tick mark.
   - 55% mark (`width * 0.55f` representing +5%): tick mark.
5. Dynamic Needle Thumb with Tracker Emoji:
   - Draw elevated circle at `(currentX, thumbCenterY)` with white border and accent fill.
   - Draw `spec.trackerEmoji` (`🚀` or `🚑`) centered on or directly atop the needle thumb using `Paint` with `textSize = 20f` (expanded) or `14f` (compact).
6. Expanded Mode Milestone Labels:
   - `-5%` at 45% x (or left bound `-10%` / `-5%`).
   - `100.0 Open (50%)` at center.
   - `+5%` at 55% x (or right bound `+5%` / `+10%`).

- [ ] **Step 4: Run test to verify it passes**
Run: `./gradlew :mobile:testDebugUnitTest --tests "com.marketwear.mobile.notification.PortfolioLiveGaugeRendererTest"`
Expected: PASS.

- [ ] **Step 5: Commit**
```bash
git add mobile/src/main/java/com/marketwear/mobile/notification/PortfolioLiveGaugeRenderer.kt mobile/src/test/java/com/marketwear/mobile/notification/PortfolioLiveGaugeRendererTest.kt
git commit -m "feat(mobile): render bipolar progress fill with rocket and ambulance tracker emojis and 45%/55% milestones"
```

---

### Task 3: Update `PortfolioLiveNotificationManager` & Layouts to Bind Dynamic Tracker Emojis & Colors

**Files:**
- Modify: `mobile/src/main/java/com/marketwear/mobile/notification/PortfolioLiveNotificationManager.kt`
- Modify: `mobile/src/main/res/layout/notification_portfolio_live_collapsed.xml`
- Modify: `mobile/src/main/res/layout/notification_portfolio_live_expanded.xml`

**Interfaces:**
- Consumes: `spec: PortfolioLiveUpdateSpec`
- Produces: Ongoing live notification with updated RemoteViews trend badge, status bar chip, and Samsung One UI 7 extras

- [ ] **Step 1: Update RemoteViews layout binding in `PortfolioLiveNotificationManager.kt`**
1. In `bindViews(views, spec, isExpanded)`:
   - Set `views.setTextViewText(R.id.notification_trend_badge, "${spec.trackerEmoji} ${spec.shortCriticalText}")`.
   - Ensure the badge background drawable uses `bg_badge_gain` for positive and `bg_badge_loss` for negative.
2. In `createNotification(spec, ...)`:
   - Ensure `builder.setShortCriticalText("${spec.trackerEmoji} ${spec.shortCriticalText}")` so the status bar chip shows `🚀 +5.0%` or `🚑 -5.0%`.
   - Ensure Samsung extras pass `spec.progress` (e.g. 450 or 550) and `chipColor`.

- [ ] **Step 2: Run all mobile and shared unit tests**
Run: `./gradlew :mobile:testDebugUnitTest :shared:testDebugUnitTest`
Expected: PASS (all tests pass).

- [ ] **Step 3: Commit**
```bash
git add mobile/src/main/java/com/marketwear/mobile/notification/PortfolioLiveNotificationManager.kt mobile/src/main/res/layout/notification_portfolio_live_collapsed.xml mobile/src/main/res/layout/notification_portfolio_live_expanded.xml
git commit -m "feat(mobile): display dynamic rocket and ambulance tracker emojis in notification badge and status chip"
```

---

### Task 4: Physical Device Verification on Samsung Galaxy Z Fold6 & Pixel Watch

**Files:**
- Verification artifact: Device screenshots (`shade_bipolar_gauge.png`, `statusbar_tracker_chip.png`).

- [ ] **Step 1: Build debug APKs**
Run: `./gradlew :mobile:assembleDebug :app:assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 2: Deploy to Samsung Galaxy Z Fold6**
Run: `adb -s <phone-id> install -r mobile/build/outputs/apk/debug/mobile-debug.apk`
Launch app or trigger live notification update.

- [ ] **Step 3: Capture screenshot and inspect**
Run: `adb -s <phone-id> shell screencap -p /sdcard/shade_bipolar_gauge.png && adb -s <phone-id> pull /sdcard/shade_bipolar_gauge.png <artifacts>/shade_bipolar_gauge.png`
Verify:
1. Status bar chip displays high-contrast green with `🚀` for positive, or red with `🚑` for negative.
2. Notification shade card displays 50% baseline with 45% / 55% gauge fill and tracker emoji on needle.

- [ ] **Step 4: Deploy to Pixel Watch**
Run: `adb -s <watch-id> install -r app/build/outputs/apk/debug/app-debug.apk`
Expected: Success.

- [ ] **Step 5: Commit verification artifacts and docs**
```bash
git commit -m "docs: record physical device verification for bipolar gauge and tracker emojis"
```
