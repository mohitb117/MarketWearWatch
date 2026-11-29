class Marketwear < Formula
  desc "Kotlin Multiplatform Terminal UI for real-time portfolio & market monitoring"
  homepage "https://github.com/mohitb117/MarketWearWatch"
  url "https://github.com/mohitb117/MarketWearWatch/releases/download/v1.0.0/marketwear-cli-1.0.0.tar.gz"
  sha256 "393b88e38abb1ddcd39e10054f763ef42218dcf5b7ae11a0ff1cc8f3e40f3452"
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
