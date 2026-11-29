# RFC: Unified Android Live Notification Architecture (ProgressStyle & Bipolar Gauge)

**Author**: MarketWear Core Engineering Team  
**Date**: November 29, 2026  
**Status**: Implemented & Approved  
**Affected Modules**: `:shared` (`PortfolioLiveNotificationDesign`), `:mobile` (`PortfolioLiveNotificationManager`, `PortfolioTrackerIconFactory`), Showcase Website  

---

## 1. Executive Summary & Problem Statement

### 1.1 The Disparity Problem
In previous iterations, Android Live Notifications suffered from an architectural split between two distinct implementations:
1. **Android 16+ System Style**: Rendered via basic system styles without custom color segments, progress checkpoint icons, or dynamic tracker thumbs (simple default blue/slate bar).
2. **Custom RemoteViews Layouts**: Custom XML views (`notification_portfolio_live_collapsed.xml` and `notification_portfolio_live_expanded.xml`) that attempted manual drawing via custom bitmaps and canvas rendering.

This split resulted in:
- Inconsistent visual appearance across different Android versions and device OEMs (e.g. Samsung One UI 7 vs. AOSP / Pixel).
- High maintenance overhead and layout fragility due to RemoteViews IPC constraints.
- Visual regressions where the progress bar fell back to a dull grayish-blue rather than striking green or red.

