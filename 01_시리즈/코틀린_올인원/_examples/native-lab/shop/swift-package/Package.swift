// swift-tools-version: 6.0
import PackageDescription

// region package
let package = Package(
    name: "App",
    platforms: [.macOS(.v15)],
    dependencies: [.package(name: "Cafe", path: "../build/SwiftPackage/Debug")],
    targets: [
        .executableTarget(name: "App", dependencies: [.product(name: "CafeLibrary", package: "Cafe")]),
    ]
)
// endregion
