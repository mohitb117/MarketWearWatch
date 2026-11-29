# Shared System Notification ProgressStyle & Dynamic Tracker Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Unify the live notification UI into a single, shared, minimal yet feature-complete native system notification using Android 16+ `Notification.ProgressStyle` and Samsung One UI 7 Ongoing Activity progress contract—with striking neon green/red colors, a 50% midpoint balance checkpoint, and dynamic tracker icons (`🚀`/`🚑`), with strictly **zero** `customContentView` (no RemoteViews).

**Architecture:** 
1. Build a shared notification design specification in `:shared` (`PortfolioLiveNotificationDesign`) that encapsulates bipolar progress calculation (50% origin for 100.0 score), striking color mapping (`#00E676` Material Green A400 for gains, `#FF1744` Material Red A400 for losses), midpoint balance checkpoint (500 / 50%), and segment boundary definitions.
2. Build `PortfolioTrackerIconFactory` in `:mobile` generating crisp 24dp thumb icons with circular container and centered dynamic emoji (`🚀`, `🚑`, `⚖️`).
3. Refactor `PortfolioLiveNotificationManager` to strictly use native `Notification.ProgressStyle` (`setProgress`, `setProgressTrackerIcon`, `setProgressPoints`, `setProgressSegments`) without setting `customContentView` or `customBigContentView`.
4. Provide Samsung One UI 7 Ongoing Activity contract extras (`android.ongoingActivityNoti.progressSegments` as `Array<Bundle>`, `progressSegments.progressColor`, `progressSegments.icon`) matching the shared specification so Samsung SystemUI renders the exact same striking progress bar and checkpoint natively.
5. Remove obsolete notification RemoteViews layout files (`notification_portfolio_live_collapsed.xml`, `notification_portfolio_live_expanded.xml`).

**Tech Stack:** Kotlin Multiplatform (`:shared`), Android Notifications SDK 36+ (`Notification.ProgressStyle`), Samsung One UI 7 SystemUI Ongoing Activity Contract, Android Graphics Icon/Bitmap.

**Spec:** User directive:
- Must NOT have any `customContentView` set (no RemoteViews).
- Eliminate the 2 distinct notification UIs (no split between ProgressStyle and custom RemoteViews).
- Shared design library for live notifications showing `progressPoints` / `progressSegments`.
- Striking green for positive (+5% -> 55% in green) and red for negative (-5% -> 45% in red).
- Gauge starts at 50% for 100 score (balance checkpoint in the middle).
- Dynamic tracker icons: `🚀` rocket for up/gain, `🚑` ambulance for down/loss.

## Global Constraints
- **NO RemoteViews:** Neither `setCustomContentView` nor `setCustomBigContentView` nor `setCustomHeadsUpContentView` may be called on the notification builder. `Notification.DecoratedCustomViewStyle` must be removed.
- **Android SDK:** Target SDK 36/37, compileSdk 36/37, minSdk 26.
- **Color Constants:**
  - Electric Neon Green: `0xFF00E676` (gain)
  - Vivid Neon Red: `0xFFFF1744` (loss)
  - Light Silver: `0xFFE2E8F0` (flat)
  - Pure White: `0xFFFFFFFF` (balance checkpoint at 50%)
  - Deep Slate Track: `0xFF334155` (background track)
- **Samsung One UI 7 Compatibility:** Must provide `android.ongoingActivityNoti.progressSegments` as `Array<Bundle>` (`[Landroid/os/Parcelable;`), `android.ongoingActivityNoti.progressSegments.progressColor`, `android.ongoingActivityNoti.progressColor`, and `android.ongoingActivityNoti.progressSegments.icon`.
- **Zero Synthetic Fake Data:** Score and quotes must be computed from actual market models.
- **Tooling:** Run adb and Gradle with `BypassSandbox: true`.

## Review Focus
1. `contentView` and `bigContentView` in `dumpsys notification` must be `null` (zero RemoteViews).
2. Android 16 `ProgressStyle` template is attached with non-null `android.progressTrackerIcon`, `android.progressPoints`, and `android.progressSegments`.
3. Samsung `OngoingSeekBarCreator` receives non-empty `mProgressSegments` array of Bundles and does NOT fall back to default blue `ProgressBar`.
4. Midpoint balance checkpoint (position 500 / 50%) is preserved across both Android 16 `progressPoints` and Samsung `progressSegments`.
5. Negative trend (-5%) correctly positions progress thumb at 45% with red color and `🚑` icon; positive trend (+5%) positions thumb at 55% with green color and `🚀` icon.

