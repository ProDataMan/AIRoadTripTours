import CoreGraphics
import Foundation
import ImageIO
import Testing
import UniformTypeIdentifiers
@testable import AIRoadTripToursServices

@Suite("Sight photo preparation")
struct SightPhotoPreparerTests {

    private func makeJPEG(width: Int, height: Int, properties: [CFString: Any]) throws -> Data {
        let context = try #require(CGContext(
            data: nil, width: width, height: height, bitsPerComponent: 8, bytesPerRow: 0,
            space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
        ))
        context.setFillColor(CGColor(red: 0.2, green: 0.5, blue: 0.8, alpha: 1))
        context.fill(CGRect(x: 0, y: 0, width: width, height: height))
        let image = try #require(context.makeImage())
        let output = NSMutableData()
        let destination = try #require(CGImageDestinationCreateWithData(output, UTType.jpeg.identifier as CFString, 1, nil))
        CGImageDestinationAddImage(destination, image, properties as CFDictionary)
        #expect(CGImageDestinationFinalize(destination))
        return output as Data
    }

    @Test("Shrinks, turns upright and moves location out of the file")
    func prepares() throws {
        let data = try makeJPEG(width: 3000, height: 1500, properties: [
            kCGImagePropertyOrientation: 6, // rotated 90°
            kCGImagePropertyGPSDictionary: [
                kCGImagePropertyGPSLatitude: 37.8, kCGImagePropertyGPSLatitudeRef: "N",
                kCGImagePropertyGPSLongitude: 122.4, kCGImagePropertyGPSLongitudeRef: "W",
            ] as [CFString: Any],
        ])

        let photo = try #require(SightPhotoPreparer.prepare(data))
        #expect(abs(try #require(photo.latitude) - 37.8) < 0.001)
        #expect(abs(try #require(photo.longitude) + 122.4) < 0.001)

        let source = try #require(CGImageSourceCreateWithData(photo.jpeg as CFData, nil))
        let properties = try #require(CGImageSourceCopyPropertiesAtIndex(source, 0, nil) as? [CFString: Any])
        #expect(properties[kCGImagePropertyGPSDictionary] == nil)
        #expect(properties[kCGImagePropertyPixelWidth] as? Int == 1024)
        #expect(properties[kCGImagePropertyPixelHeight] as? Int == 2048)
    }

    @Test("Rejects data that isn't an image")
    func rejectsOtherData() {
        #expect(SightPhotoPreparer.prepare(Data("not a photo".utf8)) == nil)
    }
}
