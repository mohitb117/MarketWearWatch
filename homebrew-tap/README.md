# Homebrew MarketWear Tap (`mohitb117/marketwear`)

Official Homebrew tap for **MarketWear** — Obsidian Terminal live portfolio tracking across macOS Dynamic Notch, Sonoma/Sequoia Desktop Widgets, and interactive Terminal UI (TUI).

---

## Quick Install

```bash
# 1. Tap the repository
brew tap mohitb117/marketwear

# 2. Install the macOS App & Desktop Widgets (Cask)
brew install --cask marketwear-island

# 3. Install the Interactive Terminal UI (CLI)
brew install marketwear
```

---

## Included Packages

### 1. `marketwear-island` (Cask)
Installs `/Applications/MarketWearIsland.app` on macOS 14.0+ (Sonoma/Sequoia).
- **Dynamic Notch Island**: Floats directly beneath MacBook Pro notch with compact, minimal, and expanded views.
- **Desktop & Notification Center Widgets**: Bundles `MarketWearDesktopWidget.appex` (WidgetKit) supporting Small, Medium, and Lock Screen/Accessory widgets.
- **Embedded KMP Daemon**: Transparently manages the local background state engine.

### 2. `marketwear` (Formula)
Installs the standalone `marketwear` CLI executable.
- **Interactive TUI**: Real-time ANSI truecolor dashboard with 50%-origin bipolar fluctuation gauge, Unicode sparklines (` ▂▃▅▆▇`), and dynamic tracker emojis (`🚀` for gain, `🚑` for loss, `⚖️` for flat).
- **Controls**:
  - `w`: Toggle weight mode (Normalized 100% vs. Raw Portfolio)
  - `r`: Request live quote refresh
  - `b`: Bull rally simulation
  - `p`: Bear pullback simulation
  - `d`: Default basket simulation
  - `q`: Quit and restore terminal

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

## Requirements
- macOS 14.0 (Sonoma) or macOS 15.0 (Sequoia)
- Java 17+ (e.g. `brew install openjdk@17`) for CLI TUI
