import Foundation
import AIRoadTripToursCore

/// Automatically caches tour content as it's played during online tours.
///
/// This manager intercepts tour playback and automatically caches:
/// - Audio narrations as they're generated/played
/// - POI images as they're viewed
/// - POI data and descriptions
///
/// This reduces future costs and network requirements by building an offline
/// cache during online playback, making tours available offline without
/// explicit download requests.
@MainActor
public final class AutoCachingTourPlaybackManager: ObservableObject {
    private let audioCache: AudioCacheStorage
    private let imageCache: ImageDiskCache
    private let packageStorage: OfflineTourPackageStorage
    private let imageService: POIImageService
    nonisolated(unsafe) private let ttsService: GoogleCloudTTSService

    /// Tracks which tours have been cached during playback.
    @Published public private(set) var cachedTours: Set<UUID> = []

    /// Statistics about automatic caching.
    public struct CacheStatistics {
        public var audioFilesCached: Int = 0
        public var imagesCached: Int = 0
        public var totalBytesCached: Int64 = 0

        public init() {}
    }

    @Published public private(set) var statistics = CacheStatistics()

    public init(
        audioCache: AudioCacheStorage,
        imageCache: ImageDiskCache,
        packageStorage: OfflineTourPackageStorage,
        imageService: POIImageService,
        ttsService: GoogleCloudTTSService
    ) {
        self.audioCache = audioCache
        self.imageCache = imageCache
        self.packageStorage = packageStorage
        self.imageService = imageService
        self.ttsService = ttsService
    }

    // MARK: - Auto-Caching Methods

    /// Caches narration audio for a POI during online playback.
    ///
    /// Called automatically when narration is played. Generates audio via TTS
    /// and caches it for offline use.
    ///
    /// - Parameters:
    ///   - narration: Narration to cache
    ///   - tourId: ID of the tour being played
    ///   - poiId: ID of the POI
    ///   - phase: Narration phase
    public func cacheNarration(
        _ narration: Narration,
        tourId: UUID,
        poiId: UUID,
        phase: NarrationPhase
    ) async {
        do {
            // Generate audio via TTS
            let audioData = try await ttsService.synthesize(
                text: narration.content,
                voice: .defaultVoice,
                encoding: .mp3,
                speakingRate: 1.0,
                pitch: 0.0
            )

            // Cache the audio
            let audioFile = try audioCache.cacheAudio(
                audioData,
                tourId: tourId,
                poiId: poiId,
                phase: phase
            )

            // Update statistics
            statistics.audioFilesCached += 1
            statistics.totalBytesCached += audioFile.fileSize

            print("✅ Auto-cached \(phase) narration for POI \(poiId) (\(audioData.count) bytes)")

        } catch {
            print("⚠️ Failed to auto-cache narration: \(error.localizedDescription)")
        }
    }

    /// Caches images for a POI during online viewing.
    ///
    /// Called automatically when POI details are viewed. Fetches and caches
    /// images for offline use.
    ///
    /// - Parameters:
    ///   - poi: POI whose images should be cached
    ///   - tourId: ID of the tour being played
    public func cachePOIImages(
        _ poi: POI,
        tourId: UUID
    ) async {
        do {
            // Fetch images using prioritized sources
            let poiImages = try await imageService.fetchImages(for: poi, limit: 5)

            for (index, image) in poiImages.enumerated() {
                do {
                    // Download image data
                    guard let url = URL(string: image.url) else {
                        print("⚠️ Invalid image URL: \(image.url)")
                        continue
                    }

                    let (data, _) = try await URLSession.shared.data(from: url)

                    // Cache to disk
                    try await imageCache.store(imageData: data, for: poi.id, imageIndex: index)

                    // Update statistics
                    statistics.imagesCached += 1
                    statistics.totalBytesCached += Int64(data.count)

                    print("✅ Auto-cached image \(index + 1) for \(poi.name) from \(image.source)")

                } catch {
                    print("⚠️ Failed to auto-cache image \(index + 1): \(error.localizedDescription)")
                }
            }

        } catch {
            print("⚠️ Failed to fetch images for auto-caching: \(error.localizedDescription)")
        }
    }

    /// Marks a tour as having cached content available.
    ///
    /// Called after sufficient content has been cached during playback
    /// to make the tour usable offline.
    ///
    /// - Parameter tourId: ID of the tour to mark as cached
    public func markTourAsCached(_ tourId: UUID) {
        cachedTours.insert(tourId)

        // Update package metadata to indicate partial caching
        packageStorage.updateMetadata(OfflinePackageMetadata(
            tourId: tourId,
            tourName: "Auto-cached Tour",
            status: .downloaded,
            downloadProgress: 1.0,
            totalSize: statistics.totalBytesCached
        ))

        print("📦 Marked tour \(tourId) as auto-cached")
    }

    /// Checks if a tour has been auto-cached during playback.
    ///
    /// - Parameter tourId: Tour ID to check
    /// - Returns: True if the tour has cached content
    public func isTourCached(_ tourId: UUID) -> Bool {
        return cachedTours.contains(tourId) || packageStorage.isDownloaded(tourId: tourId)
    }

    /// Resets caching statistics.
    public func resetStatistics() {
        statistics = CacheStatistics()
    }
}

// MARK: - Convenience Extensions

extension AutoCachingTourPlaybackManager {
    /// Auto-caches all three narration phases for a POI.
    ///
    /// - Parameters:
    ///   - poi: POI to cache narrations for
    ///   - tourId: ID of the tour being played
    ///   - narrations: Map of phases to narration content
    public func cacheAllNarrationsForPOI(
        _ poi: POI,
        tourId: UUID,
        narrations: [NarrationPhase: Narration]
    ) async {
        for (phase, narration) in narrations {
            await cacheNarration(
                narration,
                tourId: tourId,
                poiId: poi.id,
                phase: phase
            )
        }
    }

    /// Auto-caches complete POI content (images + narrations).
    ///
    /// - Parameters:
    ///   - poi: POI to cache
    ///   - tourId: ID of the tour being played
    ///   - narrations: Map of phases to narration content
    public func cachePOIContent(
        _ poi: POI,
        tourId: UUID,
        narrations: [NarrationPhase: Narration]
    ) async {
        // Cache images in background
        Task {
            await cachePOIImages(poi, tourId: tourId)
        }

        // Cache narrations
        await cacheAllNarrationsForPOI(poi, tourId: tourId, narrations: narrations)
    }
}
