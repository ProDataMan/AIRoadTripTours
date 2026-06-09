import Foundation
import CoreLocation
import AIRoadTripToursCore

/// Manages geofences (CLCircularRegion monitoring) for automatic POI narration triggers.
///
/// Geofences provide system-level location monitoring that works even when the app
/// is suspended, enabling seamless narration triggers as users approach POIs.
@MainActor
public class GeofencingManager: NSObject, ObservableObject {

    /// Delegate for handling geofence events.
    public weak var delegate: GeofencingManagerDelegate?

    private let locationManager = CLLocationManager()
    private var activeGeofences: Set<String> = []

    public override init() {
        super.init()
        locationManager.delegate = self
    }

    /// Sets up geofences for a list of POIs along a tour route.
    ///
    /// Creates three geofence radii for each POI:
    /// - Teaser zone: ~2 miles (triggers approaching narration)
    /// - Detailed zone: ~0.5 miles (triggers detailed narration)
    /// - Arrival zone: ~500 feet (triggers arrival prompt)
    ///
    /// - Parameter pois: List of POIs to create geofences for
    /// - Throws: GeofencingError if setup fails
    public func setupGeofencesForTour(pois: [POI]) throws {
        // Clear existing geofences
        removeAllGeofences()

        #if os(iOS)
        guard locationManager.authorizationStatus == .authorizedAlways ||
              locationManager.authorizationStatus == .authorizedWhenInUse else {
            throw GeofencingError.permissionDenied
        }
        #else
        guard locationManager.authorizationStatus == .authorizedAlways else {
            throw GeofencingError.permissionDenied
        }
        #endif

        for poi in pois {
            // Teaser zone: ~2 miles (3200 meters)
            let teaserRegion = CLCircularRegion(
                center: CLLocationCoordinate2D(
                    latitude: poi.location.latitude,
                    longitude: poi.location.longitude
                ),
                radius: 3200, // meters
                identifier: "\(poi.id)_teaser"
            )
            teaserRegion.notifyOnEntry = true
            teaserRegion.notifyOnExit = false

            // Detailed zone: ~0.5 miles (800 meters)
            let detailedRegion = CLCircularRegion(
                center: CLLocationCoordinate2D(
                    latitude: poi.location.latitude,
                    longitude: poi.location.longitude
                ),
                radius: 800, // meters
                identifier: "\(poi.id)_detailed"
            )
            detailedRegion.notifyOnEntry = true
            detailedRegion.notifyOnExit = false

            // Arrival zone: ~500 feet (150 meters)
            let arrivalRegion = CLCircularRegion(
                center: CLLocationCoordinate2D(
                    latitude: poi.location.latitude,
                    longitude: poi.location.longitude
                ),
                radius: 150, // meters
                identifier: "\(poi.id)_arrival"
            )
            arrivalRegion.notifyOnEntry = true
            arrivalRegion.notifyOnExit = false

            // Exit zone: detect when user leaves POI
            let exitRegion = CLCircularRegion(
                center: CLLocationCoordinate2D(
                    latitude: poi.location.latitude,
                    longitude: poi.location.longitude
                ),
                radius: 300, // meters
                identifier: "\(poi.id)_exit"
            )
            exitRegion.notifyOnEntry = false
            exitRegion.notifyOnExit = true

            // Start monitoring regions
            locationManager.startMonitoring(for: teaserRegion)
            locationManager.startMonitoring(for: detailedRegion)
            locationManager.startMonitoring(for: arrivalRegion)
            locationManager.startMonitoring(for: exitRegion)

            activeGeofences.insert(teaserRegion.identifier)
            activeGeofences.insert(detailedRegion.identifier)
            activeGeofences.insert(arrivalRegion.identifier)
            activeGeofences.insert(exitRegion.identifier)
        }

        print("✅ Set up \(activeGeofences.count) geofences for \(pois.count) POIs")
    }

