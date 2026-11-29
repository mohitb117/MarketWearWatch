import React, { useEffect, useId, useRef, useState } from 'react';
import mermaid from 'mermaid';
import { BatteryCharging, Cpu, Network, GitBranch } from 'lucide-react';

interface DiagramSpec {
  id: string;
  title: string;
  subtitle: string;
  badge: string;
  code: string;
}

const DIAGRAMS: DiagramSpec[] = [
  {
    id: 'ssot-pipeline',
    title: 'Single Source of Truth (SSOT) Multi-Surface Reactive Pipeline',
    subtitle: 'A single authoritative data trigger synchronously updates all 9 presentation modalities across phone, watch, and desktop with zero race conditions.',
    badge: 'Core Architecture',
    code: `flowchart TD
    subgraph TriggerSources ["Authoritative Data Ingest"]
        NetFetch["Scheduled / Manual Online Fetch (SharedMarketClient)"]
        DataLayerRx["Wearable Data Layer (PATH_MARKET_QUOTES)"]
        UserPref["User Portfolio Toggle (Disabled Holdings / Weights)"]
    end

    subgraph PhoneDevice ["Phone Single Source of Truth (:mobile)"]
        PhoneRepo["MobileMarketRepository\\n(Authoritative Commit Point)"]
        PhoneSnapshot["StateFlow<MarketDashboardState>\\n(dashboardFlow · Unified State)"]
        PhoneHub["PhoneMarketSyncHub\\n(Reactive Coordinator)"]

        PhoneRepo --> PhoneSnapshot
        PhoneSnapshot --> PhoneHub
    end

    subgraph PhoneModalities ["Phone Presentation Modalities (Passive Observers)"]
        PhoneUI["Phone App Dashboard\\n(MobileMarketStore MVI)"]
        LiveNotif["Android 16+ Live Activity & Shade\\n(PortfolioLiveNotificationManager · Pure ProgressStyle)"]
        GlanceWidget["Android Glance Home Screen Widget\\n(MarketGlanceWidget)"]
        DataLayerTx["DataClient Sync to Watch\\n(WearDataSyncManager)"]

        PhoneHub -->|dashboardFlow| PhoneUI
        PhoneHub -->|showOrUpdate| LiveNotif
        PhoneHub -->|updateAll| GlanceWidget
        PhoneHub -->|putDataItem| DataLayerTx
    end

    subgraph WatchDevice ["Watch Single Source of Truth (:app)"]
        RoomDB[("Room Database (IndexQuoteEntity)\\n(Authoritative Commit Point)")]
        WatchFlow["StateFlow<MarketDashboardState>\\n(dashboardFlow · Unified State)"]
        WatchHub["WatchMarketSyncHub\\n(Reactive Coordinator)"]

        RoomDB --> WatchFlow
        WatchFlow --> WatchHub
    end

    subgraph WatchModalities ["Watch Presentation Modalities (Passive Observers)"]
        WatchUI["Wear OS App UI\\n(MarketViewModel)"]
        WatchNotif["Ongoing Live Wrist Notification\\n(WatchLiveNotificationManager)"]
        WatchTile["Wear OS Carousel Tile Widget\\n(MarketWearPortfolioTileService)"]
        Complications["Watch Face Complications\\n(S&P 500, Nasdaq, Dual, Score)"]

        WatchHub -->|dashboardFlow| WatchUI
        WatchHub -->|showOrUpdate| WatchNotif
        WatchHub -->|requestUpdate| WatchTile
        WatchHub -->|triggerComplications| Complications
    end

    subgraph DesktopMac ["macOS Desktop SSOT (:desktop & macosApp)"]
        KmpBridge["KMP Bridge Loopback Daemon\\n(Port 49172 · /state)"]
        MacNotch["Dynamic Island Notch\\n(MarketWearIsland.app)"]
        MacDeskWidget["Floating Desktop Widget\\n(DesktopWidgetPanelController)"]

        NetFetch --> KmpBridge
        KmpBridge -->|HTTP Stream| MacNotch
        MacNotch --> MacDeskWidget
    end

    NetFetch --> PhoneRepo
    DataLayerRx --> PhoneRepo
    UserPref --> PhoneRepo

    NetFetch --> RoomDB
    DataLayerTx -->|Wearable Data Layer| RoomDB`,
  },
  {
    id: 'system-overview',
    title: 'End-to-End Battery-Optimized System Architecture',
    subtitle: 'Market-hours sync gating, concurrent Ktor fetching, reactive sync hubs, and offline Room complications.',
    badge: 'Battery & Sync',
    code: `flowchart TD
    subgraph Cloud ["External Services"]
        YF["Yahoo Finance v8 Chart API"]
    end

    subgraph PhoneDevice ["Android Mobile Companion (:mobile · mobileModule)"]
        PhoneUI["MobileDashboardScreen (Uses :shared-ui MarketDashboardBody)"]
        SharedClient["KMP SharedMarketClient (Mutex Coalescing, Semaphore(6), 5m/6h Cache, 2h Portfolio Throttle)"]
        PhoneRepo["MobileMarketRepository (Koin Singleton · SSOT)"]
        PhoneHub["PhoneMarketSyncHub (Reactive Coordinator)"]
        WorkMgr["MobileSyncWorker (30m + Off-Hours 6h Gate)"]
        GlanceWidget["Jetpack Glance AppWidget (KoinComponent)"]
        LiveNotifMgr["PortfolioLiveNotificationManager (Pure ProgressStyle · Zero RemoteViews)"]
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
        WatchUI["Wear Compose (ScalingLazyColumn + Rotary)"]
        WatchTileSvc["MarketWearPortfolioTileService (Carousel Tile)"]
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
    MsgClientReq -->|Receive Request| WearSyncMgr`,
  },
  {
    id: 'kmp-koin',
    title: 'KMP (:shared + :shared-ui) Multi-Surface Sharing & Koin DI',
    subtitle: 'Single source of truth for domain models, enums, network coalescing, design tokens, and Compose Multiplatform UI across Mobile, Desktop, iOS, Web & Wear OS.',
    badge: 'KMP + :shared-ui',
    code: `flowchart LR
    subgraph SharedCore [":shared KMP Core (commonMain / androidMain / iosMain / desktopMain / jsMain)"]
        DomainModels["IndexQuote, MarketRegistry & PortfolioRegistry (37 Holdings)"]
        UiShapes["PortfolioUiState, PortfolioLiveNotificationDesign & Enums"]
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
        RoomLocal["Room Persistence + Offline Complications"]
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
    DataClientPhone --> SyncProtocol`,
  },
  {
    id: 'sync-sequence',
    title: 'Watch-to-Phone Sync, Freshness Guard & Fallback Protocol',
    subtitle: 'Delegates network calls to paired phone when nearby, coalesces background payloads, and suppresses retry storms.',
    badge: 'Sync Protocol',
    code: `sequenceDiagram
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
    end`,
  },
  {
    id: 'persistence-dashboardflow',
    title: 'Persistence-Layer dashboardFlow & Zero-Calculation Modalities',
    subtitle: 'MarketRepository and MobileMarketRepository compute dashboardFlow centrally. Presentation layers purely observe without recalculating math or fallback branches.',
    badge: 'Persistence Flow',
    code: `flowchart TD
    subgraph PersistenceLayer ["Persistence Layer: MarketRepository / MobileMarketRepository"]
        RoomDB[("Room Database / DataStore Quotes")]
        UserWeights["Holdings & Weight Preferences (DataStore)"]
        CombineOp["combine(quotes, weightMode, disabledIds, customWeights)"]
        Builder["MarketUiStateBuilder.buildDashboardState()"]
        DashFlow["val dashboardFlow: StateFlow<MarketDashboardState>\\n(Eager, Shared, Authoritative)"]

        RoomDB --> CombineOp
        UserWeights --> CombineOp
        CombineOp --> Builder --> DashFlow
    end

    subgraph WatchPresentation ["Wear OS Watch Presentation Layer"]
        WatchHub["WatchMarketSyncHub"]
        WatchNotif["WatchLiveNotificationManager\\n(showOrUpdateFromDashboard)"]
        WatchTile["MarketWearPortfolioTileService\\n(Reads dashboardFlow.value)"]
        Complications["Watch Face Complications\\n(requestUpdateAll)"]
        WatchUI["MarketViewModel (MVI UI State)"]

        DashFlow -->|observe| WatchHub
        DashFlow -->|direct read| WatchTile
        DashFlow -->|observe| WatchUI
        WatchHub -->|direct state| WatchNotif
        WatchHub -->|trigger update| Complications
    end

    subgraph PhonePresentation ["Android Phone Companion Presentation Layer"]
        PhoneHub["PhoneMarketSyncHub"]
        PhoneNotif["PortfolioLiveNotificationManager\\n(showOrUpdateFromDashboard)"]
        GlanceWidget["MarketGlanceWidget\\n(Reads dashboardFlow.value)"]
        PhoneUI["MobileMarketStore (MVI UI State)"]

        DashFlow -->|observe| PhoneHub
        DashFlow -->|direct read| GlanceWidget
        DashFlow -->|observe| PhoneUI
        PhoneHub -->|direct state| PhoneNotif
    end`,
  },
  {
    id: 'live-notification-architecture',
    title: 'Unified Live Notification (Pure ProgressStyle & Bipolar Gauge)',
    subtitle: 'Zero RemoteViews architecture with 50% origin bipolar mapping, striking neon colors (#00E676 / #FF1744), midpoint balance checkpoint, and dynamic tracker thumb icons.',
    badge: 'Live Notification',
    code: `flowchart TD
    subgraph SharedSpec [":shared Specification (PortfolioLiveNotificationDesign)"]
        RawQuote["Portfolio IndexQuote (Score & Change%)"]
        Calc["calculateProgress(pct)\\n500 + round(pct * 10)"]
        ColorResolve["resolveColor(pct)\\n>+0.05%: #00E676 (Neon Green)\\n<-0.05%: #FF1744 (Neon Red)\\nElse: #E2E8F0 (Silver)"]
        EmojiResolve["resolveTrackerEmoji(pct)\\n>+0.05%: 🚀 (Rocket)\\n<-0.05%: 🚑 (Ambulance)\\nElse: ⚖️ (Scales)"]
        SegmentBuilder["buildSegments(progress, color)\\n3-Part Model with Midpoint Checkpoint"]
        
        RawQuote --> Calc
        RawQuote --> ColorResolve
        RawQuote --> EmojiResolve
        Calc --> SegmentBuilder
        ColorResolve --> SegmentBuilder
    end

    subgraph MobileIconFactory [":mobile PortfolioTrackerIconFactory"]
        IconCanvas["96x96 ARGB_8888 Canvas\\nCircular Color Fill + 5f White Stroke Ring"]
        EmojiDraw["Draw Emoji Centered via FontMetrics"]
        IconCompat["Icon.createWithBitmap()"]
        
        ColorResolve --> IconCanvas
        EmojiResolve --> EmojiDraw
        IconCanvas --> EmojiDraw --> IconCompat
    end

    subgraph NotificationManager [":mobile PortfolioLiveNotificationManager (Zero RemoteViews)"]
        Builder["Notification.Builder(context, CHANNEL_ID)\\ncontentView = null · bigContentView = null"]
        ProgressStyle["Notification.ProgressStyle()\\n.setProgress(progress)\\n.setProgressTrackerIcon(trackerIcon)\\n.setProgressPoints(Point(500, WHITE))"]
        AddSegments["spec.segments.forEach { addProgressSegment(it) }"]
        SamsungExtras["Bundle Extras Contract\\nandroid.ongoingActivityNoti.progressSegments\\nprogressSegments.icon · progressSegments.progressColor"]
        
        Builder --> ProgressStyle
        SegmentBuilder --> AddSegments
        IconCompat --> ProgressStyle
        AddSegments --> ProgressStyle
        ProgressStyle --> Builder
        SamsungExtras --> Builder
    end

    subgraph SystemSurfaces ["Target System Presentation Surfaces"]
        Android16["Android 16+ Live Activity & Shade\\n(Native System Ongoing Card)"]
        OneUI7["Samsung One UI 7 Ongoing Activity\\n(Native OngoingSeekBarCreator)"]
        
        Builder --> Android16
        Builder --> OneUI7
    end`,
  },
];

