# MarketWear Homebrew Distribution & KMP Terminal UI (TUI) Design Spec

## 1. Executive Summary

This specification outlines the architecture and implementation for:
1. **Homebrew Distribution**: A dedicated tap (`mohitb117/homebrew-marketwear`) providing both a Homebrew Cask (`marketwear-island`) for the macOS App & WidgetKit desktop extension, and a Homebrew Formula (`marketwear`) for the Terminal UI (TUI).
2. **KMP Terminal UI (TUI)**: A terminal-native dashboard built on Kotlin Multiplatform (`:desktop`) that renders the Obsidian Terminal design system in ANSI/Unicode, including real-time Unicode sparklines, the 50%-origin bipolar fluctuation gauge with dynamic tracker emojis (`🚀`, `🚑`, `⚖️`), and interactive key controls.
3. **macOS Widget Integration**: Seamless onboarding for macOS Sonoma/Sequoia desktop widgets installed via Homebrew Cask.

---

## 2. Architecture & Data Flow

```mermaid
flowchart TD
    subgraph Homebrew Tap ["Homebrew Tap (mohitb117/homebrew-marketwear)"]
        Cask["Cask: marketwear-island.rb"]
        Formula["Formula: marketwear.rb"]
    end

    subgraph macOS System ["macOS System"]
        AppsDir["/Applications/MarketWearIsland.app"]
        WidgetEx["PlugIns/MarketWearDesktopWidget.appex"]
        CLIBin["/opt/homebrew/bin/marketwear"]
    end

    subgraph Runtime Backend ["KMP Shared Engine / Bridge"]
        Bridge["Headless KMP Bridge (127.0.0.1:49172/state)"]
        DirectEngine["Embedded MarketViewModel (Fallback)"]
    end

    subgraph Surfaces ["Surfaces"]
        TUI["Terminal UI (Interactive ANSI Console)"]
        Notch["Dynamic Island Notch Bar"]
        DesktopWidget["macOS Notification Center / Desktop Widget"]
    end

    Cask --> AppsDir
    AppsDir --> WidgetEx
    Formula --> CLIBin
    CLIBin --> TUI

    AppsDir --> Notch
    WidgetEx --> DesktopWidget

    TUI -->|HTTP poll /state| Bridge
    TUI -.->|Offline fallback| DirectEngine
    Notch -->|HTTP poll /state| Bridge
    DesktopWidget -->|Read /tmp cache| Bridge
```

---

## 3. Terminal UI (TUI) Design & Layout

The TUI mirrors the Obsidian Terminal visual aesthetic in standard terminals (xterm-256color and truecolor):

```text
 ╔══════════════════════════════════════════════════════════════════════════════════════╗
 ║  MARKETWEAR PORTFOLIO TERMINAL                     [LIVE: 127.0.0.1:49172]  11:45:12 ║
 ╚══════════════════════════════════════════════════════════════════════════════════════╝

  PORTFOLIO SCORE                                  MODE: NORMALIZED (100.0 BASELINE)
  100.84  🚀 +0.84% (Today)                        Raw (59.41%): 100.50 (+0.50%)
  Range: 99.94 – 100.84                            Holdings Active: 37 / 37

  BIPOLAR FLUCTUATION GAUGE
  -25%       -5%      -1%        100.0         +1%      +5%      +25%
  ├──────────┼────────┼────────────┼───────────┼────────┼──────────┤
  [░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░|🚀██░░░░░░░░░░░░░░░░░░░░░░░░░░░░]

  DAY INTRADAY SPARKLINE
  100.84 ┤          ╭╮  ╭─╮
  100.50 ┤      ╭──╯ ╰──╯ ╰───
  100.00 ┼──────╯             (100.0 Morning Baseline)
   99.94 ┤  ╭──╯
         └───────────────────────────────────────────────────────────
          09:30      11:00      12:30      14:00      15:30    16:00
          Spark:  ▂ ▃▅▄▆▇▆██

  MARKET BENCHMARKS
  ┌──────────────┬──────────────┬──────────────┬──────────────┐
  │ S&P 500      │ NASDAQ 100   │ DOW JONES    │ RUSSELL 2000 │
  │ 5,985.42     │ 21,110.15    │ 44,280.10    │ 2,340.50     │
  │ 🚀 +0.38%    │ 🚑 -0.21%    │ 🚀 +0.45%    │ 🚀 +0.12%    │
  └──────────────┴──────────────┴──────────────┴──────────────┘

  KEYS: [w] Toggle Weight Mode  [r] Refresh  [q] Quit
```

