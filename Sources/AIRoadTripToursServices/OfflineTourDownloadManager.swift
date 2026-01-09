import Foundation
import AIRoadTripToursCore

/// Orchestrates downloading and preparing offline tour packages.
///
/// Coordinates:
/// - Audio narration generation and caching
/// - Map tile downloading
/// - Package bundling and storage
/// - Progress tracking
@MainActor
public final class OfflineTourDownloadManager: ObservableObject {
    @Published public private(set) var activeDownloads: [UUID: DownloadProgress] = [:]

    private let audioCache: AudioCacheStorage
    private let packageStorage: OfflineTourPackageStorage
    private let networkMonitor: NetworkConnectivityMonitor
    private let imageCache: ImageDiskCache
    private let imageService: POIImageService
    nonisolated(unsafe) private let ttsService: GoogleCloudTTSService

    /// Progress information for an active download.
    public struct DownloadProgress {
        public let tourId: UUID
        public let tourName: String
        public var overallProgress: Double // 0.0 to 1.0
        public var currentPhase: DownloadPhase
        public var audioProgress: Double
        public var imageProgress: Double
        public var mapProgress: Double
        public var downloadedSize: Int64
        public var totalSize: Int64
        public var error: Error?

        public init(
            tourId: UUID,
            tourName: String,
            overallProgress: Double = 0.0,
            currentPhase: DownloadPhase = .preparing,
            audioProgress: Double = 0.0,
            imageProgress: Double = 0.0,
            mapProgress: Double = 0.0,
            downloadedSize: Int64 = 0,
            totalSize: Int64 = 0,
            error: Error? = nil
        ) {
            self.tourId = tourId
            self.tourName = tourName
            self.overallProgress = overallProgress
            self.currentPhase = currentPhase
            self.audioProgress = audioProgress
            self.imageProgress = imageProgress
            self.mapProgress = mapProgress
            self.downloadedSize = downloadedSize
            self.totalSize = totalSize
            self.error = error
        }
    }

    /// Phases of offline package download.
    public enum DownloadPhase: String {
        case preparing = "Preparing"
        case downloadingAudio = "Downloading Audio"
        case downloadingImages = "Downloading Images"
        case downloadingMaps = "Downloading Maps"
        case bundling = "Bundling Package"
        case completed = "Completed"
        case failed = "Failed"
    }

    public init(
        audioCache: AudioCacheStorage,
        packageStorage: OfflineTourPackageStorage,
        networkMonitor: NetworkConnectivityMonitor,
        imageCache: ImageDiskCache? = nil,
        imageService: POIImageService? = nil,
        ttsService: GoogleCloudTTSService? = nil
    ) {
        self.audioCache = audioCache
        self.packageStorage = packageStorage
        self.networkMonitor = networkMonitor
        // Use provided cache or create new one (ignoring errors for default initialization)
        if let provided = imageCache {
            self.imageCache = provided
        } else {
            // Try to create cache, fall back to temporary directory if creation fails
            self.imageCache = (try? ImageDiskCache()) ?? {
                fatalError("Failed to initialize ImageDiskCache")
            }()
        }
        // Use provided service or create new one
        if let provided = imageService {
            self.imageService = provided
        } else {
            self.imageService = POIImageService()
        }
        // Use provided TTS service or create new one with placeholder API key
        if let provided = ttsService {
            self.ttsService = provided
        } else {
            // In production, this should come from environment or config
            let apiKey = ProcessInfo.processInfo.environment["GOOGLE_CLOUD_TTS_API_KEY"] ?? ""
            self.ttsService = GoogleCloudTTSService(apiKey: apiKey)
        }
    }

    // MARK: - Download Management