let mermaidInitialized = false;

export const SystemDiagrams: React.FC = () => {
  const [selectedId, setSelectedId] = useState<string>(DIAGRAMS[0].id);
  const [svgMarkup, setSvgMarkup] = useState<string>('');
  const [renderError, setRenderError] = useState<string | null>(null);
  const renderCounter = useRef(0);
  const baseId = useId().replace(/:/g, '');

  const activeDiagram = DIAGRAMS.find((d) => d.id === selectedId) ?? DIAGRAMS[0];

  useEffect(() => {
    let cancelled = false;

    if (!mermaidInitialized) {
      mermaid.initialize({
        startOnLoad: false,
        theme: 'dark',
        securityLevel: 'loose',
        flowchart: { useMaxWidth: true, htmlLabels: true, curve: 'basis' },
        sequence: { useMaxWidth: true },
        themeVariables: {
          darkMode: true,
          background: '#0a0a0a',
          primaryColor: '#0c4a6e',
          primaryTextColor: '#f5f5f5',
          primaryBorderColor: '#0284c7',
          lineColor: '#38bdf8',
          secondaryColor: '#1e1b4b',
          tertiaryColor: '#171717',
        },
      });
      mermaidInitialized = true;
    }

    const renderDiagram = async () => {
      try {
        setRenderError(null);
        renderCounter.current += 1;
        const uniqueId = `mermaid-${baseId}-${activeDiagram.id}-${renderCounter.current}`;
        const { svg } = await mermaid.render(uniqueId, activeDiagram.code);
        if (!cancelled) {
          setSvgMarkup(svg);
        }
      } catch (err) {
        if (!cancelled) {
          setRenderError(err instanceof Error ? err.message : 'Failed to render diagram');
        }
      }
    };

    renderDiagram();

    return () => {
      cancelled = true;
    };
  }, [activeDiagram, baseId]);

  return (
    <div className="space-y-6">
      {/* Diagram Selector Header */}
      <div className="bg-neutral-900/60 border border-neutral-800 rounded-2xl p-5 flex flex-col lg:flex-row lg:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 text-xs text-sky-400 font-semibold uppercase tracking-wider">
            <GitBranch className="w-3.5 h-3.5" />
            <span>Interactive System Diagrams</span>
          </div>
          <h2 className="text-lg font-bold text-white mt-0.5">{activeDiagram.title}</h2>
          <p className="text-xs text-neutral-400 mt-1">{activeDiagram.subtitle}</p>
        </div>

        <div className="flex flex-wrap items-center gap-1.5 bg-neutral-950 p-1 rounded-xl border border-neutral-800 text-xs shrink-0">
          {DIAGRAMS.map((diagram) => (
            <button
              key={diagram.id}
              onClick={() => setSelectedId(diagram.id)}
              className={`px-3.5 py-2 rounded-lg font-semibold transition-all cursor-pointer ${
                selectedId === diagram.id
                  ? 'bg-sky-600 text-white shadow-sm'
                  : 'text-neutral-400 hover:text-white'
              }`}
            >
              {diagram.badge}
            </button>
          ))}
        </div>
      </div>

      {/* Rendered Mermaid Diagram */}
      <div className="bg-neutral-950 border border-neutral-800 rounded-2xl p-4 sm:p-6 overflow-x-auto min-h-[380px] flex items-center justify-center">
        {renderError ? (
          <div className="text-xs text-rose-400 font-mono p-4">
            Failed to render diagram: {renderError}
          </div>
        ) : svgMarkup ? (
          <div
            className="w-full flex justify-center [&_svg]:max-w-full [&_svg]:h-auto"
            dangerouslySetInnerHTML={{ __html: svgMarkup }}
          />
        ) : (
          <div className="text-xs text-neutral-500">Rendering system diagram...</div>
        )}
      </div>

      {/* Optimization & Refactor Breakdown Cards */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <div className="bg-neutral-900/50 border border-neutral-800 rounded-xl p-5 space-y-2.5">
          <div className="flex items-center gap-2 text-sm font-bold text-white">
            <Cpu className="w-4 h-4 text-purple-400" />
            <span>KMP :shared + :shared-ui</span>
          </div>
          <p className="text-xs text-neutral-400 leading-relaxed">
            <code className="text-purple-300">:shared</code> holds <code className="text-purple-300">PortfolioRegistry</code> (37 holdings), <code className="text-purple-300">MarketUiStateBuilder</code> + enum states, and <code className="text-purple-300">SharedMarketClient</code>; <code className="text-purple-300">:shared-ui</code> shares Compose Multiplatform cards, Vico <code className="text-purple-300">3.3.1</code> charts, and Dark Mode tokens across Mobile, Desktop, iOS &amp; Web.
          </p>
        </div>

        <div className="bg-neutral-900/50 border border-neutral-800 rounded-xl p-5 space-y-2.5">
          <div className="flex items-center gap-2 text-sm font-bold text-white">
            <Network className="w-4 h-4 text-sky-400" />
            <span>Zero-Duplication Tokens &amp; DI</span>
          </div>
          <p className="text-xs text-neutral-400 leading-relaxed">
            <code className="text-sky-300">MarketWearDesignTokens</code> (<code className="text-sky-300">Palette</code>, <code className="text-sky-300">Dimens</code>, <code className="text-sky-300">TextSizes</code>, <code className="text-sky-300">Shapes</code>, <code className="text-sky-300">ItemKeys</code>) and Koin <code className="text-sky-300">4.0.0</code> (<code className="text-sky-300">sharedModule</code>, <code className="text-sky-300">mobileModule</code>, <code className="text-sky-300">wearModule</code>) eliminate per-platform theme/DI drift.
          </p>
        </div>

        <div className="bg-neutral-900/50 border border-neutral-800 rounded-xl p-5 space-y-2.5">
          <div className="flex items-center gap-2 text-sm font-bold text-white">
            <BatteryCharging className="w-4 h-4 text-emerald-400" />
            <span>Network, Battery &amp; UI Performance</span>
          </div>
          <p className="text-xs text-neutral-400 leading-relaxed">
            <code className="text-emerald-300">Mutex</code> request coalescing, <code className="text-emerald-300">Semaphore(6)</code> concurrency, <code className="text-emerald-300">5m/6h</code> core + <code className="text-emerald-300">2h</code> portfolio caching, plus Vico gesture/diff-animation disabling (<code className="text-emerald-300">scrollEnabled=false</code>) for jank-free Watch &amp; Mobile scrolling.
          </p>
        </div>
      </div>
    </div>
  );
};
