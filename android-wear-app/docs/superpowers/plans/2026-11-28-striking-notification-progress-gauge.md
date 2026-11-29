# Striking Notification Progress Gauge & Dynamic Tracker Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Deliver a striking electric neon green (positive gains) and vivid neon red (negative losses) progress gauge with a middle 50% balance checkpoint and dynamic tracker icons (`🚀` for gains, `🚑` for losses) on both Samsung One UI 7 Ongoing Activity notifications and Android 16 system progress bars.

**Architecture:** Extend `PortfolioLiveNotificationManager` to satisfy Samsung SystemUI's decompiled `OngoingSeekBarCreator` contract (`android.ongoingActivityNoti.progressSegments`, `android.ongoingActivityNoti.progressSegments.icon`, and `android.ongoingActivityNoti.progressSegments.progressColor`) alongside Android 16's standard `Notification.ProgressStyle` and custom `PortfolioLiveGaugeRenderer` RemoteViews. Ensure a 50% baseline midpoint checkpoint is clearly visualized and the progress bar reflects the 50%-origin bipolar percentage change.

**Tech Stack:** Kotlin, Android Notifications (SDK 36/37 + Android 16 ProgressStyle), Samsung One UI 7 Ongoing Activity SystemUI Contract, RemoteViews, Jetpack Compose / Custom Canvas.

**Spec:** User request: Tweak notification progress gauge to show striking green for up and red for downward trend, start gauge at 50% for 100 score (e.g. -5% shows 45% in red, +5% shows 55% in green), display a balance checkpoint in the middle at 50%, and use dynamic tracker icons (`🚀` rocket for up, `🚑` ambulance for down).

## Global Constraints
- Android SDK: Target Android 15/16 (compileSdk 36/37), minSdkVersion 26, Wear minSdkVersion 30.
- Samsung One UI 7 Ongoing Activity Compatibility: Must supply `android.ongoingActivityNoti.progressSegments` as `Array<Bundle>` with `segmentStart: Float` and `segmentColor: Int`, `progressSegments.progressColor: Int`, and `progressSegments.icon: Icon`.
- Colors: Electric Neon Green `#00E676` (Material Green A400) for gains, Vivid Neon Red `#FF1744` (Material Red A400) for losses, Clean White `#FFFFFF` for balance checkpoint at 50%, Slate `#334155` for background track.
- Zero Synthetic Fake Data: Quotes and scores must originate from actual market calculation models.
- Execution Harness: Sandboxed terminal commands must bypass sandbox for adb and Gradle (`BypassSandbox: true`).

## Review Focus
1. Samsung Ongoing Activity skips `OngoingSeekBarCreator` if `progressSegments` is not a `Parcelable[]` array of Bundles: verified via decompiled SystemUI bytecode.
2. Progress bar color defaulting to system blue: resolved by providing explicit `progressSegments.progressColor` and segment bundles.
3. Midpoint balance checkpoint visibility: 50% checkpoint (position 500) must appear as a distinct marker/segment divider.
4. Tracker icon scaling: Samsung scales tracker icon to 24dp x 24dp; icon bitmap must have clean anti-aliasing and contrasting circular container.
5. Android 16 vs legacy notification fallback: Android 16 devices use `ProgressStyle` while pre-16 / Samsung devices consume custom RemoteViews or Samsung extras without crashing.

---

### Task 1: Unit Test & Helper for Samsung One UI 7 Progress Segments & Checkpoints

**Files:**
- Create: `mobile/src/main/java/com/marketwear/mobile/notification/SamsungOngoingProgressHelper.kt`
- Create: `mobile/src/test/java/com/marketwear/mobile/notification/SamsungOngoingProgressHelperTest.kt`

**Interfaces:**
- Consumes: `spec: PortfolioLiveUpdateSpec`, `chipColor: Int`, `trackerIcon: Icon`
- Produces: `SamsungOngoingProgressHelper.buildProgressSegments(spec: PortfolioLiveUpdateSpec, chipColor: Int): Array<Bundle>`

- [ ] **Step 1: Write the failing unit test**