---

### Task 1: Shared Notification Design Specification (`:shared`)

**Files:**
- Create: `shared/src/commonMain/kotlin/com/marketwear/shared/ui/PortfolioLiveNotificationDesign.kt`
- Create: `shared/src/commonTest/kotlin/com/marketwear/shared/PortfolioLiveNotificationDesignTest.kt`
- Modify: `shared/src/commonMain/kotlin/com/marketwear/shared/ui/PortfolioLiveUpdateModel.kt`

**Interfaces:**
- Consumes: `IndexQuote`, `PortfolioScoreCalculator`
- Produces:
  ```kotlin
  object PortfolioLiveNotificationDesign {
      const val COLOR_GAIN_GREEN = 0xFF00E676.toInt()
      const val COLOR_LOSS_RED = 0xFFFF1744.toInt()
      const val COLOR_FLAT_SILVER = 0xFFE2E8F0.toInt()
      const val COLOR_CHECKPOINT_WHITE = 0xFFFFFFFF.toInt()
      const val COLOR_DARK_TRACK = 0xFF334155.toInt()

      const val MIDPOINT_POSITION = 500
      const val MAX_POSITION = 1000

      data class SegmentSpec(val startRatio: Float, val endRatio: Float, val length: Int, val color: Int)

      fun calculateProgress(percentChange: Double): Int
      fun resolveColor(percentChange: Double): Int
      fun resolveTrackerEmoji(percentChange: Double): String
      fun buildSegments(progress: Int, color: Int): List<SegmentSpec>
  }
  ```

- [ ] **Step 1: Write failing unit test**

```kotlin
package com.marketwear.shared

import com.marketwear.shared.ui.PortfolioLiveNotificationDesign
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PortfolioLiveNotificationDesignTest {

    @Test
    fun testBipolarProgressCalculation() {
        assertEquals(500, PortfolioLiveNotificationDesign.calculateProgress(0.0))
        assertEquals(550, PortfolioLiveNotificationDesign.calculateProgress(5.0))
        assertEquals(450, PortfolioLiveNotificationDesign.calculateProgress(-5.0))
        assertEquals(600, PortfolioLiveNotificationDesign.calculateProgress(10.0))
        assertEquals(400, PortfolioLiveNotificationDesign.calculateProgress(-10.0))
    }

    @Test
    fun testColorAndEmojiResolution() {
        assertEquals(PortfolioLiveNotificationDesign.COLOR_GAIN_GREEN, PortfolioLiveNotificationDesign.resolveColor(1.93))
        assertEquals("🚀", PortfolioLiveNotificationDesign.resolveTrackerEmoji(1.93))

        assertEquals(PortfolioLiveNotificationDesign.COLOR_LOSS_RED, PortfolioLiveNotificationDesign.resolveColor(-2.45))
        assertEquals("🚑", PortfolioLiveNotificationDesign.resolveTrackerEmoji(-2.45))

        assertEquals(PortfolioLiveNotificationDesign.COLOR_FLAT_SILVER, PortfolioLiveNotificationDesign.resolveColor(0.0))
        assertEquals("⚖️", PortfolioLiveNotificationDesign.resolveTrackerEmoji(0.0))
    }

    @Test
    fun testSegmentGenerationIncludesMidpointCheckpoint() {
        val gainSegments = PortfolioLiveNotificationDesign.buildSegments(550, PortfolioLiveNotificationDesign.COLOR_GAIN_GREEN)
        assertTrue(gainSegments.isNotEmpty())
        // Midpoint 0.50f must exist as a boundary
        assertTrue(gainSegments.any { kotlin.math.abs(it.startRatio - 0.50f) < 0.01f || kotlin.math.abs(it.endRatio - 0.50f) < 0.01f })

        val lossSegments = PortfolioLiveNotificationDesign.buildSegments(450, PortfolioLiveNotificationDesign.COLOR_LOSS_RED)
        assertTrue(lossSegments.isNotEmpty())
        assertTrue(lossSegments.any { kotlin.math.abs(it.startRatio - 0.50f) < 0.01f || kotlin.math.abs(it.endRatio - 0.50f) < 0.01f })
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :shared:test`
Expected: FAIL (unresolved reference `PortfolioLiveNotificationDesign`).

- [ ] **Step 3: Implement `PortfolioLiveNotificationDesign.kt` in `:shared`**