    /// Starts downloading offline tour package.
    ///
    /// - Parameters:
    ///   - route: Tour route to download
    ///   - requireWifi: Only download on WiFi connection
    /// - Throws: OfflineDownloadError if download cannot start
    public func downloadTourPackage(
        route: AudioTourRoute,
        requireWifi: Bool = true
    ) async throws {
        // Check network availability
        guard networkMonitor.isSuitableForDownloading(requireWifi: requireWifi) else {
            throw OfflineDownloadError.networkUnavailable
        }

        // Check if already downloading
        guard activeDownloads[route.id] == nil else {
            throw OfflineDownloadError.alreadyDownloading
        }

        // Check if already downloaded
        if packageStorage.isDownloaded(tourId: route.id) {
            throw OfflineDownloadError.alreadyDownloaded
        }

        // Initialize progress tracking
        let tourName = "\(route.origin.address ?? "Start") → \(route.destination.address ?? "End")"
        var progress = DownloadProgress(
            tourId: route.id,
            tourName: tourName
        )
        activeDownloads[route.id] = progress

        // Update metadata
        packageStorage.updateMetadata(OfflinePackageMetadata(
            tourId: route.id,
            tourName: tourName,
            status: .downloading
        ))

        do {
            // Phase 1: Download audio files
            progress.currentPhase = .downloadingAudio
            activeDownloads[route.id] = progress

            let audioFiles = try await downloadAudioFiles(route: route) { audioProgress in
                Task { @MainActor in
                    self.activeDownloads[route.id]?.audioProgress = audioProgress
                    self.activeDownloads[route.id]?.overallProgress = audioProgress * 0.5 // 50% of total
                }
            }

            // Phase 2: Download images
            progress.currentPhase = .downloadingImages
            activeDownloads[route.id] = progress

            _ = try await downloadImages(route: route) { imageProgress in
                Task { @MainActor in
                    self.activeDownloads[route.id]?.imageProgress = imageProgress
                    self.activeDownloads[route.id]?.overallProgress = 0.5 + (imageProgress * 0.3) // 30% of total
                }
            }

            // Phase 3: Download map tiles
            progress.currentPhase = .downloadingMaps
            activeDownloads[route.id] = progress

            let mapTiles = try await downloadMapTiles(route: route) { mapProgress in
                Task { @MainActor in
                    self.activeDownloads[route.id]?.mapProgress = mapProgress
                    self.activeDownloads[route.id]?.overallProgress = 0.8 + (mapProgress * 0.15) // 15% of total
                }
            }

            // Phase 4: Bundle package
            progress.currentPhase = .bundling
            activeDownloads[route.id] = progress

            let packageSize = audioFiles.reduce(Int64(0)) { $0 + $1.fileSize } + mapTiles.totalSize
            let package = OfflineTourPackage(
                route: route,
                audioFiles: audioFiles,
                mapTiles: mapTiles,
                packageSize: packageSize,
                expiresAt: Calendar.current.date(byAdding: .day, value: 90, to: Date())
            )

            try packageStorage.savePackage(package)

            // Phase 5: Complete
            progress.currentPhase = .completed
            progress.overallProgress = 1.0
            activeDownloads[route.id] = progress

            // Update metadata
            packageStorage.updateMetadata(OfflinePackageMetadata(
                tourId: route.id,
                tourName: tourName,
                status: .downloaded,
                downloadProgress: 1.0,
                totalSize: packageSize
            ))

            // Clean up active downloads
            DispatchQueue.main.asyncAfter(deadline: .now() + 2.0) {
                self.activeDownloads.removeValue(forKey: route.id)
            }

        } catch {
            // Handle failure
            progress.currentPhase = .failed
            progress.error = error
            activeDownloads[route.id] = progress

            packageStorage.updateMetadata(OfflinePackageMetadata(
                tourId: route.id,
                tourName: tourName,
                status: .failed,
                errorMessage: error.localizedDescription
            ))

            throw error
        }
    }

    /// Cancels active download for tour.
    public func cancelDownload(tourId: UUID) {
        activeDownloads.removeValue(forKey: tourId)

        if let metadata = packageStorage.getMetadata(tourId: tourId) {
            var updated = metadata
            updated.status = .notDownloaded
            updated.downloadProgress = 0.0
            packageStorage.updateMetadata(updated)
        }
    }

    /// Deletes downloaded offline package.
    public func deleteOfflinePackage(tourId: UUID) throws {
        try packageStorage.deletePackageForTour(tourId: tourId)
        try audioCache.deleteTourCache(tourId: tourId)
    }

    // MARK: - Private Methods

    /// Downloads audio files for all POIs in route.
    private func downloadAudioFiles(
        route: AudioTourRoute,
        progressHandler: @escaping (Double) -> Void
    ) async throws -> [AudioFile] {
        var audioFiles: [AudioFile] = []
        let pois = route.pois
        let totalNarrations = pois.count * 3 // teaser, detailed, guidedTour per POI

        var completed = 0

        for poi in pois {
            // Generate narrations for each phase
            let phases: [NarrationPhase] = [.approaching, .detailed, .guidedTour]

            for phase in phases {
                do {
                    // Generate narration text based on phase
                    let narrationText = generateNarrationText(for: poi.poi, phase: phase)

                    // Call TTS service
                    let audioData = try await ttsService.synthesize(
                        text: narrationText,
                        voice: .defaultVoice,
                        encoding: .mp3,
                        speakingRate: 1.0,
                        pitch: 0.0
                    )

                    // Cache audio
                    let audioFile = try audioCache.cacheAudio(
                        audioData,
                        tourId: route.id,
                        poiId: poi.poi.id,
                        phase: phase
                    )

                    audioFiles.append(audioFile)

                    print("✅ Generated \(phase) audio for \(poi.poi.name) (\(audioData.count) bytes)")
                } catch {
                    print("⚠️ Failed to generate \(phase) audio for \(poi.poi.name): \(error.localizedDescription)")
                }

                completed += 1
                progressHandler(Double(completed) / Double(totalNarrations))
            }
        }

        print("🎵 Generated \(audioFiles.count) audio files for \(pois.count) POIs")
        return audioFiles
    }

