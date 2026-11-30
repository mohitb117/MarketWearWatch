cask "marketwear-island" do
  version "1.0.0"
  sha256 "1c5f486a52c559c38bb1691e8078006c9878a4098511fdce56baddb94d225ac2"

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