Implement `PortfolioLiveNotificationDesign`:
- `calculateProgress(pct)`: `(500 + kotlin.math.round(pct * 10).toInt()).coerceIn(0, 1000)`
- `resolveColor(pct)`: Green `#00E676` for `pct > 0.05`, Red `#FF1744` for `pct < -0.05`, else Silver `#E2E8F0`.
- `resolveTrackerEmoji(pct)`: `"🚀"` for `pct > 0.05`, `"🚑"` for `pct < -0.05`, else `"⚖️"`.
- `buildSegments(progress, color)`:
  - If `progress >= 500`:
    - Segment 0: 0.0f..0.50f, length 500, `COLOR_DARK_TRACK`
    - Segment 1: 0.50f..(progress/1000f), length `(progress - 500)`, `color`
    - Segment 2 (if progress < 1000): (progress/1000f)..1.0f, length `(1000 - progress)`, `COLOR_DARK_TRACK`
  - If `progress < 500`:
    - Segment 0 (if progress > 0): 0.0f..(progress/1000f), length `progress`, `COLOR_DARK_TRACK`
    - Segment 1: (progress/1000f)..0.50f, length `(500 - progress)`, `color`
    - Segment 2: 0.50f..1.0f, length 500, `COLOR_DARK_TRACK`

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :shared:test`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add shared/src/commonMain/kotlin/com/marketwear/shared/ui/PortfolioLiveNotificationDesign.kt shared/src/commonTest/kotlin/com/marketwear/shared/PortfolioLiveNotificationDesignTest.kt
git commit -m "feat: add shared PortfolioLiveNotificationDesign specification"
```

---

### Task 2: Tracker Icon Factory in `:mobile`

**Files:**
- Create: `mobile/src/main/java/com/marketwear/mobile/notification/PortfolioTrackerIconFactory.kt`
- Create: `mobile/src/test/java/com/marketwear/mobile/notification/PortfolioTrackerIconFactoryTest.kt`

**Interfaces:**
- Consumes: `emoji: String`, `color: Int`
- Produces: `PortfolioTrackerIconFactory.createTrackerIcon(emoji: String, color: Int): Icon`

- [ ] **Step 1: Write unit test**

```kotlin
package com.marketwear.mobile.notification

import android.graphics.Color
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PortfolioTrackerIconFactoryTest {

    @Test
    fun testCreateTrackerIconReturnsValidIcon() {
        val rocketIcon = PortfolioTrackerIconFactory.createTrackerIcon("🚀", Color.parseColor("#00E676"))
        assertNotNull(rocketIcon)

        val ambulanceIcon = PortfolioTrackerIconFactory.createTrackerIcon("🚑", Color.parseColor("#FF1744"))
        assertNotNull(ambulanceIcon)

        val flatIcon = PortfolioTrackerIconFactory.createTrackerIcon("⚖️", Color.parseColor("#E2E8F0"))
        assertNotNull(flatIcon)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :mobile:testDebugUnitTest --tests "com.marketwear.mobile.notification.PortfolioTrackerIconFactoryTest"`
Expected: FAIL (unresolved reference `PortfolioTrackerIconFactory`).

- [ ] **Step 3: Implement `PortfolioTrackerIconFactory.kt`**

Create `PortfolioTrackerIconFactory`:
- Creates a 96x96 ARGB_8888 Bitmap.
- Fills circular background with `color` and white outline ring (stroke 5f).
- Renders `emoji` centered with Paint (textSize 50f, anti-aliased).
- Returns `Icon.createWithBitmap(bitmap)`.

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :mobile:testDebugUnitTest --tests "com.marketwear.mobile.notification.PortfolioTrackerIconFactoryTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add mobile/src/main/java/com/marketwear/mobile/notification/PortfolioTrackerIconFactory.kt mobile/src/test/java/com/marketwear/mobile/notification/PortfolioTrackerIconFactoryTest.kt
git commit -m "feat: add PortfolioTrackerIconFactory for dynamic progress thumb icon"
```

---

### Task 3: Unify Notification Manager (Pure ProgressStyle, Zero RemoteViews)

**Files:**
- Modify: `mobile/src/main/java/com/marketwear/mobile/notification/PortfolioLiveNotificationManager.kt`
- Delete: `mobile/src/main/res/layout/notification_portfolio_live_collapsed.xml`
- Delete: `mobile/src/main/res/layout/notification_portfolio_live_expanded.xml`
- Modify: `mobile/src/main/java/com/marketwear/mobile/notification/PortfolioLiveGaugeRenderer.kt` (strip RemoteViews references or delete if unused)
- Create: `mobile/src/test/java/com/marketwear/mobile/notification/PortfolioLiveNotificationManagerTest.kt`

**Interfaces:**
- Consumes: `PortfolioLiveNotificationDesign`, `PortfolioTrackerIconFactory`
- Produces: `Notification` with `Notification.ProgressStyle`, Samsung Ongoing Activity extras, and zero `customContentView`.

- [ ] **Step 1: Write unit test validating zero RemoteViews and complete ProgressStyle extras**

```kotlin
package com.marketwear.mobile.notification

