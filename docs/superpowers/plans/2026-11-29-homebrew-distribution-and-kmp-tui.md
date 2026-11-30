# Homebrew Distribution & KMP Terminal UI (TUI) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Provide a production-ready Homebrew distribution tap (`Casks/marketwear-island.rb` and `Formula/marketwear.rb`) and an interactive Kotlin Multiplatform Terminal UI (`marketwear tui` / `:desktop:runTui`) with real-time ANSI dashboard, Unicode sparklines, and unified bipolar progress gauge with tracker emojis.

**Architecture:** The `:desktop` module is extended with a pure-KMP ANSI/Unicode terminal dashboard renderer and interactive runner that consumes `MarketDashboardState` via HTTP bridge or in-memory fallback. An automated packaging script builds macOS App/Widget bundles and CLI tarballs, computes SHA256 checksums, and generates ready-to-publish Homebrew Tap formulas.

**Tech Stack:** Kotlin Multiplatform (JVM), ANSI/VT100 escape codes, Gradle Application distribution, Apple Swift / AppKit / WidgetKit, Homebrew Ruby DSL.

**Spec:** [docs/superpowers/specs/2026-11-29-homebrew-distribution-and-kmp-tui.md](file:///Users/mohitb117/workspaces/MarketWearWatch/docs/superpowers/specs/2026-11-29-homebrew-distribution-and-kmp-tui.md)

---

## Global Constraints

- Never use arrow ASCII (`↗`, `↘`, `↑`, `↓`, `→`); all trend directions must use tracker emojis (`🚀` for positive, `🚑` for negative, `⚖️` for flat/balanced).
- Terminal UI must gracefully degrade between truecolor (24-bit) and 256-color terminals.
- TUI interactive loop must cleanly enter and leave the terminal alternate screen buffer (`\u001b[?1049h` / `\u001b[?1049l`) and restore cursor visibility on exit or `SIGINT`.
- All packaging paths must remain deterministic and verifyable via automated test.

---

## Review Focus

1. **Terminal formatting glitches**: Line wraps or off-by-one errors when rendering wide gauges across varying terminal widths.
2. **Signal handling / Terminal state corruption**: Exiting with `Ctrl+C` leaving terminal cursor hidden or in raw mode.
3. **Bridge disconnect resilience**: TUI continuing to operate smoothly with cached/fallback state if `http://127.0.0.1:49172` stops responding.
4. **Homebrew formula audit**: Ruby syntax validity for both Homebrew Cask and Formula DSL.
5. **WidgetKit inclusion**: Ensuring `MarketWearDesktopWidget.appex` is preserved and code-signed inside `MarketWearIsland.app/Contents/PlugIns/` within the distributed zip.

---

## Tasks

### Task 1: Terminal UI ANSI & Bipolar Gauge Engine
**Files to create/modify:**
- `android-wear-app/desktop/src/desktopMain/kotlin/com/marketwear/desktop/tui/TerminalDashboardRenderer.kt`
- `android-wear-app/desktop/src/desktopTest/kotlin/com/marketwear/desktop/tui/TerminalDashboardRendererTest.kt`

- [ ] Write failing unit test in `TerminalDashboardRendererTest.kt` validating:
  - Unicode sparkline generation from price arrays.
  - 50%-centered bipolar gauge formatting with baseline tick, progress fill, and dynamic emojis (`🚀`, `🚑`, `⚖️`).
  - Terminal card framing and ANSI color styling.
- [ ] Run `./gradlew :desktop:desktopTest` to confirm test failures.
- [ ] Implement `TerminalDashboardRenderer.kt`:
  - `renderSparkline(values: List<Double>, width: Int): String`
  - `renderBipolarGauge(spec: PortfolioLiveUpdateSpec, width: Int): String`
  - `renderDashboard(state: MarketDashboardState, width: Int = 80, height: Int = 24): String`
- [ ] Re-run `./gradlew :desktop:desktopTest` to confirm all tests pass.
- [ ] Commit: `feat(tui): implement ANSI terminal dashboard and bipolar gauge renderer`

---

### Task 2: Interactive KMP TUI Runner & Gradle Application Setup
**Files to create/modify:**
- `android-wear-app/desktop/src/desktopMain/kotlin/com/marketwear/desktop/tui/TerminalInteractiveRunner.kt`
- `android-wear-app/desktop/src/desktopMain/kotlin/com/marketwear/desktop/Main.kt`
- `android-wear-app/desktop/build.gradle.kts`

- [ ] Implement `TerminalInteractiveRunner.kt`:
  - Alternate screen buffer management (`\u001b[?1049h` / `\u001b[?1049l`).
  - Cursor visibility controls (`\u001b[?25l` / `\u001b[?25h`).
  - Shutdown hook to guarantee terminal state restoration on `Ctrl+C`.
  - Non-blocking stdin key poller: `w` for weight toggle, `r` for refresh, `q` for exit.
  - HTTP polling from `http://127.0.0.1:49172/state` with automatic fallback to local `MarketUiStateBuilder` simulation.
  - Non-interactive one-shot frame mode (`--smoke-test` / `--snapshot`) for headless verification.
- [ ] Update `Main.kt` to route `--tui` and `--tui-snapshot` flags to `TerminalInteractiveRunner`.
- [ ] Configure `desktop/build.gradle.kts` with `runTui` task and application distribution (`installDist` / start scripts for `marketwear`).
- [ ] Verify execution with `./gradlew :desktop:runTui --args="--tui-snapshot"`.
- [ ] Commit: `feat(tui): add interactive terminal runner and gradle runTui task`

---

### Task 3: Homebrew Packaging Automation Script
**Files to create/modify:**
- `scripts/package_homebrew.sh`
- `android-wear-app/build.gradle.kts` (if needed for root distribution task)

- [ ] Create `scripts/package_homebrew.sh` with bash strict mode (`set -euo pipefail`):
  - Builds `MarketWearIsland.app` bundle via `macosApp/build_and_run_macos.sh --build-only`.
  - Zips the app bundle into `dist/MarketWearIsland-v1.0.0.zip`.
  - Builds the TUI CLI via `./gradlew :desktop:installDist` and packages `dist/marketwear-cli-1.0.0.tar.gz`.
  - Calculates SHA256 checksums using `shasum -a 256`.
  - Generates `dist/homebrew/Casks/marketwear-island.rb` and `dist/homebrew/Formula/marketwear.rb` injecting the real SHA256 hashes.
- [ ] Make executable (`chmod +x scripts/package_homebrew.sh`).
- [ ] Run `scripts/package_homebrew.sh` and verify generated archives and checksums.
- [ ] Commit: `feat(distribution): add automated Homebrew packaging script`

---

### Task 4: Homebrew Tap Repository & Documentation
**Files to create/modify:**
- `homebrew-tap/Casks/marketwear-island.rb`
- `homebrew-tap/Formula/marketwear.rb`
- `homebrew-tap/README.md`
- `README.md`
- `android-wear-app/README.md`

- [ ] Create `homebrew-tap/` with production-grade Cask, Formula, and tap documentation explaining:
  - `brew tap mohitb117/marketwear`
  - `brew install --cask marketwear-island` (App + Dynamic Island + Widgets)
  - `brew install marketwear` (Terminal UI)
- [ ] Update root `README.md` and `android-wear-app/README.md` with:
  - macOS Desktop & Widget installation via Homebrew.
  - Terminal UI launch commands (`brew install marketwear` or `./gradlew :desktop:runTui`).
  - Terminal screenshots / ASCII preview.
- [ ] Commit: `docs(homebrew): add homebrew tap template and updated platform guides`

---

### Task 5: End-to-End Verification & Audit
- [ ] Run all unit tests: `./gradlew :desktop:desktopTest :shared:desktopTest :shared-ui:desktopTest`.
- [ ] Verify TUI snapshot output renders correctly with zero ASCII arrows and proper dynamic emojis.
- [ ] Test interactive TUI briefly (`./gradlew :desktop:runTui --args="--tui-snapshot"`).
- [ ] Validate generated Homebrew Ruby files using ruby syntax check (`ruby -c`).
- [ ] Push commits to branch `feat/unify-ui-watch-tile-consolidate-progress-gauge` updating PR #22.
