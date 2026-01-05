import Foundation
import AIRoadTripToursCore

/// Persistent disk-based cache for POI images to minimize API calls across app sessions.
public actor ImageDiskCache {

    private let fileManager = FileManager.default
    private let cacheDirectory: URL
    private let maxCacheAge: TimeInterval = 30 * 24 * 60 * 60 // 30 days

    public init() throws {
        // Create cache directory in Caches folder
        let cachesDirectory = try fileManager.url(
            for: .cachesDirectory,
            in: .userDomainMask,
            appropriateFor: nil,
            create: true
        )

        self.cacheDirectory = cachesDirectory.appendingPathComponent("POIImageCache", isDirectory: true)

        // Create directory if it doesn't exist
        try fileManager.createDirectory(at: cacheDirectory, withIntermediateDirectories: true)

        print("📁 ImageDiskCache initialized at: \(cacheDirectory.path)")
    }

    // MARK: - Public Methods

    /// Stores a POI image in the disk cache.
    /// - Parameters:
    ///   - imageData: The image data to cache
    ///   - poiId: The POI's unique identifier
    ///   - imageIndex: Index of the image (for multiple images per POI)
    public func store(imageData: Data, for poiId: UUID, imageIndex: Int = 0) throws {
        let fileURL = cacheFileURL(for: poiId, imageIndex: imageIndex)
        try imageData.write(to: fileURL, options: .atomic)

        // Set file attributes to track creation time
        try fileManager.setAttributes(
            [.creationDate: Date()],
            ofItemAtPath: fileURL.path
        )

        print("💾 Cached image for POI \(poiId) (index: \(imageIndex))")
    }

    /// Retrieves a POI image from the disk cache.
    /// - Parameters:
    ///   - poiId: The POI's unique identifier
    ///   - imageIndex: Index of the image to retrieve
    /// - Returns: Cached image data if available and not expired
    public func retrieve(for poiId: UUID, imageIndex: Int = 0) -> Data? {
        let fileURL = cacheFileURL(for: poiId, imageIndex: imageIndex)

        guard fileManager.fileExists(atPath: fileURL.path) else {
            return nil
        }

        // Check if file is expired
        do {
            let attributes = try fileManager.attributesOfItem(atPath: fileURL.path)
            if let creationDate = attributes[.creationDate] as? Date {
                let age = Date().timeIntervalSince(creationDate)
                if age > maxCacheAge {
                    print("🗑️ Cache expired for POI \(poiId) (age: \(Int(age/86400)) days)")
                    try? fileManager.removeItem(at: fileURL)
                    return nil
                }
            }

            let data = try Data(contentsOf: fileURL)
            print("✅ Retrieved cached image for POI \(poiId) (index: \(imageIndex))")
            return data

        } catch {
            print("❌ Error retrieving cached image: \(error)")
            return nil
        }
    }

    /// Checks if an image exists in cache for a POI.
    /// - Parameters:
    ///   - poiId: The POI's unique identifier
    ///   - imageIndex: Index of the image to check
    /// - Returns: True if cached image exists and is not expired
    public func exists(for poiId: UUID, imageIndex: Int = 0) -> Bool {
        return retrieve(for: poiId, imageIndex: imageIndex) != nil
    }

    /// Returns the file URL for a cached image if it exists and is not expired.
    /// - Parameters:
    ///   - poiId: The POI's unique identifier
    ///   - imageIndex: Index of the image
    /// - Returns: File URL if cached image exists, nil otherwise
    public func fileURL(for poiId: UUID, imageIndex: Int = 0) -> URL? {
        let fileURL = cacheFileURL(for: poiId, imageIndex: imageIndex)

        guard fileManager.fileExists(atPath: fileURL.path) else {
            return nil
        }

        // Check if file is expired
        do {
            let attributes = try fileManager.attributesOfItem(atPath: fileURL.path)
            if let creationDate = attributes[.creationDate] as? Date {
                let age = Date().timeIntervalSince(creationDate)
                if age > maxCacheAge {
                    try? fileManager.removeItem(at: fileURL)
                    return nil
                }
            }

            return fileURL
        } catch {
            return nil
        }
    }

    /// Clears all cached images.
    public func clearAll() throws {
        let contents = try fileManager.contentsOfDirectory(at: cacheDirectory, includingPropertiesForKeys: nil)
        for url in contents {
            try fileManager.removeItem(at: url)
        }
        print("🗑️ Cleared all cached images")
    }

    /// Clears cached images for a specific POI.
    /// - Parameter poiId: The POI's unique identifier
    public func clear(for poiId: UUID) throws {
        let contents = try fileManager.contentsOfDirectory(at: cacheDirectory, includingPropertiesForKeys: nil)
        let prefix = poiId.uuidString

        for url in contents where url.lastPathComponent.hasPrefix(prefix) {
            try fileManager.removeItem(at: url)
        }
        print("🗑️ Cleared cached images for POI \(poiId)")
    }

    /// Clears expired cache entries (older than maxCacheAge).
    public func clearExpired() throws {
        let contents = try fileManager.contentsOfDirectory(at: cacheDirectory, includingPropertiesForKeys: [.creationDateKey])
        var clearedCount = 0

        for url in contents {
            let attributes = try fileManager.attributesOfItem(atPath: url.path)
            if let creationDate = attributes[.creationDate] as? Date {
                let age = Date().timeIntervalSince(creationDate)
                if age > maxCacheAge {
                    try fileManager.removeItem(at: url)
                    clearedCount += 1
                }
            }
        }

        print("🗑️ Cleared \(clearedCount) expired cache entries")
    }

    /// Returns the total size of the cache in bytes.
    public func cacheSize() throws -> Int64 {
        let contents = try fileManager.contentsOfDirectory(at: cacheDirectory, includingPropertiesForKeys: [.fileSizeKey])
        var totalSize: Int64 = 0

        for url in contents {
            let attributes = try fileManager.attributesOfItem(atPath: url.path)
            if let fileSize = attributes[.size] as? Int64 {
                totalSize += fileSize
            }
        }

        return totalSize
    }

    /// Returns cache statistics.
    public func statistics() throws -> CacheStatistics {
        let contents = try fileManager.contentsOfDirectory(at: cacheDirectory, includingPropertiesForKeys: [.fileSizeKey, .creationDateKey])
        var totalSize: Int64 = 0
        var expiredCount = 0

        for url in contents {
            let attributes = try fileManager.attributesOfItem(atPath: url.path)

            if let fileSize = attributes[.size] as? Int64 {
                totalSize += fileSize
            }

            if let creationDate = attributes[.creationDate] as? Date {
                let age = Date().timeIntervalSince(creationDate)
                if age > maxCacheAge {
                    expiredCount += 1
                }
            }
        }

        return CacheStatistics(
            totalEntries: contents.count,
            expiredEntries: expiredCount,
            totalSizeBytes: totalSize
        )
    }

    // MARK: - Private Methods

    private func cacheFileURL(for poiId: UUID, imageIndex: Int) -> URL {
        let filename = "\(poiId.uuidString)_\(imageIndex).jpg"
        return cacheDirectory.appendingPathComponent(filename)
    }
}

/// Statistics about the image cache.
public struct CacheStatistics: Sendable {
    public let totalEntries: Int
    public let expiredEntries: Int
    public let totalSizeBytes: Int64

    public var totalSizeMB: Double {
        Double(totalSizeBytes) / 1_048_576.0
    }

    public var description: String {
        """
        Cache Statistics:
        - Total Entries: \(totalEntries)
        - Expired Entries: \(expiredEntries)
        - Total Size: \(String(format: "%.2f", totalSizeMB)) MB
        """
    }
}
