// swift-tools-version: 5.9
// Local copy of LiteRT-LM v0.20.0 Swift overlay.
// Using a local package reference instead of the remote SPM URL because the upstream
// package declares .unsafeFlags(["-Xlinker", "-all_load"]) in its linker settings,
// which SPM blocks for remote dependencies but allows for local packages.
// Source: https://github.com/google-ai-edge/LiteRT-LM (Apache 2.0)

import PackageDescription

let package = Package(
  name: "LiteRTLM",
  platforms: [
    .iOS(.v15),
    .macOS(.v12),
  ],
  products: [
    .library(
      name: "LiteRTLM",
      targets: ["LiteRTLM"]
    )
  ],
  targets: [
    .binaryTarget(
      name: "CLiteRTLM",
      url: "https://github.com/google-ai-edge/LiteRT-LM/releases/download/v0.20.0/CLiteRTLM.xcframework.zip",
      checksum: "ae6b2b2ea3e46964152110ad5bd64b754f39273add2eb4cc417bbbbd72c5e6e7"
    ),
    .target(
      name: "LiteRTLM",
      dependencies: ["CLiteRTLM"],
      path: "swift",
      linkerSettings: [
        .unsafeFlags(["-ObjC"])
      ]
    ),
  ]
)
