# MarketWear: Wear OS & Android Financial Market Ecosystem

[![Live Showcase](https://img.shields.io/badge/Live%20Showcase-GitHub%20Pages-brightgreen.svg)](https://mohitb117.github.io/MarketWearWatch/)
[![Build Android APKs](https://github.com/mohitb117/MarketWearWatch/actions/workflows/build-apks.yml/badge.svg)](https://github.com/mohitb117/MarketWearWatch/actions/workflows/build-apks.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.20%20KMP-purple.svg)](https://kotlinlang.org)
[![Koin](https://img.shields.io/badge/Koin-4.0.0%20DI-blueviolet.svg)](https://insert-koin.io)
[![Wear OS](https://img.shields.io/badge/Wear%20OS-5.0%20%2F%20API%2034-blue.svg)](https://developer.android.com/wear)
[![Jetpack Compose](https://img.shields.io/badge/Compose-Wear%20%26%20Mobile-green.svg)](https://developer.android.com/jetpack/compose)
[![Glance Widget](https://img.shields.io/badge/Jetpack%20Glance-1.1.0-brightgreen.svg)](https://developer.android.com/jetpack/compose/glance)
[![Play Services](https://img.shields.io/badge/Wearable%20Data%20Layer-18.2.0-orange.svg)](https://developers.google.com/android/reference/com/google/android/gms/wearable/package-summary)
[![Architecture: SSOT](https://img.shields.io/badge/Architecture-Single%20Source%20of%20Truth-success.svg)](#single-source-of-truth-ssot-architecture)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)

**MarketWear** is a multi-device financial tracking ecosystem built with **Kotlin Multiplatform (KMP)**, **Compose Multiplatform (`:shared-ui`)**, **Koin 4.0.0 DI**, **Vico 3.3.1**, **Google Pixel Watch (Wear OS)**, **Android Mobile (Companion, Glance Widget & Gemini AppFunctions)**, **KMP JVM Desktop (`:desktop`)**, plus **iOS (`ComposeUIViewController`)** and **Web (`ComposeViewport`)** targets. It delivers a 100-baseline **Daily Portfolio Score** across 37 UBS & Fidelity holdings (`100% Normalized` and `59.41% Raw`), **S&P 500**, **Nasdaq 100**, and all **11 GICS US Market Sectors** with Dark Mode default theming, request coalescing, and battery-aware background synchronization.

At the core of the architecture is a **Single Source of Truth (SSOT)** reactive pipeline that guarantees every surface—Phone Dashboard, Android 16 Live Activity / Lock Screen chip, Android Glance Home Screen Widget, Wear OS App, Carousel Tile, Live Wrist Notification, and Complications—synchronously updates from an authoritative data trigger with zero race conditions.

👉 **[Try the Interactive Web Showcase & Simulator](https://mohitb117.github.io/MarketWearWatch/)** directly in your browser.

---

## Single Source of Truth (SSOT) Architecture

MarketWear eliminates "helter-skelter" cross-component event passing. No individual UI surface or background receiver is permitted to imperatively poke sibling modalities. Instead, each device maintains an authoritative local repository that emits an immutable `MarketSnapshot` / Room `quotesFlow`, observed by a dedicated reactive sync hub that broadcasts updates simultaneously across all modalities.

```mermaid
flowchart TD
    subgraph TriggerSources ["Authoritative Data Ingest"]
        NetFetch["Scheduled / Manual Online Fetch (SharedMarketClient)"]
        DataLayerRx["Wearable Data Layer (PATH_MARKET_QUOTES)"]
        UserPref["User Portfolio Toggle (Disabled Holdings / Weights)"]
    end

    subgraph PhoneDevice ["Phone Single Source of Truth (:mobile)"]
        PhoneRepo["MobileMarketRepository\n(Authoritative Commit Point)"]
        PhoneSnapshot["StateFlow<MarketDashboardState>\n(Unified dashboardFlow in Persistence)"]
        PhoneHub["PhoneMarketSyncHub\n(Reactive Coordinator)"]

        PhoneRepo --> PhoneSnapshot
        PhoneSnapshot --> PhoneHub
    end

    subgraph PhoneModalities ["Phone Presentation Modalities (Passive Observers)"]
        PhoneUI["Phone App Dashboard\n(MobileMarketStore MVI)"]
        LiveNotif["Android 16 Live Activity / Lock Screen\n(PortfolioLiveNotificationManager)"]
        GlanceWidget["Android Glance Home Screen Widget\n(MarketGlanceWidget)"]
        DataLayerTx["DataClient Sync to Watch\n(WearDataSyncManager)"]

        PhoneHub -->|dashboardFlow| PhoneUI
        PhoneHub -->|showOrUpdateFromDashboard| LiveNotif
        PhoneHub -->|updateAll with dashboard| GlanceWidget
        PhoneHub -->|putDataItem| DataLayerTx
    end

    subgraph WatchDevice ["Watch Single Source of Truth (:app)"]
        RoomDB[("Room Database (IndexQuoteEntity)\n(Authoritative Commit Point)")]
        WatchFlow["StateFlow<MarketDashboardState>\n(Unified dashboardFlow in Persistence)"]
        WatchHub["WatchMarketSyncHub\n(Reactive Coordinator)"]

        RoomDB --> WatchFlow
        WatchFlow --> WatchHub
    end

    subgraph WatchModalities ["Watch Presentation Modalities (Passive Observers)"]
        WatchUI["Wear OS App UI\n(MarketViewModel)"]
        WatchNotif["Ongoing Live Wrist Notification\n(WatchLiveNotificationManager)"]
        WatchTile["Wear OS Carousel Tile Widget\n(MarketWearPortfolioTileService)"]
        Complications["Watch Face Complications\n(S&P 500, Nasdaq, Dual, Score)"]

        WatchHub -->|dashboardFlow| WatchUI
        WatchHub -->|showOrUpdateFromDashboard| WatchNotif
        WatchHub -->|requestUpdate| WatchTile
        WatchHub -->|triggerComplications| Complications
    end

    NetFetch --> PhoneRepo
    DataLayerRx --> PhoneRepo
    UserPref --> PhoneRepo

    NetFetch --> RoomDB
    DataLayerTx -->|Wearable Data Layer| RoomDB
```

### Architectural Guarantees:
1. **Passive Observation Only**: Presentation surfaces (`MobileDashboardScreen`, `MarketWearScreen`, `MarketGlanceWidget`, `MarketWearPortfolioTileService`, `WatchLiveNotificationManager`, and Complications) never trigger network fetches or imperative cross-updates directly; they passively subscribe to the local SSOT.
2. **Atomic Ingest**: Network workers and DataLayer listeners act as pure ingest channels into `MobileMarketRepository` (Phone) or `RoomDatabase` (Watch).
3. **Synchronous Multi-Surface Broadcast**: A single data arrival instantaneously updates all 7 presentation surfaces in parallel.
4. **Bidirectional Sync with Deduplication**: When either device fetches online, fresh quotes are pushed across the Wearable Data Layer (`WearConstants.PATH_MARKET_QUOTES`). Equality checks prevent echo loops and redundant Bluetooth transmissions.

---

## Android Live Notifications: Unified ProgressStyle & Dynamic Bipolar Gauge

MarketWear unifies the persistent Android Live Notification across Android 16+ and Samsung One UI 7 using native `Notification.ProgressStyle` with **zero RemoteViews** (`contentView = null`, `bigContentView = null`, `headsUpContentView = null`).

```mermaid
flowchart LR
    Design[":shared PortfolioLiveNotificationDesign\n(50% Origin Bipolar Mapping)"] --> Segments["3-Part Segment Model\n(0..500 Slate, 500..Progress Fill, Progress..1000 Slate)"]
    Design --> Thumbs["PortfolioTrackerIconFactory\n(High-Contrast 96x96 Thumb Icon)"]
    
    Segments --> ProgressStyle["Notification.ProgressStyle\n.setProgress(progress)\n.setProgressPoints(Point(500))\n.addProgressSegment()"]
    Thumbs --> ProgressStyle
    
    ProgressStyle --> AndroidSystem["Native Android 16+ System Shade\n& Lock Screen Live Update"]
    ProgressStyle --> SamsungContract["Samsung One UI 7 Ongoing Activity\n(android.ongoingActivityNoti.progressSegments)"]
```

### Key Technical Characteristics:
1. **Zero RemoteViews Invariant**: Completely eliminates custom XML layouts (`notification_portfolio_live_*.xml`) and `DecoratedCustomViewStyle()`. Avoids IPC serialization overhead, layout clipping, and cross-OEM style desynchronization.
2. **50% Origin Bipolar Gauge**:
   - The progress range is normalized to $0 \dots 1000$, with $500$ representing the $100.00$ baseline score ($0.0\%$ change).
   - Positive gains extend to the right of the midpoint in **striking neon green** (`#00E676`), e.g., $+1.15\% \implies 512$ ($51.2\%$), $+5.0\% \implies 550$ ($55.0\%$).
   - Negative losses extend to the left of the midpoint in **vivid neon red** (`#FF1744`), e.g., $-5.0\% \implies 450$ ($45.0\%$).
   - A midpoint balance checkpoint is pinned at position $500$ via `Notification.ProgressStyle.Point(500).setColor(WHITE)`.
3. **Dynamic Progress Tracker Icons**:
   - `🚀` (Rocket) for positive portfolio momentum ($> +0.05\%$)
   - `🚑` (Ambulance) for negative portfolio pullbacks ($< -0.05\%$)
   - `⚖️` (Scales) for flat / neutral baseline balance ($-0.05\% \dots +0.05\%$)
   - Built via `PortfolioTrackerIconFactory` as a 96×96 circular badge with vibrant background fill and a clean white 5px outline ring, riding directly on the progress seek bar thumb.
4. **Samsung One UI 7 Ongoing Activity Contract**: Automatically bridges the progress segments, dynamic icon, and progress color into `android.ongoingActivityNoti.progressSegments`, rendering the native `OngoingSeekBarCreator` layout without falling back to the standard blue bar.
5. **Verified On-Device**: Verified on Samsung Galaxy Z Fold6 (`SM-F956U1`) — [view shade_system_verified.png](android-wear-app/docs/superpowers/evidence/shade_system_verified.png).

---

## End-to-End System Architecture

MarketWear employs a clean, 5-module KMP architecture (`:shared`, `:shared-ui`, `:mobile`, `:app`, and `:desktop`), sharing domain models, enum state machines, network coalescing/caching, Dark Mode design tokens, and Compose Multiplatform UI components across all targets.

```mermaid
flowchart TD
    subgraph Cloud ["External Services"]
        YF["Yahoo Finance v8 Chart API"]
    end

    subgraph PhoneDevice ["Android Mobile Companion (:mobile · mobileModule)"]
        PhoneUI["MobileDashboardScreen (:shared-ui MarketDashboardBody)"]
        SharedClient["KMP SharedMarketClient (Mutex Coalescing, Semaphore(6), 5m/6h Cache, 2h Portfolio Throttle)"]
        PhoneRepo["MobileMarketRepository (Koin Singleton · SSOT)"]
        PhoneHub["PhoneMarketSyncHub (Reactive Coordinator)"]
        WorkMgr["MobileSyncWorker (30m + Off-Hours 6h Gate)"]
        GlanceWidget["Jetpack Glance AppWidget (KoinComponent)"]
        LiveNotifMgr["PortfolioLiveNotificationManager (Live Activity)"]
        WearSyncMgr["WearDataSyncManager (Non-Urgent DataClient)"]

        WorkMgr -->|isUsMarketWindowActive?| SharedClient
        PhoneUI -->|Manual forceRefresh| SharedClient
        SharedClient -->|Bounded Fetch| YF
        SharedClient -->|Quotes + 100-Baseline Score| PhoneRepo
        PhoneRepo -->|snapshotFlow| PhoneHub
        PhoneHub --> PhoneUI
        PhoneHub -->|showOrUpdate| LiveNotifMgr
        PhoneHub -->|updateAll| GlanceWidget
        PhoneHub -->|Coalesced Payload| WearSyncMgr
    end

    subgraph WearableLayer ["Google Play Services Wearable Data Layer"]
        DataClientMsg["DataClient: /market/quotes (Non-Urgent PutDataMapRequest)"]
        MsgClientReq["MessageClient: /market/request_refresh"]
    end

    subgraph WatchDevice ["Wear OS Watch (:app · wearModule)"]
        ListenerSvc["MarketWearableListenerService (WakeLock)"]
        RoomDB[("Room Database (IndexQuoteEntity · SSOT)")]
        WatchHub["WatchMarketSyncHub (Reactive Coordinator)"]
        WatchRepo["MarketRepository (Koin + SharedMarketClient)"]
        WatchWorker["MarketSyncWorker (45m / 6h Freshness Guard)"]
        WatchVM["MarketViewModel (koinViewModel)"]
        WatchUI["Wear Compose (ScalingLazyColumn + PortfolioScoreWatchCard Vico 3.3.1)"]
        WatchTileSvc["MarketWearPortfolioTileService (Carousel Tile Widget)"]
        WatchLiveNotif["WatchLiveNotificationManager (Ongoing Notification)"]
        ComplicationSvc["Complication Services (Offline Room, 3600s Period)"]

        WatchUI -->|Crown / Tap Refresh| WatchRepo
        WatchWorker -->|Skip if Fresh| RoomDB
        WatchWorker -->|Refresh if Stale| WatchRepo
        WatchRepo -->|Delegate Fetch| MsgClientReq
        WatchRepo -->|syncQuotesToPhone| DataClientMsg
        DataClientMsg -->|Receive OnDataChanged| ListenerSvc
        ListenerSvc -->|Upsert Payload| RoomDB
        RoomDB -->|quotesFlow| WatchHub
        WatchHub --> WatchRepo
        WatchRepo --> WatchVM
        WatchVM --> WatchUI
        WatchHub -->|requestUpdate| WatchTileSvc
        WatchHub -->|showOrUpdate| WatchLiveNotif
        WatchHub -->|triggerComplications| ComplicationSvc
        RoomDB -->|Zero-Network Dial Read| ComplicationSvc
    end

    WearSyncMgr -->|Push /market/quotes| DataClientMsg
    MsgClientReq -->|Receive Request| WearSyncMgr
```

---

## Multi-Module KMP (`:shared` + `:shared-ui`) & Koin DI Architecture

```mermaid
flowchart LR
    subgraph SharedCore [":shared KMP Core (commonMain / androidMain / iosMain / desktopMain / jsMain)"]
        DomainModels["IndexQuote, MarketRegistry & PortfolioRegistry (37 Holdings)"]
        UiShapes["PortfolioUiState, MarketUiStateBuilder & Enums"]
        SharedClient["SharedMarketClient (Mutex Coalescing, Semaphore(6), 2h Portfolio Throttle)"]
        SyncProtocol["WearConstants & isUsMarketWindowActive()"]
        SharedDI["sharedModule & initKoin() (Koin 4.0.0)"]
    end

    subgraph SharedUI [":shared-ui Compose Multiplatform (Android, Desktop, iOS, Web)"]
        Tokens["MarketWearDesignTokens (Palette, Dimens, TextSizes, Shapes, ItemKeys)"]
        Theme["MarketWearTheme (Dark Mode Default)"]
        Components["MarketDashboardBody, PortfolioScoreCard (Vico 3.3.1), IndexMetricCard, WatchStatusChip"]
        Entries["MarketWearIosViewController & MarketWearWebEntry"]
    end

    subgraph MobileModule [":mobile (Android Phone & Fold)"]
        MobileDI["mobileModule (Koin)"]
        MobileUI["MobileDashboardScreen + Glance + AppFunctions"]
        DataClientPhone["WearDataSyncManager (DataClient)"]
    end

    subgraph DesktopModule [":desktop (KMP JVM Desktop)"]
        DesktopUI["DesktopDashboardScreen + Side-by-Side Watch Preview"]
    end

    subgraph AppModule [":app (Wear OS Watch)"]
        WearDI["wearModule (Koin)"]
        WearUI["MarketWearScreen + PortfolioScoreWatchCard (Vico 3.3.1)"]
        RoomLocal["Room Persistence (MarketDatabase)"]
        Complications["Complications (Offline Room, 3600s Period)"]
        WearWorker["MarketSyncWorker (45m / 6h Freshness Guard)"]
    end

    subgraph IosWebTargets ["iOS (Swift) & Web (Compose JS)"]
        IosTarget["iOS App (ComposeUIViewController + MarketWearShared)"]
        WebTarget["Web Target (ComposeViewport)"]
    end

    SharedUI --> SharedCore
    MobileModule --> SharedUI
    MobileModule --> SharedDI
    DesktopModule --> SharedUI
    DesktopModule --> SharedCore
    AppModule --> SharedCore
    AppModule --> WearDI
    WearDI --> SharedDI
    IosTarget --> Entries
    WebTarget --> Entries
    DataClientPhone --> SyncProtocol
```

---

## macOS Desktop, Widgets & Terminal UI (Homebrew Tap)

MarketWear provides native macOS distribution via its official Homebrew Tap (`mohitb117/marketwear`):

```bash
# Tap the official repository
brew tap mohitb117/marketwear

# 1. Install macOS App & Desktop Widgets (Cask)
brew install --cask marketwear-island

# 2. Install the Kotlin Multiplatform Terminal UI (CLI)
brew install marketwear
```

### 1. macOS Dynamic Notch & Desktop Widgets (`marketwear-island`)
- **Dynamic Notch Island**: Floats directly beneath MacBook Pro notch with compact, minimal, and expanded views.
- **Desktop & Notification Center Widgets**: Bundles `MarketWearDesktopWidget.appex` (WidgetKit) supporting Small, Medium, and Lock Screen/Accessory widgets on macOS Sonoma & Sequoia.
- **Embedded KMP Daemon**: Transparently communicates with background state engine via `http://127.0.0.1:49172/state`.

### 2. Interactive Terminal UI (`marketwear` / `./gradlew :desktop:runTui`)
A retro-modern terminal dashboard designed with the Obsidian Terminal aesthetic:
- **50%-Origin Bipolar Gauge**: Normalized 100.0 baseline with dynamic tracker emojis (`🚀` for gain, `🚑` for loss, `⚖️` for flat) riding the bar.
- **Unicode Sparklines**: High-resolution ` ▂▃▅▆▇` rendering.
- **Interactive Controls**: `w` toggles weight mode, `r` triggers live refresh, `b`/`p` switch simulation scenarios, `q` exits.

```text
 ╔══════════════════════════════════════════════════════════════════════════════╗
 ║ MARKETWEAR PORTFOLIO TERMINAL                       [LIVE: 127.0.0.1:49172] ║
 ╚══════════════════════════════════════════════════════════════════════════════╝

  PORTFOLIO SCORE                                   MODE: NORMALIZED_100
  100.84  🚀 +0.84 (+0.84%)                    Raw: 100.50 (+0.50%)
  Range: 99.94 – 100.84                         Holdings: 37/37 active

  BIPOLAR FLUCTUATION GAUGE
  -25%       -5%      -1%        100.0         +1%      +5%      +25%
  [░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░|🚀░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░]
```

---

## Kotlin Multiplatform (KMP) & Koin 4.0.0 DI

MarketWear uses **Koin 4.0.0** for pure-Kotlin dependency injection across `:shared`, `:mobile`, and `:app`—with zero annotation-processing/KSP overhead and full Kotlin/Native iOS compatibility:

- **`:shared` (`commonMain` / `androidMain` / `iosMain`)**:
  - `sharedModule` provides the platform `HttpClient` (`expect`/`actual createPlatformHttpClient()` backed by Ktor `Android` on Android/Wear and `Darwin` on iOS) and `SharedMarketClient`.
  - `KoinHelper.kt` exposes `initKoin(extraModules, appDeclaration)` for Android `Application` classes, plus a zero-arg `initKoin()` and `SharedDi` object for iOS Swift callers.
  - `commonTest` includes `KoinModuleTest` to verify singleton resolution across KMP targets.
- **`:mobile`**:
  - `mobileModule` wires `KtorMarketClient`, `MobileMarketRepository`, `WearDataSyncManager`, and `MobileViewModel` (injected via `koinViewModel()` in Compose).
  - `MobileSyncWorker`, `MobileWearableListenerService`, and `MarketGlanceWidget` resolve shared singletons via `KoinComponent`.
- **`:app` (Wear OS)**:
  - `wearModule` wires `MarketDatabase`, `IndexQuoteDao`, `MarketRepository`, and `MarketViewModel` (`koinViewModel()`).
  - `MarketSyncWorker`, `MarketWearableListenerService`, and complication services (`Sp500ComplicationService`, `NasdaqComplicationService`, `MarketDualComplicationService`) inject `MarketRepository` / `MarketDatabase` via `KoinComponent`.

---

## Battery & Network Optimization Architecture

Wear OS and companion background syncs are engineered to minimize radio wakeups and CPU time:

| Optimization | Module(s) | Behavior |
| :--- | :--- | :--- |
| **Market-Hours Sync Gating** | `:shared`, `:mobile`, `:app` | `isUsMarketWindowActive()` checks US Eastern market hours (`09:00–16:30 ET`, Mon–Fri). Overnight and on weekends, workers skip network polling if cached quotes are `< 6 hours` old. |
| **Concurrent Ktor Fetching** | `:shared` | `SharedMarketClient.fetchAllQuotes()` fans out all 13 ticker requests concurrently via `async`/`awaitAll` with a `10s` per-request timeout, cutting radio-on time to ~800ms. |
| **Freshness & Retry-Storm Guards** | `:app`, `:mobile` | `MarketSyncWorker` skips sync if Room quotes are within `45 min` (active hours) or `6 hours` (off-hours). Workers return `Result.success()` instead of `Result.retry()` on transient network errors to avoid exponential backoff wakeup storms. |
| **Non-Urgent Data Layer Push** | `:mobile` | Background `WearDataSyncManager` pushes omit `setUrgent()`, allowing Google Play Services to coalesce Bluetooth/Wi-Fi transmissions rather than waking the watch immediately. |
| **Offline-Only Complications** | `:app` | Watch face complication services read strictly from local Room DB with zero network calls and use `UPDATE_PERIOD_SECONDS = 3600` (1 hour). |

---

## Watch-to-Phone Sync & Fallback Protocol

Wear OS devices preserve battery and radio life by delegating heavy network operations to the paired companion phone over Bluetooth/Wi-Fi. If the phone is out of range, the watch automatically falls back to direct Wi-Fi/LTE fetching.

```mermaid
sequenceDiagram
    autonumber
    actor User as Watch User
    participant WatchUI as Watch UI (ScalingLazyColumn)
    participant WatchRepo as Watch Repository
    participant NodeClient as Play Services NodeClient
    participant PhoneListener as Phone WearableListenerService
    participant KtorClient as KMP SharedMarketClient
    participant YahooAPI as Yahoo Finance API
    participant DataClient as Play Services DataClient
    participant WatchService as Watch WearableListenerService
    participant RoomDB as Watch Room DB

    Note over WatchRepo,RoomDB: Background Worker checks Room freshness (45m active / 6h off-hours)
    User->>WatchUI: Tap Refresh or Worker Triggers (Stale Cache)
    WatchUI->>WatchRepo: refreshWithPhoneFallback()
    WatchRepo->>NodeClient: getConnectedNodes()

    alt Phone Connected (Nearby / BT / Wi-Fi)
        NodeClient-->>WatchRepo: Node Available (isNearby = true)
        WatchRepo->>PhoneListener: MessageClient: /market/request_refresh
        activate PhoneListener
        PhoneListener->>KtorClient: fetchAllQuotes()
        activate KtorClient
        KtorClient->>YahooAPI: Concurrent async/awaitAll (13 tickers, 10s timeout)
        YahooAPI-->>KtorClient: JSON Quote Responses (~800ms)
        KtorClient-->>PhoneListener: List of IndexQuote
        deactivate KtorClient
        PhoneListener->>DataClient: PutDataMapRequest: /market/quotes (Non-Urgent on BG Sync)
        deactivate PhoneListener
        activate DataClient
        DataClient-->>WatchService: onDataChanged(dataEvents)
        deactivate DataClient
        activate WatchService
        Note over WatchService: Acquires WakeLock via runBlocking(Dispatchers.IO)
        WatchService->>RoomDB: upsertQuotes(quotes)
        WatchService-->>WatchUI: Flow emits updated state
        deactivate WatchService
        WatchUI-->>User: Screen shows fresh prices
    else Phone Disconnected / Standalone Watch
        NodeClient-->>WatchRepo: No Connected Phone Nodes
        Note over WatchRepo: Graceful Fallback via Koin-injected SharedMarketClient
        WatchRepo->>YahooAPI: Direct Concurrent Ktor Fetch
        YahooAPI-->>WatchRepo: JSON Responses (or Result.success() on transient error)
        WatchRepo->>RoomDB: upsertQuotes(quotes)
        WatchRepo-->>WatchUI: Flow emits updated state
        WatchUI-->>User: Screen shows fresh prices
    end
```

---

## Compose Performance & 60 FPS Rotary Scroll Pipeline

Achieving locked 60 FPS scrolling on round Wear OS displays with physical rotary crown hardware requires zero per-frame memory allocation and strict Compose compiler stability.

```mermaid
flowchart TD
    subgraph CompilerOptimization ["Compose Compiler Stability Optimization"]
        Annotate["Annotate IndexQuote, MarketInstrument with @Immutable"]
        StateAnnotate["Annotate MarketUiState with @Immutable"]
        Skip["Enable Compose Compiler Strong Skipping Mode"]
        Annotate --> Skip
        StateAnnotate --> Skip
    end

    subgraph RuntimeOptimization ["Runtime & Memory Allocation Optimizations"]
        Memoize["Hoist List Partitions (remember { quotes.filter(...) })"]
        CardReuse["Static Card Shape, Border, and ContentPadding Hoisting"]
        RotaryDedupe["Remove Conflicting .rotaryScrollable(); Use ScalingLazyColumn Built-in Focus"]
        Memoize --> CardReuse
        CardReuse --> RotaryDedupe
    end

    subgraph BuildPipeline ["Release Build & Tree-Shaking Pipeline"]
        R8Full["R8 Full Mode Optimization (android.enableR8.fullMode=true)"]
        StripTrace["ProGuard Stripping: androidx.compose.runtime tracing overhead"]
        SignedAPK["Aligned & Signed Release APK"]
        R8Full --> StripTrace
        StripTrace --> SignedAPK
    end

    CompilerOptimization --> RuntimeOptimization
    RuntimeOptimization --> BuildPipeline
    BuildPipeline --> Locked60FPS["Locked 60 FPS Rotary Crown Scrolling on Pixel Watch"]
```

---

## Tracked Market Instruments

MarketWear tracks **13 core financial instruments** categorized into Major Indices and the 11 Standard GICS Sectors:

| Ticker | Display Name | Category | Vector Icon | UI Formatter Example |
| :--- | :--- | :--- | :--- | :--- |
| `^GSPC` | S&P 500 | Major Index | Trending Icon | `5,983.99` (`+0.42%`) |
| `^NDX` | Nasdaq 100 | Major Index | Trending Icon | `21,114.20` (`+0.78%`) |
| `^YH101` | Basic Materials | Sector | `ic_sector_materials` | `+1.12k` / `1.12M` |
| `^YH102` | Consumer Cyclical | Sector | `ic_sector_cyclical` | `+34.3k` / `2.22M` |
| `^YH103` | Financial Services | Sector | `ic_sector_financial` | `+12.8k` / `890k` |
| `^YH104` | Real Estate | Sector | `ic_sector_realestate` | `-4.2k` / `450k` |
| `^YH205` | Consumer Defensive | Sector | `ic_sector_defensive` | `+2.1k` / `1.05M` |
| `^YH206` | Healthcare | Sector | `ic_sector_healthcare` | `+18.4k` / `1.75M` |
| `^YH207` | Utilities | Sector | `ic_sector_utilities` | `-1.8k` / `380k` |
| `^YH308` | Communication Services | Sector | `ic_sector_communication` | `+9.6k` / `1.32M` |
| `^YH309` | Energy | Sector | `ic_sector_energy` | `+5.4k` / `920k` |
| `^YH310` | Industrials | Sector | `ic_sector_industrials` | `+14.1k` / `1.45M` |
| `^YH311` | Technology | Sector | `ic_sector_technology` | `+42.7k` / `3.80M` |

### Smart Compact Number Formatting
To guarantee that cards never wrap awkwardly on small 41mm/45mm circular displays:
- Numbers $\ge 1,000,000$ are formatted as **`1.23M`**
- Numbers $\ge 1,000$ are formatted as **`34.5k`**
- Sector headings wrap smoothly across up to 2 lines without truncating or colliding with the percentage pill.

---

## Directory & Module Structure

```text
MarketWearWatch/
├── README.md                                # Root Architectural Documentation
├── android-wear-app/
│   ├── app/                                 # Wear OS Application Module (:app)
│   │   └── src/main/java/com/marketwear/indices/
│   │       ├── MarketWearApplication.kt     # Initializes Koin (sharedModule + wearModule)
│   │       ├── MainActivity.kt              # ScalingLazyColumn Wear Compose UI (koinViewModel)
│   │       ├── di/WearModule.kt             # Koin Wear OS module
│   │       ├── data/
│   │       │   ├── MarketRepository.kt      # Node delegation & standalone fallback repo
│   │       │   └── db/                      # Room DB (MarketDatabase, IndexQuoteDao)
│   │       ├── sync/MarketSyncWorker.kt     # 45m / 6h freshness-guarded WorkManager sync
│   │       ├── *ComplicationService.kt      # Offline Room WatchFace Complications (3600s)
│   │       └── service/MarketWearableListenerService.kt
│   ├── mobile/                              # Android Companion App (:mobile)
│   │   └── src/main/java/com/marketwear/mobile/
│   │       ├── MarketMobileApplication.kt   # Initializes Koin (sharedModule + mobileModule)
│   │       ├── MobileMainActivity.kt        # Material 3 Companion Activity
│   │       ├── di/MobileModule.kt           # Koin Mobile module
│   │       ├── ui/                          # MobileDashboardScreen & MobileViewModel
│   │       ├── data/
│   │       │   ├── KtorMarketClient.kt      # Wraps SharedMarketClient
│   │       │   └── MobileMarketRepository.kt
│   │       ├── sync/
│   │       │   ├── MobileSyncWorker.kt      # 30-min periodic sync w/ off-hours guard
│   │       │   └── WearDataSyncManager.kt   # Non-urgent PutDataMapRequest DataClient push
│   │       └── widget/
│   │           ├── MarketGlanceWidget.kt    # Jetpack Glance 1.1.0 Home Screen Widget
│   │           └── MarketWidgetReceiver.kt  # GlanceAppWidgetReceiver
│   └── shared/                              # Kotlin Multiplatform Module (:shared)
│       ├── src/commonMain/kotlin/com/marketwear/shared/
│       │   ├── contracts/WearConstants.kt   # Wearable Data Layer paths & keys
│       │   ├── di/
│       │   │   ├── SharedModule.kt          # Koin sharedModule (HttpClient, SharedMarketClient)
│       │   │   └── KoinHelper.kt            # initKoin() & SharedDi for Android/iOS
│       │   ├── model/                       # IndexQuote & MarketRegistry (13 instruments)
│       │   ├── network/SharedMarketClient.kt# Concurrent Ktor Yahoo Finance v8 client
│       │   └── platform/Platform.kt         # expect/actual HttpClient & isUsMarketWindowActive()
│       ├── src/androidMain/kotlin/...       # Android Ktor engine & java.time market window
│       ├── src/iosMain/kotlin/...           # Darwin Ktor engine & NSDate/NSTimeZone window
│       └── src/commonTest/kotlin/...        # Shared KoinModuleTest & SharedMarketClientTest
└── docs/superpowers/                        # Specs, PRDs, and testing plans
```

---

## Building & Installation

### Prerequisites
- **Android Studio Ladybug (2024.2+)** or IntelliJ IDEA
- **JDK 21** (`/opt/homebrew/opt/openjdk@21`)
- **Android SDK Platform 35** / Wear OS 5 (API 34)

### Command-Line Build & KMP Tests
To run unit tests across `:shared` and `:mobile`, build release APKs with full R8 optimization, and verify iOS KMP compilation (on macOS):

```bash
cd android-wear-app
./gradlew :shared:testDebugUnitTest :mobile:testDebugUnitTest :app:assembleRelease :mobile:assembleRelease
# Optional iOS KMP framework/target compilation (macOS + Xcode):
./gradlew :shared:compileKotlinIosSimulatorArm64 :shared:compileKotlinIosArm64
```

Generated APKs:
- **Wear OS**: `android-wear-app/app/build/outputs/apk/release/app-release.apk`
- **Mobile Companion**: `android-wear-app/mobile/build/outputs/apk/release/mobile-release.apk`

---

### Sideloading via Wireless ADB

#### 1. Pixel Watch 4 Sideload
1. On your watch, navigate to **Settings > System > About > Versions**. Tap **Build number** 7 times to enable Developer Options.
2. In **Settings > Developer options**, enable **ADB debugging** and **Wireless debugging**.
3. Tap **Wireless debugging > Pair new device**. Note the IP, pairing port, and 6-digit code.
4. Execute in your terminal:
   ```bash
   adb pair 192.168.1.xxx:PAIRING_PORT
   adb connect 192.168.1.xxx:CONNECT_PORT
   adb -s 192.168.1.xxx:CONNECT_PORT install -r app/build/outputs/apk/release/app-release.apk
   ```

#### 2. Samsung Galaxy / Android Phone Sideload
1. Enable Developer Options & USB / Wireless Debugging on your phone.
2. Install the companion APK:
   ```bash
   adb -s <PHONE_IP_OR_SERIAL> install -r mobile/build/outputs/apk/release/mobile-release.apk
   ```

---

## Adding Complications to Watch Face
1. Touch and hold your active watch face on the Pixel Watch.
2. Tap the **Edit (Pencil)** icon and swipe to the **Complications** customization screen.
3. Tap any circular or ranged-value slot.
4. Select **Market Complications**, then choose **S&P 500** or **Nasdaq 100**.
5. Your complication will update in real-time or from Room DB cache without launching the app.

---

## Adding the Glance Home Screen Widget
1. Long-press on your phone's home screen and tap **Widgets**.
2. Scroll to **MarketWear** and drag the **Market Indices** widget to your screen.
3. The widget updates automatically on background sync and whenever quotes are refreshed inside the companion app.

---

## License

MIT License. See [LICENSE](LICENSE) for details.