import android.app.Notification
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import com.marketwear.shared.model.IndexQuote
import com.marketwear.shared.model.PortfolioRegistry
import com.marketwear.shared.ui.PortfolioLiveUpdateFormatter
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.UPSIDE_DOWN_CAKE])
class PortfolioLiveNotificationManagerTest {

    private fun sampleQuote(pct: Double): IndexQuote {
        return IndexQuote(
            symbol = PortfolioRegistry.PORTFOLIO_SYMBOL,
            name = "Portfolio Score",
            price = 100.0 + pct,
            change = pct,
            percentChange = pct,
            dayHigh = 110.0,
            dayLow = 90.0,
            lastUpdated = 1700000000000L,
            category = "PORTFOLIO"
        )
    }

    @Test
    fun testNotificationHasNoCustomContentViews() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val manager = PortfolioLiveNotificationManager(context)
        val spec = PortfolioLiveUpdateFormatter.buildSpec(sampleQuote(1.93))

        val notification = manager.buildNotificationForTesting(spec)

        // Strict Requirement: MUST NOT HAVE ANY customContentView set (no RemoteViews)
        assertNull("contentView must be null", notification.contentView)
        assertNull("bigContentView must be null", notification.bigContentView)
        assertNull("headsUpContentView must be null", notification.headsUpContentView)

        // Progress extras must be populated
        val extras = notification.extras
        assertNotNull(extras)
        assertEquals(519, extras.getInt("android.progress"))
        assertEquals(1000, extras.getInt("android.progressMax"))

