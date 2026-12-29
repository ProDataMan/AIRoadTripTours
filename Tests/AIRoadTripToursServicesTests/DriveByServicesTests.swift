import Testing
import Foundation
@testable import AIRoadTripToursCore
@testable import AIRoadTripToursServices

@Suite("Wikipedia landmark classifier", .tags(.small))
struct WikipediaLandmarkClassifierTests {

    @Test("Keeps things you can see from a car")
    func keepsLandmarks() {
        #expect(WikipediaLandmarkClassifier.classify(title: "Golden Gate Bridge", description: "Suspension bridge in San Francisco, California")?.tags.contains("bridge") == true)
        #expect(WikipediaLandmarkClassifier.classify(title: "Mount Tamalpais", description: "Peak in Marin County, California")?.category == .scenic)
        #expect(WikipediaLandmarkClassifier.classify(title: "Palace of Fine Arts", description: "Monumental structure in San Francisco")?.category == .historicSite)
        #expect(WikipediaLandmarkClassifier.classify(title: "Hoover Dam", description: "Dam on the Colorado River")?.tags.contains("dam") == true)
    }

    @Test("Skips streets, towns, schools and companies")
    func skipsNoise() {
        #expect(WikipediaLandmarkClassifier.classify(title: "Lombard Street", description: "Street in San Francisco, California") == nil)
        #expect(WikipediaLandmarkClassifier.classify(title: "Sausalito, California", description: "City in Marin County, California") == nil)
        #expect(WikipediaLandmarkClassifier.classify(title: "Galileo Academy", description: "Public high school in San Francisco") == nil)
        #expect(WikipediaLandmarkClassifier.classify(title: "Amsterdam Tower Records", description: "Record company") == nil)
    }
}

@Suite("Standard narration text", .tags(.small))
struct StandardNarrationTextTests {

    @Test("Prompt forbids trip-specific references so the story can be reused")
    func promptIsDirectionNeutral() {
        let poi = POI(name: "Palace of Fine Arts", category: .historicSite, location: GeoLocation(latitude: 37.8, longitude: -122.4))
        let prompt = StandardNarrationProvider.prompt(for: poi, reference: "The Palace of Fine Arts is a monumental structure…")
        #expect(prompt.contains("Do not mention left or right"))
        #expect(prompt.contains("Palace of Fine Arts"))
        #expect(prompt.contains("Reference (Wikipedia)"))
    }

    @Test("Trims long reference text on a sentence boundary")
    func trims() {
        let text = String(repeating: "One two three four five. ", count: 60)
        let trimmed = StandardNarrationProvider.trim(text, maxWords: 50)
        #expect(trimmed.hasSuffix("."))
        #expect(trimmed.split(separator: " ").count <= 50)
    }
}
