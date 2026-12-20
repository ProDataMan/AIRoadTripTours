// swift-tools-version: 6.0
import PackageDescription

// CentralAPI: one small Vapor service shared by the owner's prototype apps.
// Each app gets its own route group (`/roadtrip/v1/...`) and table prefix; users, auth and XP are shared.
let package = Package(
    name: "CentralAPI",
    platforms: [
        .macOS(.v14),
    ],
    dependencies: [
        .package(url: "https://github.com/vapor/vapor.git", from: "4.110.0"),
        .package(url: "https://github.com/vapor/fluent.git", from: "4.12.0"),
        .package(url: "https://github.com/vapor/fluent-postgres-driver.git", from: "2.10.0"),
        .package(url: "https://github.com/vapor/fluent-sqlite-driver.git", from: "4.8.0"),
    ],
    targets: [
        // Pure rules (no Vapor), so they are quick to test and easy to share with the iOS app later.
        .target(
            name: "CentralCore"
        ),
        .executableTarget(
            name: "CentralAPI",
            dependencies: [
                "CentralCore",
                .product(name: "Vapor", package: "vapor"),
                .product(name: "Fluent", package: "fluent"),
                .product(name: "FluentPostgresDriver", package: "fluent-postgres-driver"),
                .product(name: "FluentSQLiteDriver", package: "fluent-sqlite-driver"),
            ]
        ),
        .testTarget(
            name: "CentralAPITests",
            dependencies: [
                "CentralAPI",
                "CentralCore",
                .product(name: "XCTVapor", package: "vapor"),
            ]
        ),
    ]
)