### 3.1 Key Specifications
- **Bipolar Gauge**:
  - Center origin at 50% represents `100.0` morning baseline.
  - Log-scaled ticks at ±1%, ±5%, ±25%.
  - Positive gain fills rightward in green (`#00E676` / ANSI 82).
  - Negative loss fills leftward in red (`#FF1744` / ANSI 196).
  - Active position marked with dynamic tracker emoji:
    - `🚀` for gain (> +0.05%)
    - `🚑` for loss (< -0.05%)
    - `⚖️` for flat/balanced (±0.05%)
- **Data Source**:
  - Primary: Connects to local headless bridge `http://127.0.0.1:49172/state`.
  - Fallback: Direct KMP in-memory state engine (`MarketDashboardState`) with simulated ticks when bridge is stopped.
- **Controls**:
  - `w`: dispatches `TOGGLE_WEIGHT_MODE`
  - `r`: dispatches `REFRESH_DATA`
  - `q` / `Ctrl+C`: gracefully exits and restores terminal cursor

---

## 4. Homebrew Distribution Design

### 4.1 Repository Layout (`mohitb117/homebrew-marketwear`)
```text
homebrew-marketwear/
├── README.md
├── Casks/
│   └── marketwear-island.rb
└── Formula/
    └── marketwear.rb
```

### 4.2 Cask Specification (`marketwear-island.rb`)
```ruby
cask "marketwear-island" do
  version "1.0.0"
  sha256 "<SHA256_HASH>"

  url "https://github.com/mohitb117/MarketWearWatch/releases/download/v#{version}/MarketWearIsland-v#{version}.zip"
  name "MarketWear Island"
  desc "Obsidian Terminal live portfolio notch & desktop widgets for macOS"
  homepage "https://github.com/mohitb117/MarketWearWatch"

  depends_on macos: ">= :sonoma"

  app "MarketWearIsland.app"

  zap trash: [
    "/tmp/marketwear_island_state.json",
    "/tmp/marketwear_headless_bridge.log",
  ]
end
```

### 4.3 Formula Specification (`marketwear.rb`)
```ruby
class Marketwear < Formula
  desc "Kotlin Multiplatform Terminal UI for real-time portfolio & market monitoring"
  homepage "https://github.com/mohitb117/MarketWearWatch"
  url "https://github.com/mohitb117/MarketWearWatch/releases/download/v1.0.0/marketwear-tui-1.0.0.tar.gz"
  sha256 "<SHA256_HASH>"
  license "Apache-2.0"

  depends_on "openjdk@17"

  def install
    libexec.install Dir["*"]
    bin.install_symlink "#{libexec}/bin/marketwear"
  end

  test do
    system "#{bin}/marketwear", "--version"
  end
end
```

### 4.4 Automated Packaging Script (`scripts/package_homebrew.sh`)
- Builds `MarketWearIsland.app` and bundles it into `dist/MarketWearIsland-v1.0.0.zip`.
- Assembles KMP CLI application via `./gradlew :desktop:installDist` into `dist/marketwear-tui-1.0.0.tar.gz`.
- Generates SHA-256 hashes and writes ready-to-use Cask & Formula files in `dist/homebrew/`.

---

## 5. Verification & Testing Strategy

1. **TUI Automated Test**:
   - Verify ANSI rendering logic and log-linear bipolar gauge mapping with unit tests.
   - Test emoji tracker positioning on both positive, negative, and flat states.
2. **Terminal Interactive Smoke Test**:
   - Run `./gradlew :desktop:runTui` (or `marketwear`) and confirm clean ANSI formatting, no flicker, and correct key handling.
3. **Packaging Verification**:
   - Run `scripts/package_homebrew.sh` and verify archive integrity, checksums, and `brew audit` compatibility.
4. **WidgetKit Discovery**:
   - Confirm macOS detects `MarketWearDesktopWidget.appex` when installed via Cask target.
