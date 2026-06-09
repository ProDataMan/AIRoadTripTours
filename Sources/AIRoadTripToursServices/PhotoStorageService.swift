import Foundation
import AIRoadTripToursCore

#if canImport(UIKit)
import UIKit
#endif

/// Result of a photo upload operation.
public struct PhotoUploadResult: Sendable {
    public let photoId: UUID
    public let primaryURL: URL // CDN URL or local file URL
    public let socialMediaURL: URL? // Instagram/social media URL
    public let thumbnailURL: URL?
    public let metadata: PhotoMetadata

    public init(
        photoId: UUID,
        primaryURL: URL,
        socialMediaURL: URL? = nil,
        thumbnailURL: URL? = nil,
        metadata: PhotoMetadata
    ) {
        self.photoId = photoId
        self.primaryURL = primaryURL
        self.socialMediaURL = socialMediaURL
        self.thumbnailURL = thumbnailURL
        self.metadata = metadata
    }
}

/// Metadata for photo storage and social media posting.
public struct PhotoMetadata: Sendable, Codable {
    public let userId: UUID
    public let poiId: UUID
    public let poiName: String
    public let location: GeoLocation
    public let caption: String?
    public let uploadedAt: Date
    public let category: POICategory

    public init(
        userId: UUID,
        poiId: UUID,
        poiName: String,
        location: GeoLocation,
        caption: String?,
        uploadedAt: Date,
        category: POICategory
    ) {
        self.userId = userId
        self.poiId = poiId
        self.poiName = poiName
        self.location = location
        self.caption = caption
        self.uploadedAt = uploadedAt
        self.category = category
    }

    /// Generates Instagram-style caption with metadata.
    public func generateSocialMediaCaption(username: String) -> String {
        var caption = "📍 \(poiName)\n"
        caption += "🎯 Contributed by @\(username) to AI Road Trip Tours\n"

        if let userCaption = self.caption, !userCaption.isEmpty {
            caption += "📸 \(userCaption)\n"
        }

        caption += "\n"
        caption += "#AIRoadTripTours "
        caption += "#POI_\(poiId.uuidString.prefix(8)) "
        caption += "#\(category.rawValue.replacingOccurrences(of: " ", with: "")) "
        caption += "#RoadTrip #Travel #Explore"

        return caption
    }

    /// Generates Instagram alt text with structured metadata.
    public func generateAltText() -> String {
        return """
        Photo of \(poiName). \
        POI ID: \(poiId.uuidString), \
        Coordinates: \(location.latitude),\(location.longitude), \
        Uploaded: \(uploadedAt.ISO8601Format())
        """
    }

    /// Generates hashtags for social media.
    public func generateHashtags() -> [String] {
        var tags = [
            "#AIRoadTripTours",
            "#POI_\(poiId.uuidString.prefix(8))",
            "#\(category.rawValue.replacingOccurrences(of: " ", with: ""))",
            "#RoadTrip",
            "#Travel",
            "#Explore"
        ]

        // Add location-based tags (would parse city/state from POI)
        // tags.append("#\(cityName)")
        // tags.append("#\(stateName)")

        return tags
    }
}

/// Protocol for photo storage backends (local, CDN, social media).
public protocol PhotoStorageService: Sendable {
    /// Uploads a photo and returns the result with URLs.
    func upload(photo: UserPhoto, imageData: Data, metadata: PhotoMetadata) async throws -> PhotoUploadResult

    /// Retrieves photo data from storage.
    func retrieve(photoId: UUID) async throws -> Data

    /// Deletes a photo from storage.
    func delete(photoId: UUID) async throws

    /// Checks if a photo exists in storage.
    func exists(photoId: UUID) async -> Bool

    /// Returns the storage type identifier.
    var storageType: PhotoStorageType { get }
}

/// Types of photo storage backends.
public enum PhotoStorageType: String, Sendable {
    case local = "local"
    case cloudCDN = "cloud_cdn"
    case socialMedia = "social_media"
    case hybrid = "hybrid"
}