### 1.2 Core Requirements
1. **Zero RemoteViews**: Must **NOT** use `setCustomContentView()`, `setCustomBigContentView()`, `setCustomHeadsUpContentView()`, or `DecoratedCustomViewStyle()`.
2. **Unified Native Architecture**: Rely strictly on `Notification.ProgressStyle` (available on Android 16+ and supported via Samsung One UI 7's Ongoing Activity framework).
3. **Bipolar Dynamic Progress Gauge**:
   - Gauge origin is anchored at 50% (position 500 / 1000).
   - Positive gains extend to the right in striking neon green (`#00E676`), e.g., `+5%` maps to `50% + 5% = 55%` (550).
   - Negative losses extend to the left of the midpoint in vivid neon red (`#FF1744`), e.g., `-5%` maps to `50% - 5% = 45%` (450).
   - Midpoint balance checkpoint (position 500) rendered as a distinct point.
4. **Dynamic Tracker Icons**:
   - `🚀` (Rocket) for positive gain (`> +0.05%`).
   - `🚑` (Ambulance) for negative loss (`< -0.05%`).
   - `⚖️` (Balance scales) for flat / neutral (`-0.05% .. +0.05%`).
   - Thumb badge rendered with high-contrast colored circular background, white stroke ring, and centered emoji.
5. **Shared Design Specification**: Core math, color tokens, and segment models reside in `:shared` (`commonMain`) for cross-platform reuse and deterministic testability.

---

## 2. Shared Specification Design (`:shared`)

The design specification is formalized in `shared/src/commonMain/kotlin/com/marketwear/shared/ui/PortfolioLiveNotificationDesign.kt`:

### 2.1 Color Tokens
```kotlin
const val COLOR_GAIN_GREEN = 0xFF00E676.toInt()       // Striking Neon Green
const val COLOR_LOSS_RED = 0xFFFF1744.toInt()         // Vivid Neon Red
const val COLOR_FLAT_SILVER = 0xFFE2E8F0.toInt()      // Neutral Silver
const val COLOR_CHECKPOINT_WHITE = 0xFFFFFFFF.toInt() // Midpoint Balance White
const val COLOR_DARK_TRACK = 0xFF334155.toInt()       // Dark Slate Track
```

### 2.2 Bipolar Progress Mapping
The progress is mapped across a 0 to 1000 integer range with 500 representing zero change (100.0 baseline):
$$\text{progress} = \text{clamp}\left(500 + \text{round}(\Delta\% \times 10), 0, 1000\right)$$

- $\Delta\% = +1.15\% \implies 500 + 12 = 512$ (51.2%)
- $\Delta\% = +5.00\% \implies 500 + 50 = 550$ (55.0%)
- $\Delta\% = -5.00\% \implies 500 - 50 = 450$ (45.0%)

### 2.3 Progress Segment Model
To support multi-colored progress bars on modern platforms (including Samsung Ongoing Activity), `buildSegments()` constructs a 3-segment model:
- **Gains ($\ge 500$)**:
  - Segment 0 (0..50%): Slate background track (`COLOR_DARK_TRACK`, length 500)
  - Segment 1 (50%..progress): Neon Green fill (`COLOR_GAIN_GREEN`, length $\text{progress} - 500$)
  - Segment 2 (progress..100%): Slate background track (`COLOR_DARK_TRACK`, length $1000 - \text{progress}$)
- **Losses ($< 500$)**:
  - Segment 0 (0..progress): Slate background track (`COLOR_DARK_TRACK`, length $\text{progress}$)
  - Segment 1 (progress..50%): Vivid Neon Red fill (`COLOR_LOSS_RED`, length $500 - \text{progress}$)
  - Segment 2 (50%..100%): Slate background track (`COLOR_DARK_TRACK`, length 500)

---

## 3. Dynamic Tracker Icon Factory (`:mobile`)

`PortfolioTrackerIconFactory` dynamically synthesizes high-contrast thumb icon bitmaps for the progress seek bar:

```mermaid
flowchart LR
    Emoji["Dynamic Emoji\n(🚀 / 🚑 / ⚖️)"] --> Canvas["96x96 ARGB_8888 Canvas"]
    Color["Theme Accent Color\n(#00E676 / #FF1744)"] --> Canvas
    Ring["White Border Stroke\n(5f Width)"] --> Canvas
    Canvas --> Bitmap["Rendered Bitmap"]
    Bitmap --> IconCompat["Icon.createWithBitmap()"]
    IconCompat --> Notification["ProgressStyle.setProgressTrackerIcon()\n& Samsung progressSegments.icon"]
```

### 3.1 Design Rules:
- **Canvas Size**: 96x96 pixels (scaled down by system UI to 53x53 or 48x48 depending on density).
- **Background**: Solid circular fill matching the trend color (`#00E676` or `#FF1744`).
- **Outline Ring**: 5.0f stroke in pure white (`#FFFFFF`) to ensure the thumb icon separates cleanly from both the active segment and the dark background track.
- **Emoji Centering**: Font metrics calculation `(centerY - (ascent + descent) / 2)` ensures pixel-perfect vertical centering.

---

## 4. Pure ProgressStyle Implementation (`:mobile`)

`PortfolioLiveNotificationManager` constructs notifications without any RemoteViews:

```kotlin
val builder = Notification.Builder(context, CHANNEL_PORTFOLIO_LIVE)
    .setSmallIcon(R.drawable.ic_trending_up)
    .setContentTitle("${spec.trackerEmoji} ${spec.formattedPercent}")
    .setContentText(buildSubtitle(portfolioQuote, spec))
    .setColor(spec.accentColor)
    .setOngoing(true)
    .setOnlyAlertOnce(true)
    .setVisibility(Notification.VISIBILITY_PUBLIC)

// 1. Native Android 16+ ProgressStyle
val progressStyle = Notification.ProgressStyle()
    .setProgress(spec.progress)
    .setProgressTrackerIcon(trackerIcon)
    .setProgressPoints(
        listOf(
            Notification.ProgressStyle.Point(500)
                .setColor(PortfolioLiveNotificationDesign.COLOR_CHECKPOINT_WHITE)
        )
    )

// Add segment styling
spec.segments.forEach { seg ->
    progressStyle.addProgressSegment(
        Notification.ProgressStyle.Segment(seg.length).setColor(seg.color)
    )
}
builder.setStyle(progressStyle)

// 2. Samsung One UI 7 Ongoing Activity Contract
builder.addExtras(Bundle().apply {
    putParcelableArray(
        "android.ongoingActivityNoti.progressSegments",
        spec.segments.map { seg ->
            Bundle().apply {
                putFloat("segmentStart", seg.startFraction)
                putInt("segmentColor", seg.color)
            }
        }.toTypedArray()
    )
    putParcelable("android.ongoingActivityNoti.progressSegments.icon", trackerIcon)
    putInt("android.ongoingActivityNoti.progressSegments.progressColor", spec.accentColor)
    putInt("android.ongoingActivityNoti.progressColor", spec.accentColor)
})
```

---

## 5. Verification & Evidence

### 5.1 Verification Checklist
- [x] Zero RemoteViews: Dumpsys verifies `contentView=null`, `bigContentView=null`, `headsUpContentView=null`.
- [x] Template: Dumpsys verifies `android.template=android.app.Notification$ProgressStyle`.
- [x] Native Contract: `android.ongoingActivityNoti.progressSegments` populated with 3 segments and custom icon.
- [x] Live Device Screen Capture: Captured on Samsung Galaxy Z Fold6 (`SM-F956U1`) showing:
  - Clean native system card.
  - Striking neon green progress segment starting at 50% midpoint.
  - Midpoint balance checkpoint point.
  - `🚀` rocket thumb icon riding on the seek bar.
- [x] Test Suite: 100% unit tests passing across `:shared`, `:mobile`, and `:wear`.
