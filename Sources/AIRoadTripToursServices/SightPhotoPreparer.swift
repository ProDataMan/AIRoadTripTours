import Foundation
import ImageIO
import UniformTypeIdentifiers

/// A photo ready to upload: upright, at most 2048 pixels per side, with no metadata inside the file.
/// Where and when it was taken is kept beside the image, so the uploader can choose whether to share it.
@available(iOS 17.0, macOS 14.0, *)
public struct PreparedSightPhoto: Sendable {
    public let jpeg: Data
    public var latitude: Double?
    public var longitude: Double?
    /// Compass direction the camera faced, 0–360.
    public var heading: Double?
    public var takenAt: Date?
    public var device: String?

    public init(jpeg: Data) { self.jpeg = jpeg }
}

@available(iOS 17.0, macOS 14.0, *)
public enum SightPhotoPreparer {
    public static let maximumPixelsPerSide = 2048

    /// Returns nil when the data isn't an image this device can read.
    public static func prepare(_ data: Data) -> PreparedSightPhoto? {
        guard let source = CGImageSourceCreateWithData(data as CFData, nil),
              let image = CGImageSourceCreateThumbnailAtIndex(source, 0, [
                  kCGImageSourceCreateThumbnailFromImageAlways: true,
                  kCGImageSourceCreateThumbnailWithTransform: true,
                  kCGImageSourceThumbnailMaxPixelSize: maximumPixelsPerSide,
              ] as CFDictionary) else { return nil }

        let output = NSMutableData()
        guard let destination = CGImageDestinationCreateWithData(output, UTType.jpeg.identifier as CFString, 1, nil) else { return nil }
        CGImageDestinationAddImage(destination, image, [kCGImageDestinationLossyCompressionQuality: 0.8] as CFDictionary)
        guard CGImageDestinationFinalize(destination) else { return nil }

        var photo = PreparedSightPhoto(jpeg: output as Data)
        let properties = CGImageSourceCopyPropertiesAtIndex(source, 0, nil) as? [CFString: Any] ?? [:]
        if let gps = properties[kCGImagePropertyGPSDictionary] as? [CFString: Any] {
            if let lat = gps[kCGImagePropertyGPSLatitude] as? Double, let lon = gps[kCGImagePropertyGPSLongitude] as? Double {
                photo.latitude = gps[kCGImagePropertyGPSLatitudeRef] as? String == "S" ? -lat : lat
                photo.longitude = gps[kCGImagePropertyGPSLongitudeRef] as? String == "W" ? -lon : lon
            }
            photo.heading = gps[kCGImagePropertyGPSImgDirection] as? Double
        }
        if let exif = properties[kCGImagePropertyExifDictionary] as? [CFString: Any],
           let text = exif[kCGImagePropertyExifDateTimeOriginal] as? String {
            let formatter = DateFormatter()
            formatter.locale = Locale(identifier: "en_US_POSIX")
            formatter.dateFormat = "yyyy:MM:dd HH:mm:ss"
            if let offset = exif[kCGImagePropertyExifOffsetTimeOriginal] as? String {
                formatter.dateFormat = "yyyy:MM:dd HH:mm:ssxxx"
                photo.takenAt = formatter.date(from: text + offset)
            } else {
                photo.takenAt = formatter.date(from: text)
            }
        }
        if let tiff = properties[kCGImagePropertyTIFFDictionary] as? [CFString: Any] {
            photo.device = tiff[kCGImagePropertyTIFFModel] as? String
        }
        return photo
    }
}
