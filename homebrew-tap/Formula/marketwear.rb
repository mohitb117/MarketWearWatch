class Marketwear < Formula
  desc "Kotlin Multiplatform Terminal UI for real-time portfolio & market monitoring"
  homepage "https://github.com/mohitb117/MarketWearWatch"
  url "https://github.com/mohitb117/MarketWearWatch/releases/download/v1.0.0/marketwear-cli-1.0.0.tar.gz"
  sha256 "ae9b556746e0521fa8ecc146c6b5250d12bb3200cccd9e5a367f509290e340b4"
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
