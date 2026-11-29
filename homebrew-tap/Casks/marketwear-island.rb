cask "marketwear-island" do
  version "1.0.0"
  sha256 "5bfcd4226fde8a567ae7295e5113f38db276d2be53b0ec1be6a69ab350678cc7"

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