```kotlin
package com.marketwear.mobile.notification

import android.os.Bundle
import com.marketwear.shared.ui.PortfolioMomentumBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SamsungOngoingProgressHelperTest {

    @Test
    fun testBuildProgressSegmentsPositiveGain() {
        val darkTrack = 0xFF334155.toInt()
        val greenColor = 0xFF00E676.toInt()
        val whiteCheckpoint = 0xFFFFFFFF.toInt()

        val segments = SamsungOngoingProgressHelper.buildProgressSegments(
            progress = 550,
            maxProgress = 1000,
            progressColor = greenColor,
            darkTrackColor = darkTrack,
            checkpointColor = whiteCheckpoint
        )

        assertNotNull(segments)
        // Must contain start track, middle checkpoint at 0.50f, and end track
        val starts = segments.map { it.getFloat("android.ongoingActivityNoti.progressSegments.segmentStart") }
        assertEquals(0.0f, starts[0], 0.001f)
        // Midpoint checkpoint exists around 0.50f
        val hasMidpoint = starts.any { kotlin.math.abs(it - 0.495f) < 0.01f || kotlin.math.abs(it - 0.50f) < 0.01f }
        assertEquals(true, hasMidpoint)
    }

    @Test
    fun testBuildProgressSegmentsNegativeLoss() {
        val darkTrack = 0xFF334155.toInt()
        val redColor = 0xFFFF1744.toInt()
        val whiteCheckpoint = 0xFFFFFFFF.toInt()

        val segments = SamsungOngoingProgressHelper.buildProgressSegments(
            progress = 450,
            maxProgress = 1000,
            progressColor = redColor,
            darkTrackColor = darkTrack,
            checkpointColor = whiteCheckpoint
        )

        assertNotNull(segments)
        val starts = segments.map { it.getFloat("android.ongoingActivityNoti.progressSegments.segmentStart") }
        assertEquals(0.0f, starts[0], 0.001f)
        val hasMidpoint = starts.any { kotlin.math.abs(it - 0.495f) < 0.01f || kotlin.math.abs(it - 0.50f) < 0.01f }
        assertEquals(true, hasMidpoint)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :mobile:testDebugUnitTest --tests "com.marketwear.mobile.notification.SamsungOngoingProgressHelperTest"`
Expected: FAIL with compilation error (unresolved reference `SamsungOngoingProgressHelper`).

- [ ] **Step 3: Implement `SamsungOngoingProgressHelper`**

Implement helper method `buildProgressSegments(progress: Int, maxProgress: Int, progressColor: Int, darkTrackColor: Int, checkpointColor: Int): Array<Bundle>`:
- Segment 0: `segmentStart = 0.0f`, `segmentColor = darkTrackColor`
- Segment 1: `segmentStart = 0.495f`, `segmentColor = checkpointColor` (Center balance checkpoint)
- Segment 2: `segmentStart = 0.505f`, `segmentColor = darkTrackColor`
Returns `Array<Bundle>`.

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :mobile:testDebugUnitTest --tests "com.marketwear.mobile.notification.SamsungOngoingProgressHelperTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add mobile/src/main/java/com/marketwear/mobile/notification/SamsungOngoingProgressHelper.kt mobile/src/test/java/com/marketwear/mobile/notification/SamsungOngoingProgressHelperTest.kt
git commit -m "feat: add SamsungOngoingProgressHelper for segmented progress bar"
```

---

### Task 2: Integrate Samsung Progress Segments & Tracker Icon in Notification Builders

**Files:**
- Modify: `mobile/src/main/java/com/marketwear/mobile/notification/PortfolioLiveNotificationManager.kt`

**Interfaces:**
- Consumes: `SamsungOngoingProgressHelper.buildProgressSegments`, `createTrackerEmojiIcon(trackerEmoji, chipColor)`
- Produces: Populated `android.ongoingActivityNoti.progressSegments`, `progressSegments.progressColor`, `progressSegments.icon`, `progressColor`, `android.progressPoints` in notification extras.

- [ ] **Step 1: Write integration assertions in test**

Add unit test method `testNotificationExtrasContainSamsungSegments` in `mobile/src/test/java/com/marketwear/mobile/notification/PortfolioLiveGaugeRendererTest.kt` verifying that the segment bundles and color constants are correctly mapped for gains and losses.

- [ ] **Step 2: Run test to verify it fails or validates**

Run: `./gradlew :mobile:testDebugUnitTest --tests "com.marketwear.mobile.notification.PortfolioLiveGaugeRendererTest"`

- [ ] **Step 3: Update `PortfolioLiveNotificationManager.kt`**

In `buildAndroid16ProgressNotification` and `buildLegacyProgressNotification`:
1. Use striking colors:
   - Gains: `#00E676` (Electric Neon Green)
   - Losses: `#FF1744` (Vivid Neon Red)
   - Flat: `#E2E8F0` (Light Silver)
   - Checkpoint: `#FFFFFF` (Clean White)
2. Build `samsungSegments` via `SamsungOngoingProgressHelper`:
   ```kotlin
   val samsungSegments = SamsungOngoingProgressHelper.buildProgressSegments(
       progress = spec.progress,
       maxProgress = spec.maxProgress,
       progressColor = chipColor,
       darkTrackColor = Color.parseColor("#334155"),
       checkpointColor = Color.WHITE
   )
   ```