        // Samsung Ongoing Activity contract extras
        assertNotNull(extras.getParcelableArray("android.ongoingActivityNoti.progressSegments"))
        assertNotNull(extras.getParcelable("android.ongoingActivityNoti.progressSegments.icon"))
        assertEquals(0xFF00E676.toInt(), extras.getInt("android.ongoingActivityNoti.progressSegments.progressColor"))
        assertEquals(0xFF00E676.toInt(), extras.getInt("android.ongoingActivityNoti.progressColor"))
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :mobile:testDebugUnitTest --tests "com.marketwear.mobile.notification.PortfolioLiveNotificationManagerTest"`
Expected: FAIL.

- [ ] **Step 3: Refactor `PortfolioLiveNotificationManager.kt`**

1. Remove all RemoteViews code:
   - Delete `renderCollapsedRemoteViews()` and `renderExpandedRemoteViews()`.
   - Delete `setCustomContentView(...)` and `setCustomBigContentView(...)`.
   - Remove `Notification.DecoratedCustomViewStyle()`.
2. Implement pure `Notification.ProgressStyle` on API 36+ (`Build.VERSION.SDK_INT >= 36`):
   - `.setProgress(spec.progress)`
   - `.setProgressTrackerIcon(trackerIcon)`
   - `.setProgressPoints(listOf(Notification.ProgressStyle.Point(500).setColor(Color.WHITE)))`
   - `.setProgressSegments(...)` built from `PortfolioLiveNotificationDesign.buildSegments(...)`.
3. Construct Samsung Ongoing Activity segments:
   - Translate `PortfolioLiveNotificationDesign.buildSegments(...)` into `Array<Bundle>`:
     ```kotlin
     val segments = PortfolioLiveNotificationDesign.buildSegments(spec.progress, chipColor)
     val samsungSegments = segments.map { seg ->
         Bundle().apply {
             putFloat("android.ongoingActivityNoti.progressSegments.segmentStart", seg.startRatio)
             putInt("android.ongoingActivityNoti.progressSegments.segmentColor", seg.color)
         }
     }.toTypedArray()
     ```
   - Attach to extras:
     ```kotlin
     chipExtras.putParcelableArray("android.ongoingActivityNoti.progressSegments", samsungSegments)
     chipExtras.putInt("android.ongoingActivityNoti.progressSegments.progressColor", chipColor)
     chipExtras.putInt("android.ongoingActivityNoti.progressColor", chipColor)
     chipExtras.putParcelable("android.ongoingActivityNoti.progressSegments.icon", trackerIcon)
     chipExtras.putParcelable("android.ongoingActivityNoti.secondaryInfoIcon", trackerIcon)
     ```
4. Delete the obsolete XML layout files:
   - `git rm mobile/src/main/res/layout/notification_portfolio_live_collapsed.xml`
   - `git rm mobile/src/main/res/layout/notification_portfolio_live_expanded.xml`
5. Provide `buildNotificationForTesting(spec)` for unit test visibility.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :mobile:testDebugUnitTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add mobile/src/main/java/com/marketwear/mobile/notification/PortfolioLiveNotificationManager.kt mobile/src/test/java/com/marketwear/mobile/notification/PortfolioLiveNotificationManagerTest.kt
git rm mobile/src/main/res/layout/notification_portfolio_live_collapsed.xml mobile/src/main/res/layout/notification_portfolio_live_expanded.xml
git commit -m "refactor: unify live notification on ProgressStyle with zero RemoteViews"
```

---

### Task 4: Clean Up Obsolete Gauge Renderer

**Files:**
- Modify/Remove: `mobile/src/main/java/com/marketwear/mobile/notification/PortfolioLiveGaugeRenderer.kt`
- Modify/Remove: `mobile/src/test/java/com/marketwear/mobile/notification/PortfolioLiveGaugeRendererTest.kt`

**Interfaces:**
- Consumes: None (no callers remain in notification subsystem).
- Produces: Clean codebase without dead RemoteViews bitmap rendering.

- [ ] **Step 1: Check for remaining usages of `PortfolioLiveGaugeRenderer`**

Run: `git grep "PortfolioLiveGaugeRenderer"`
Expected: Only in its own file and test.

- [ ] **Step 2: Remove dead files**

```bash
git rm mobile/src/main/java/com/marketwear/mobile/notification/PortfolioLiveGaugeRenderer.kt
git rm mobile/src/test/java/com/marketwear/mobile/notification/PortfolioLiveGaugeRendererTest.kt
```

- [ ] **Step 3: Run entire project build and test suite**

Run: `./gradlew test`
Expected: BUILD SUCCESSFUL with all tests passing in `:shared`, `:mobile`, and `:wear`.

- [ ] **Step 4: Commit**

```bash
git commit -m "chore: remove obsolete PortfolioLiveGaugeRenderer and tests"
```

---

### Task 5: Live Verification on Samsung Galaxy Z Fold6 Device

**Files:**
- None (verification & evidence capture)

**Interfaces:**
- Consumes: Installed debug APK on device `adb-RFCX80FBB1X-A6BjoN._adb-tls-connect._tcp`
- Produces: Dumpsys confirmation (`contentView=null`) and screenshot showing native ongoing card with striking color seek bar, midpoint checkpoint, and tracker icon.

- [ ] **Step 1: Compile and install debug build on phone**

Run:
```bash
./gradlew :mobile:installDebug
adb shell am start -n com.marketwear.indices/com.marketwear.mobile.MainActivity
```

- [ ] **Step 2: Inspect notification record via dumpsys**

Run:
```bash
adb shell dumpsys notification --noredact | grep -A 25 "pkg=com.marketwear.indices"
```
Verify:
1. `contentView=null` (NO RemoteViews)
2. `bigContentView=null`
3. `android.ongoingActivityNoti.progressSegments` is populated
4. `android.ongoingActivityNoti.progressSegments.icon` is populated
5. `color=0xff00e676` or `0xffff1744`

- [ ] **Step 3: Capture and inspect notification shade screenshot**

Run:
```bash
adb shell cmd statusbar expand-notifications
sleep 2
adb shell screencap -p /sdcard/shade_system_verified.png
adb pull /sdcard/shade_system_verified.png docs/superpowers/evidence/shade_system_verified.png
```

- [ ] **Step 4: Verify visually**

Verify that:
1. The notification card uses Samsung's clean native Ongoing Activity layout.
2. The seek bar is striking neon green (`#00E676`) for positive gain or neon red (`#FF1744`) for loss (no blue fallback).
3. The 50% midpoint balance checkpoint is visible.
4. The dynamic tracker icon (`🚀` or `🚑`) rides directly on the seek bar thumb.

- [ ] **Step 5: Commit evidence**

```bash
git add docs/superpowers/evidence/shade_system_verified.png
git commit -m "docs: add verified screenshot of pure ProgressStyle notification"
```
