// swift-tools-version: 6.0

import PackageDescription

let package = Package(
  name: "MaterializeKit",
  platforms: [
    .iOS(.v15),
  ],
  products: [
    .library(
      name: "MaterializeKit",
      targets: ["MaterializeKit"]
    ),
    .library(
      name: "MaterializeKitUI",
      targets: ["MaterializeKitUI"]
    ),
  ],
  targets: [
    .target(
      name: "MaterializeKit"
    ),
    .target(
      name: "MaterializeKitUI",
      dependencies: ["MaterializeKit"]
    ),
    .testTarget(
      name: "MaterializeKitTests",
      dependencies: [
        "MaterializeKit",
        "MaterializeKitUI",
      ]
    ),
  ]
)