    /// Removes all active geofences.
    public func removeAllGeofences() {
        for region in locationManager.monitoredRegions {
            locationManager.stopMonitoring(for: region)
        }
        activeGeofences.removeAll()
        print("✅ Removed all geofences")
    }

    /// Removes geofences for specific POI IDs.
    ///
    /// - Parameter poiIds: List of POI IDs to remove geofences for
    public func removeGeofences(forPOIs poiIds: [String]) {
        for region in locationManager.monitoredRegions {
            guard let circularRegion = region as? CLCircularRegion else { continue }

            // Check if this geofence belongs to one of the specified POIs
            for poiId in poiIds {
                if circularRegion.identifier.hasPrefix(poiId) {
                    locationManager.stopMonitoring(for: circularRegion)
                    activeGeofences.remove(circularRegion.identifier)
                }
            }
        }
        print("✅ Removed geofences for \(poiIds.count) POIs")
    }
}

// MARK: - CLLocationManagerDelegate

extension GeofencingManager: CLLocationManagerDelegate {

    nonisolated public func locationManager(_ manager: CLLocationManager, didEnterRegion region: CLRegion) {
        guard let circularRegion = region as? CLCircularRegion else { return }

        // Parse region identifier: "{poi_id}_{zone_type}"
        let components = circularRegion.identifier.split(separator: "_")
        guard components.count >= 2 else { return }

        let zoneType = String(components.last!)
        let poiId = components.dropLast().joined(separator: "_")

        Task { @MainActor in
            delegate?.geofencingManager(self, didEnterZone: zoneType, forPOI: poiId)
            print("📍 Entered \(zoneType) zone for POI \(poiId)")
        }
    }

    nonisolated public func locationManager(_ manager: CLLocationManager, didExitRegion region: CLRegion) {
        guard let circularRegion = region as? CLCircularRegion else { return }

        let components = circularRegion.identifier.split(separator: "_")
        guard components.count >= 2 else { return }

        let zoneType = String(components.last!)
        let poiId = components.dropLast().joined(separator: "_")

        Task { @MainActor in
            delegate?.geofencingManager(self, didExitZone: zoneType, forPOI: poiId)
            print("📍 Exited \(zoneType) zone for POI \(poiId)")
        }
    }

    nonisolated public func locationManager(_ manager: CLLocationManager, monitoringDidFailFor region: CLRegion?, withError error: Error) {
        let regionIdentifier = region?.identifier
        let errorDescription = error.localizedDescription

        Task { @MainActor in
            print("❌ Geofence monitoring failed for region \(regionIdentifier ?? "unknown"): \(errorDescription)")
        }
    }
}

// MARK: - Delegate Protocol

/// Delegate protocol for geofence events.
@MainActor
public protocol GeofencingManagerDelegate: AnyObject {

    /// Called when user enters a geofence zone.
    ///
    /// - Parameters:
    ///   - manager: The geofencing manager
    ///   - zoneType: Type of zone entered (teaser, detailed, arrival, exit)
    ///   - poiId: ID of the POI associated with the geofence
    func geofencingManager(_ manager: GeofencingManager, didEnterZone zoneType: String, forPOI poiId: String)

    /// Called when user exits a geofence zone.
    ///
    /// - Parameters:
    ///   - manager: The geofencing manager
    ///   - zoneType: Type of zone exited
    ///   - poiId: ID of the POI associated with the geofence
    func geofencingManager(_ manager: GeofencingManager, didExitZone zoneType: String, forPOI poiId: String)
}

// MARK: - Errors

/// Errors that can occur during geofencing operations.
public enum GeofencingError: Error, LocalizedError {
    case permissionDenied
    case setupFailed(String)
    case monitoringFailed(String)

    public var errorDescription: String? {
        switch self {
        case .permissionDenied:
            return "Location permission not granted for geofencing. Please enable 'Always' location access."
        case .setupFailed(let reason):
            return "Failed to setup geofences: \(reason)"
        case .monitoringFailed(let reason):
            return "Geofence monitoring failed: \(reason)"
        }
    }
}