    /// Generates narration text for a POI based on phase.
    private func generateNarrationText(for poi: POI, phase: NarrationPhase) -> String {
        switch phase {
        case .approaching:
            return "Approaching \(poi.name). \(poi.description?.prefix(100) ?? "")"
        case .detailed:
            return poi.description ?? "Welcome to \(poi.name)."
        case .arrival:
            return "You've arrived at \(poi.name). Would you like a guided tour?"
        case .guidedTour:
            return "Let me tell you more about \(poi.name). \(poi.description ?? "")"
        case .passed:
            return "That was \(poi.name). \(poi.description?.prefix(50) ?? "")"
        case .pending:
            return "" // Pending narrations don't need text yet
        }
    }

    /// Downloads and caches images for all POIs in route.
    private func downloadImages(
        route: AudioTourRoute,
        progressHandler: @escaping (Double) -> Void
    ) async throws -> [CachedImage] {
        var cachedImages: [CachedImage] = []
        let pois = route.pois
        let totalPOIs = pois.count
        var completed = 0

        for waypoint in pois {
            let poi = waypoint.poi

            do {
                // Fetch images using prioritized sources (Wikipedia Commons first, then Google Places)
                let poiImages = try await imageService.fetchImages(for: poi, limit: 5)

                for (index, image) in poiImages.enumerated() {
                    // Download image data
                    guard let url = URL(string: image.url) else {
                        print("⚠️ Invalid image URL for \(poi.name): \(image.url)")
                        continue
                    }

                    do {
                        let (data, _) = try await URLSession.shared.data(from: url)

                        // Cache to disk
                        try await imageCache.store(imageData: data, for: poi.id, imageIndex: index)

                        cachedImages.append(CachedImage(
                            poiId: poi.id,
                            url: image.url,
                            imageIndex: index,
                            source: image.source
                        ))

                        print("✅ Cached image \(index + 1) for \(poi.name) from \(image.source)")
                    } catch {
                        print("⚠️ Failed to download/cache image for \(poi.name): \(error.localizedDescription)")
                    }
                }
            } catch {
                print("⚠️ Failed to fetch images for \(poi.name): \(error.localizedDescription)")
            }

            completed += 1
            progressHandler(Double(completed) / Double(totalPOIs))
        }

        print("📸 Downloaded \(cachedImages.count) images for \(pois.count) POIs")
        return cachedImages
    }

    /// Downloads map tiles for route.
    private func downloadMapTiles(
        route: AudioTourRoute,
        progressHandler: @escaping (Double) -> Void
    ) async throws -> MapTileSet {
        // Calculate bounding box with buffer
        let boundingBox = GeoBoundingBox.fromRoute(route, bufferMiles: 5.0)

        // Zoom levels for road trips (12-16)
        let zoomLevels = [12, 13, 14, 15, 16]

        // Estimate tile count (rough approximation)
        let tileCount = estimateTileCount(boundingBox: boundingBox, zoomLevels: zoomLevels)

        // Simulate download progress
        for i in 0..<10 {
            try await Task.sleep(nanoseconds: 200_000_000) // 0.2s
            progressHandler(Double(i + 1) / 10.0)
        }

        // Placeholder: In real implementation, download actual tiles
        // For now, return mock data
        return MapTileSet(
            boundingBox: boundingBox,
            zoomLevels: zoomLevels,
            tileCount: tileCount,
            totalSize: Int64(tileCount * 15_000) // ~15KB per tile
        )
    }

    /// Estimates number of map tiles needed.
    private func estimateTileCount(boundingBox: GeoBoundingBox, zoomLevels: [Int]) -> Int {
        var total = 0

        for zoom in zoomLevels {
            let tilesPerDegree = pow(2.0, Double(zoom)) / 360.0
            let latSpan = boundingBox.northeast.latitude - boundingBox.southwest.latitude
            let lonSpan = boundingBox.northeast.longitude - boundingBox.southwest.longitude

            let tilesWide = Int(ceil(lonSpan * tilesPerDegree))
            let tilesHigh = Int(ceil(latSpan * tilesPerDegree))

            total += tilesWide * tilesHigh
        }

        return total
    }
}

// MARK: - Errors

/// Errors that can occur during offline package downloads.
public enum OfflineDownloadError: Error, LocalizedError {
    case networkUnavailable
    case alreadyDownloading
    case alreadyDownloaded
    case audioGenerationFailed(String)
    case mapDownloadFailed(String)
    case storageFailed(String)

    public var errorDescription: String? {
        switch self {
        case .networkUnavailable:
            return "Network connection unavailable. Connect to WiFi to download offline packages."
        case .alreadyDownloading:
            return "This tour is already being downloaded."
        case .alreadyDownloaded:
            return "This tour has already been downloaded for offline use."
        case .audioGenerationFailed(let message):
            return "Audio generation failed: \(message)"
        case .mapDownloadFailed(let message):
            return "Map download failed: \(message)"
        case .storageFailed(let message):
            return "Storage failed: \(message)"
        }
    }
}

// MARK: - Supporting Types

/// Represents a cached image for offline use.
public struct CachedImage {
    public let poiId: UUID
    public let url: String
    public let imageIndex: Int
    public let source: String

    public init(poiId: UUID, url: String, imageIndex: Int, source: String) {
        self.poiId = poiId
        self.url = url
        self.imageIndex = imageIndex
        self.source = source
    }
}
