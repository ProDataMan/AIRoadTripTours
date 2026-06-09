import Foundation
import AIRoadTripToursCore

/// Storage manager for POI narrations.
@MainActor
public final class NarrationStorage {
    private let userDefaults: UserDefaults
    private let encoder = JSONEncoder()
    private let decoder = JSONDecoder()

    private enum Keys {
        static let narrations = "savedNarrations"
    }

    public init(userDefaults: UserDefaults = .standard) {
        self.userDefaults = userDefaults
    }

    /// Loads all saved narrations.
    public func loadNarrations() -> [POINarration] {
        guard let data = userDefaults.data(forKey: Keys.narrations) else {
            return []
        }

        do {
            return try decoder.decode([POINarration].self, from: data)
        } catch {
            print("Error loading narrations: \(error)")
            return []
        }
    }

    /// Saves narrations to storage.
    public func saveNarrations(_ narrations: [POINarration]) {
        do {
            let data = try encoder.encode(narrations)
            userDefaults.set(data, forKey: Keys.narrations)
        } catch {
            print("Error saving narrations: \(error)")
        }
    }

    /// Adds a new narration.
    public func addNarration(_ narration: POINarration) {
        var narrations = loadNarrations()
        narrations.append(narration)
        saveNarrations(narrations)
    }

    /// Updates an existing narration.
    public func updateNarration(_ narration: POINarration) {
        var narrations = loadNarrations()
        if let index = narrations.firstIndex(where: { $0.id == narration.id }) {
            narrations[index] = narration
            saveNarrations(narrations)
        }
    }

    /// Deletes a narration.
    public func deleteNarration(_ narration: POINarration) {
        var narrations = loadNarrations()
        narrations.removeAll { $0.id == narration.id }
        saveNarrations(narrations)
    }

    /// Gets narrations within a date range.
    public func getNarrationsInRange(startDate: Date, endDate: Date) -> [POINarration] {
        loadNarrations().filter { narration in
            narration.generatedAt >= startDate && narration.generatedAt <= endDate
        }
    }

    /// Clears all narrations.
    public func clearAll() {
        userDefaults.removeObject(forKey: Keys.narrations)
    }
}
