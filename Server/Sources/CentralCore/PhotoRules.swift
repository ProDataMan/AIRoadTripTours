import Foundation

/// Rules for sight photos. Design: docs/features/COMMUNITY_DETAILS.md.
public enum PhotoStatus: String, Codable, Sendable, CaseIterable {
    /// Waiting for a moderator. Only the author and moderators can see it.
    case inReview = "in_review"
    case approved
    /// Rejected photos keep their record; the image itself is deleted.
    case rejected
}

public enum PhotoSetting: String, Codable, Sendable {
    case inside, outside
}

public enum PhotoRules {
    /// The upload terms the uploader accepted. Raise it when the wording changes.
    /// Version 1: "You took this photo, and you allow AI Road Trip Tours to show it to other travelers
    /// and to use it in 3-D reconstructions of this place."
    public static let licenseVersion = 1
    public static let maximumBytes = 5 * 1024 * 1024
    public static let maximumPixelsPerSide = 4096
    public static let uploadsPerDay = 20
    public static let reportsToHide = 3
    public static let maximumCaptionLength = 200
}

/// Reads JPEG structure and removes metadata, so a photo never reveals where or on what device it was taken.
public enum JPEGSanitizer {
    public struct Result: Sendable, Equatable {
        public let bytes: [UInt8]
        public let width: Int
        public let height: Int
    }

    /// Returns the image without EXIF, XMP, IPTC, comments or anything after its end, or nil if it isn't a complete JPEG.
    /// Keeps the segments that affect how it looks: JFIF, the ICC color profile and Adobe's color transform.
    public static func sanitize(_ input: [UInt8]) -> Result? {
        guard input.count > 4, input[0] == 0xFF, input[1] == 0xD8 else { return nil }
        var output: [UInt8] = [0xFF, 0xD8]
        output.reserveCapacity(input.count)
        var size: (width: Int, height: Int)?
        var sawScan = false
        var i = 2

        while true {
            // A marker is 0xFF, optional 0xFF fill bytes, then the code.
            guard i < input.count, input[i] == 0xFF else { return nil }
            while i < input.count, input[i] == 0xFF { i += 1 }
            guard i < input.count else { return nil }
            let marker = input[i]
            i += 1

            if marker == 0xD9 {
                guard sawScan, let size, size.width > 0, size.height > 0 else { return nil }
                output += [0xFF, 0xD9]
                return Result(bytes: output, width: size.width, height: size.height)
            }

            guard i + 1 < input.count else { return nil }
            let length = Int(input[i]) << 8 | Int(input[i + 1])
            guard length >= 2, i + length <= input.count else { return nil }
            let segment = input[i..<(i + length)]
            let payload = segment.dropFirst(2)
            i += length

            let isFrameHeader = (0xC0...0xCF).contains(marker) && ![0xC4, 0xC8, 0xCC].contains(marker)
            if isFrameHeader {
                guard payload.count >= 5 else { return nil }
                let p = Array(payload.prefix(5))
                size = (width: Int(p[3]) << 8 | Int(p[4]), height: Int(p[1]) << 8 | Int(p[2]))
            }

            if keeps(marker: marker, payload: payload) {
                output += [0xFF, marker]
                output += segment
            }

            if marker == 0xDA {
                sawScan = true
                // Compressed data runs to the next real marker (not a stuffed zero or a restart marker).
                let start = i
                while true {
                    guard i + 1 < input.count else { return nil }
                    if input[i] == 0xFF, input[i + 1] != 0x00, !(0xD0...0xD7).contains(input[i + 1]) { break }
                    i += 1
                }
                output += input[start..<i]
            }
        }
    }

    private static func keeps(marker: UInt8, payload: ArraySlice<UInt8>) -> Bool {
        switch marker {
        case 0xE0: return payload.starts(with: Array("JFIF\0".utf8))
        case 0xE2: return payload.starts(with: Array("ICC_PROFILE\0".utf8))
        case 0xEE: return payload.starts(with: Array("Adobe".utf8))
        case 0xE1...0xEF, 0xFE: return false
        default: return true
        }
    }
}