/// Local file system photo storage implementation.
public actor LocalPhotoStorage: PhotoStorageService {
    public let storageType: PhotoStorageType = .local

    private let fileManager: FileManager
    private let baseDirectory: URL

    public init(fileManager: FileManager = .default) {
        self.fileManager = fileManager
        self.baseDirectory = fileManager.urls(for: .documentDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("UserPhotos", isDirectory: true)

        // Create directory if it doesn't exist
        try? fileManager.createDirectory(at: baseDirectory, withIntermediateDirectories: true)
    }

    public func upload(photo: UserPhoto, imageData: Data, metadata: PhotoMetadata) async throws -> PhotoUploadResult {
        let fileName = "\(photo.id.uuidString).jpg"
        let fileURL = baseDirectory.appendingPathComponent(fileName)

        try imageData.write(to: fileURL)

        // Generate thumbnail
        let thumbnailURL = try await generateThumbnail(from: imageData, photoId: photo.id)

        return PhotoUploadResult(
            photoId: photo.id,
            primaryURL: fileURL,
            socialMediaURL: nil,
            thumbnailURL: thumbnailURL,
            metadata: metadata
        )
    }

    public func retrieve(photoId: UUID) async throws -> Data {
        let fileName = "\(photoId.uuidString).jpg"
        let fileURL = baseDirectory.appendingPathComponent(fileName)

        guard fileManager.fileExists(atPath: fileURL.path) else {
            throw PhotoStorageError.photoNotFound(photoId: photoId)
        }

        return try Data(contentsOf: fileURL)
    }

    public func delete(photoId: UUID) async throws {
        let fileName = "\(photoId.uuidString).jpg"
        let fileURL = baseDirectory.appendingPathComponent(fileName)

        if fileManager.fileExists(atPath: fileURL.path) {
            try fileManager.removeItem(at: fileURL)
        }

        // Also delete thumbnail
        let thumbnailName = "\(photoId.uuidString)_thumb.jpg"
        let thumbnailURL = baseDirectory.appendingPathComponent(thumbnailName)
        if fileManager.fileExists(atPath: thumbnailURL.path) {
            try? fileManager.removeItem(at: thumbnailURL)
        }
    }

    public func exists(photoId: UUID) async -> Bool {
        let fileName = "\(photoId.uuidString).jpg"
        let fileURL = baseDirectory.appendingPathComponent(fileName)
        return fileManager.fileExists(atPath: fileURL.path)
    }

    private func generateThumbnail(from imageData: Data, photoId: UUID) async throws -> URL {
        #if canImport(UIKit)
        guard let image = UIImage(data: imageData) else {
            throw PhotoStorageError.invalidImageData
        }

        let thumbnailSize = CGSize(width: 300, height: 300)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1.0

        let renderer = UIGraphicsImageRenderer(size: thumbnailSize, format: format)
        let thumbnail = renderer.image { context in
            image.draw(in: CGRect(origin: .zero, size: thumbnailSize))
        }

        guard let thumbnailData = thumbnail.jpegData(compressionQuality: 0.7) else {
            throw PhotoStorageError.thumbnailGenerationFailed
        }

        let thumbnailName = "\(photoId.uuidString)_thumb.jpg"
        let thumbnailURL = baseDirectory.appendingPathComponent(thumbnailName)
        try thumbnailData.write(to: thumbnailURL)

        return thumbnailURL
        #else
        throw PhotoStorageError.unsupportedPlatform
        #endif
    }
}

/// Hybrid storage that combines local, CDN, and social media.
public actor HybridPhotoStorage: PhotoStorageService {
    public let storageType: PhotoStorageType = .hybrid

    private let localStorage: LocalPhotoStorage
    private let cloudStorage: (any PhotoStorageService)?
    private let socialMediaStorage: (any PhotoStorageService)?

    public init(
        localStorage: LocalPhotoStorage,
        cloudStorage: (any PhotoStorageService)? = nil,
        socialMediaStorage: (any PhotoStorageService)? = nil
    ) {
        self.localStorage = localStorage
        self.cloudStorage = cloudStorage
        self.socialMediaStorage = socialMediaStorage
    }

    public func upload(photo: UserPhoto, imageData: Data, metadata: PhotoMetadata) async throws -> PhotoUploadResult {
        // Always upload to local storage first
        let localResult = try await localStorage.upload(photo: photo, imageData: imageData, metadata: metadata)

        // TODO: Upload to cloud storage in background
        // TODO: Post to social media in background

        return localResult
    }

    public func retrieve(photoId: UUID) async throws -> Data {
        // Try local first
        if await localStorage.exists(photoId: photoId) {
            return try await localStorage.retrieve(photoId: photoId)
        }

        // TODO: Fallback to cloud storage
        throw PhotoStorageError.photoNotFound(photoId: photoId)
    }

    public func delete(photoId: UUID) async throws {
        // Delete from all storage backends
        try await localStorage.delete(photoId: photoId)
        // TODO: Delete from cloud storage
        // TODO: Delete from social media
    }

    public func exists(photoId: UUID) async -> Bool {
        await localStorage.exists(photoId: photoId)
    }
}

/// Errors related to photo storage operations.
public enum PhotoStorageError: Error, LocalizedError {
    case photoNotFound(photoId: UUID)
    case invalidImageData
    case thumbnailGenerationFailed
    case uploadFailed(reason: String)
    case deleteFailed(reason: String)
    case unsupportedPlatform

    public var errorDescription: String? {
        switch self {
        case .photoNotFound(let photoId):
            return "Photo not found: \(photoId)"
        case .invalidImageData:
            return "Invalid image data"
        case .thumbnailGenerationFailed:
            return "Failed to generate thumbnail"
        case .uploadFailed(let reason):
            return "Upload failed: \(reason)"
        case .deleteFailed(let reason):
            return "Delete failed: \(reason)"
        case .unsupportedPlatform:
            return "Photo operations not supported on this platform"
        }
    }
}