3. Attach to `chipExtras` and notification extras:
   ```kotlin
   chipExtras.putParcelableArray("android.ongoingActivityNoti.progressSegments", samsungSegments)
   chipExtras.putInt("android.ongoingActivityNoti.progressSegments.progressColor", chipColor)
   chipExtras.putInt("android.ongoingActivityNoti.progressColor", chipColor)
   chipExtras.putParcelable("android.ongoingActivityNoti.progressSegments.icon", trackerIcon)
   chipExtras.putParcelable("android.ongoingActivityNoti.secondaryInfoIcon", trackerIcon)
   ```
4. For Android 16 ProgressStyle:
   Ensure `Point(500).setColor(Color.WHITE)` is added to `setProgressPoints`.
   Ensure `setProgressTrackerIcon(trackerIcon)` is called with `trackerIcon`.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew test`
Expected: PASS across all `:shared` and `:mobile` tests.

- [ ] **Step 5: Commit**

```bash
git add mobile/src/main/java/com/marketwear/mobile/notification/PortfolioLiveNotificationManager.kt
git commit -m "feat: attach Samsung Ongoing Activity progress segments and tracker icon"
```

---

### Task 3: Enhance Custom Canvas Gauge Renderer (`PortfolioLiveGaugeRenderer`)

**Files:**
- Modify: `mobile/src/main/java/com/marketwear/mobile/notification/PortfolioLiveGaugeRenderer.kt`
- Modify: `mobile/src/test/java/com/marketwear/mobile/notification/PortfolioLiveGaugeRendererTest.kt`

**Interfaces:**
- Consumes: `spec: PortfolioLiveUpdateSpec`
- Produces: High-contrast bipolar gauge bitmap with:
  - 50% midpoint balance line (`100.0 Open` checkpoint)
  - Directional fill (neon green to right from 50%, neon red to left from 50%)
  - Dynamic tracker emoji (`🚀` / `🚑`) on needle thumb
  - Clean tick marks and labels

- [ ] **Step 1: Write test for gauge rendering bounds and colors**

In `PortfolioLiveGaugeRendererTest.kt`, add assertions that:
- For `score = 105.0` (+5%), needle position is at 55% of track width and fill color is `#00E676`.
- For `score = 95.0` (-5%), needle position is at 45% of track width and fill color is `#FF1744`.
- For `score = 100.0` (0%), needle position is exactly at 50% with flat balance.

- [ ] **Step 2: Run test to verify it passes or fails**

Run: `./gradlew :mobile:testDebugUnitTest --tests "com.marketwear.mobile.notification.PortfolioLiveGaugeRendererTest"`

- [ ] **Step 3: Refine `PortfolioLiveGaugeRenderer.kt` rendering details**

1. Increase track thickness and needle contrast for notification shade visibility.
2. Ensure the 50% midpoint checkpoint is drawn with a luminous white tick mark and central circle dot.
3. Draw dynamic tracker emoji (`🚀` for gain, `🚑` for loss, `⚖️` for flat) inside the needle thumb circle.
4. Render directional fill:
   - If progress > 500: fill from 50% to `progress` in neon green (`#00E676`).
   - If progress < 500: fill from `progress` to 50% in neon red (`#FF1744`).

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :mobile:testDebugUnitTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add mobile/src/main/java/com/marketwear/mobile/notification/PortfolioLiveGaugeRenderer.kt mobile/src/test/java/com/marketwear/mobile/notification/PortfolioLiveGaugeRendererTest.kt
git commit -m "feat: refine bipolar canvas gauge with striking neon colors and balance marker"
```

---

### Task 4: Deploy and Verify on Samsung Galaxy Z Fold6 Device

**Files:**
- None (verification & evidence capture)

**Interfaces:**
- Consumes: Compiled `:mobile:installDebug`
- Produces: Screen captures of notification shade showing the striking green/red progress bar, tracker icon (`🚀` / `🚑`), and 50% checkpoint.

- [ ] **Step 1: Build and install mobile debug APK on phone**

Run: `./gradlew :mobile:installDebug`
Launch: `adb shell am start -n com.marketwear.indices/com.marketwear.mobile.MainActivity`

- [ ] **Step 2: Expand notification shade on device**

Run:
```bash
adb shell cmd statusbar expand-notifications
sleep 2
```

- [ ] **Step 3: Capture screenshot of notification shade**

Run:
```bash
adb shell screencap -p /sdcard/shade_striking_verified.png
adb pull /sdcard/shade_striking_verified.png docs/superpowers/evidence/shade_striking_verified.png
```

- [ ] **Step 4: Inspect evidence**

Confirm:
1. Progress bar displays striking neon green (`#00E676`) for positive gain or neon red (`#FF1744`) for loss (not system blue).
2. The 50% midpoint balance checkpoint is visible.
3. The dynamic tracker icon (`🚀` or `🚑`) is rendered on the seek bar thumb.

- [ ] **Step 5: Commit evidence**

```bash
git add docs/superpowers/evidence/
git commit -m "docs: add screenshot evidence of striking notification progress gauge"
```
