#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
DIST_DIR="$ROOT_DIR/dist"
HOMEBREW_DIR="$DIST_DIR/homebrew"
VERSION="1.0.0"

echo "=== Packaging MarketWear Homebrew Release v${VERSION} ==="
mkdir -p "$DIST_DIR" "$HOMEBREW_DIR/Casks" "$HOMEBREW_DIR/Formula"

# 1. Build macOS App Bundle (including WidgetKit Desktop Extension)
echo "Building macOS application bundle..."
cd "$ROOT_DIR/android-wear-app"
./macosApp/build_and_run_macos.sh --build-only

APP_BUNDLE="$ROOT_DIR/android-wear-app/macosApp/build/MarketWearIsland.app"
ZIP_FILE="$DIST_DIR/MarketWearIsland-v${VERSION}.zip"

echo "Archiving MarketWearIsland.app to ${ZIP_FILE}..."
rm -f "$ZIP_FILE"
(cd "$ROOT_DIR/android-wear-app/macosApp/build" && zip -q -r -y "$ZIP_FILE" "MarketWearIsland.app")

# 2. Build Kotlin Multiplatform CLI Distribution
echo "Building KMP CLI distribution..."
cd "$ROOT_DIR/android-wear-app"
./gradlew :desktop:packageCliDistribution

CLI_TAR="$DIST_DIR/marketwear-cli-${VERSION}.tar.gz"

# 3. Calculate SHA256 Checksums
CASK_SHA256="$(shasum -a 256 "$ZIP_FILE" | awk '{print $1}')"
CLI_SHA256="$(shasum -a 256 "$CLI_TAR" | awk '{print $1}')"

echo "MarketWearIsland.zip SHA256: ${CASK_SHA256}"
echo "marketwear-cli.tar.gz SHA256: ${CLI_SHA256}"

# 4. Generate Casks/marketwear-island.rb
cat > "$HOMEBREW_DIR/Casks/marketwear-island.rb" << EOF
cask "marketwear-island" do
  version "${VERSION}"
  sha256 "${CASK_SHA256}"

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
EOF

# 5. Generate Formula/marketwear.rb
cat > "$HOMEBREW_DIR/Formula/marketwear.rb" << EOF
class Marketwear < Formula
  desc "Kotlin Multiplatform Terminal UI for real-time portfolio & market monitoring"
  homepage "https://github.com/mohitb117/MarketWearWatch"
  url "https://github.com/mohitb117/MarketWearWatch/releases/download/v${VERSION}/marketwear-cli-${VERSION}.tar.gz"
  sha256 "${CLI_SHA256}"
  license "Apache-2.0"

  depends_on "openjdk@17"

  def install
    libexec.install Dir["*"]
    chmod 0755, "#{libexec}/bin/marketwear"
    bin.install_symlink "#{libexec}/bin/marketwear"
  end

  test do
    system "#{bin}/marketwear", "--version"
  end
end
EOF

# Copy generated tap files to repository homebrew-tap/
mkdir -p "$ROOT_DIR/homebrew-tap/Casks" "$ROOT_DIR/homebrew-tap/Formula"
cp "$HOMEBREW_DIR/Casks/marketwear-island.rb" "$ROOT_DIR/homebrew-tap/Casks/marketwear-island.rb"
cp "$HOMEBREW_DIR/Formula/marketwear.rb" "$ROOT_DIR/homebrew-tap/Formula/marketwear.rb"

echo "=== Homebrew packaging complete! ==="
echo "Artifacts generated in: ${DIST_DIR}"
echo "Homebrew Tap formulas synced to: ${ROOT_DIR}/homebrew-tap"
