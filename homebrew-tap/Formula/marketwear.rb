class Marketwear < Formula
  desc "Kotlin Multiplatform Terminal UI for real-time portfolio & market monitoring"
  homepage "https://github.com/mohitb117/MarketWearWatch"
  url "https://github.com/mohitb117/MarketWearWatch/releases/download/v1.0.0/marketwear-cli-1.0.0.tar.gz"
  sha256 "86d2012b59e4af2c464f839ee6ab96565a69a57e99457183c693f3c9f35d3ef1"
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
