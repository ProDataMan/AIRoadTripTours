import Foundation
import AIRoadTripToursCore

/// Service for enriching POI descriptions using xAI when descriptions are missing or inadequate.
@available(iOS 17.0, macOS 14.0, *)
public actor POIDescriptionEnrichmentService {

    private let xaiService: XAIService

    public init(xaiService: XAIService = XAIService()) {
        self.xaiService = xaiService
    }

    /// Enriches a single POI with AI-generated description if needed.
    ///
    /// - Parameter poi: POI to enrich
    /// - Returns: POI with enriched description, or original if enrichment not needed or failed
    public func enrichPOI(_ poi: POI) async -> POI {
        // Check if POI needs description enrichment
        guard needsEnrichment(poi) else {
            return poi
        }

        // Generate description using xAI
        do {
            let description = try await xaiService.generatePOIDescription(for: poi)
            print("✅ Generated description for \(poi.name): \(description.prefix(50))...")

            // Update POI with generated description
            return POI(
                id: poi.id,
                name: poi.name,
                description: isDescriptionAddressOnly(poi.description) || poi.description == nil
                    ? description
                    : poi.description,
                fullDescription: description,
                category: poi.category,
                location: poi.location,
                tags: poi.tags,
                distance: poi.distance,
                images: poi.images
            )
        } catch {
            print("⚠️ Failed to generate description for \(poi.name): \(error.localizedDescription)")
            return poi
        }
    }

    /// Enriches multiple POIs in parallel.
    ///
    /// - Parameter pois: Array of POIs to enrich
    /// - Returns: Array of enriched POIs
    public func enrichPOIs(_ pois: [POI]) async -> [POI] {
        await withTaskGroup(of: POI.self) { group in
            for poi in pois {
                group.addTask {
                    await self.enrichPOI(poi)
                }
            }

            var enrichedPOIs: [POI] = []
            for await enrichedPOI in group {
                enrichedPOIs.append(enrichedPOI)
            }

            return enrichedPOIs
        }
    }

    // MARK: - Private Helpers

    /// Determines if a POI needs description enrichment.
    private func needsEnrichment(_ poi: POI) -> Bool {
        // Already has a good fullDescription
        if let fullDesc = poi.fullDescription, !fullDesc.isEmpty, fullDesc.count >= 50 {
            return false
        }

        // No description at all
        if poi.description == nil || poi.description?.isEmpty == true {
            return true
        }

        // Very short description (likely not useful)
        if let desc = poi.description, desc.count < 20 {
            return true
        }

        // Description is just an address (common for Google Places)
        if isDescriptionAddressOnly(poi.description) {
            return true
        }

        return false
    }

    /// Checks if description appears to be just an address.
    private func isDescriptionAddressOnly(_ description: String?) -> Bool {
        guard let description = description else { return false }

        let addressIndicators = [
            "street", "avenue", "road", "blvd", "boulevard", "drive", "lane",
            "st ", " st,", "ave ", " ave,", "rd ", " rd,",
            ", ", " #", "suite", "unit"
        ]

        let lowerDescription = description.lowercased()

        // If description contains multiple address indicators and is short, it's likely just an address
        let indicatorCount = addressIndicators.filter { lowerDescription.contains($0) }.count

        return indicatorCount >= 2 && description.count < 100
    }
}
