import SwiftUI
import AVFoundation
import AIRoadTripToursCore
import AIRoadTripToursServices

/// Active tour view showing current POI narration with images and proximity info.
@available(iOS 17.0, *)
struct ActiveTourView: View {

    let narration: Narration
    let images: [POIImage]
    @Bindable var audioTourManager: AudioTourManager

    var body: some View {
        ZStack {
            // Background slideshow
            ImageSlideshowView(images: images)
                .ignoresSafeArea()

            // Overlay content
            VStack {
                // Route deviation warning at top
                if let routeStatus = audioTourManager.routeAdherenceStatus {
                    routeAdherenceWarning(status: routeStatus)
                        .padding(.top, 8)
                }

                Spacer()

                // POI info card with ETA and traffic
                poiInfoCard
            }
            .padding()
        }
    }

    // MARK: - Components

    @ViewBuilder
    private func routeAdherenceWarning(status: RouteAdherenceStatus) -> some View {
        switch status {
        case .significantDeviation(let distance, let duration, let shouldRecalculate):
            HStack(spacing: 12) {
                Image(systemName: "exclamationmark.triangle.fill")
                    .foregroundStyle(.red)

                VStack(alignment: .leading, spacing: 4) {
                    Text("Off Route")
                        .font(.headline)
                        .foregroundStyle(.primary)

                    Text(String(format: "%.2f miles from route", distance))
                        .font(.caption)
                        .foregroundStyle(.secondary)

                    if shouldRecalculate {
                        Button("Recalculate Route") {
                            Task {
                                if let currentLocation = audioTourManager.currentPOIs.first?.location {
                                    await audioTourManager.recalculateRoute(from: currentLocation)
                                }
                            }
                        }
                        .font(.caption)
                        .buttonStyle(.borderedProminent)
                        .controlSize(.small)
                    }
                }

                Spacer()
            }
            .padding()
            .background(
                RoundedRectangle(cornerRadius: 12)
                    .fill(.red.opacity(0.1))
            )
            .overlay(
                RoundedRectangle(cornerRadius: 12)
                    .stroke(.red, lineWidth: 1)
            )

        case .minorDeviation(let distance, _):
            HStack(spacing: 8) {
                Image(systemName: "info.circle.fill")
                    .foregroundStyle(.blue)
                    .font(.caption)

                Text("Slightly off route")
                    .font(.caption)
                    .foregroundStyle(.secondary)

                Spacer()
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 8)
            .background(
                RoundedRectangle(cornerRadius: 8)
                    .fill(.blue.opacity(0.1))
            )

        case .onRoute(_):
            EmptyView()

        case .unknown(_):
            EmptyView()
        }
    }

    private var poiInfoCard: some View {
        VStack(spacing: 12) {
            // POI name
            Text(narration.poiName)
                .font(.title2)
                .fontWeight(.bold)
                .foregroundStyle(.white)

            // Narration title
            Text(narration.title)
                .font(.caption)
                .foregroundStyle(.white.opacity(0.9))

            // ETA and Traffic Info
            HStack(spacing: 20) {
                // Distance
                VStack(spacing: 4) {
                    Text("Distance")
                        .font(.caption2)
                        .foregroundStyle(.white.opacity(0.7))

                    if let session = audioTourManager.sessions.first {
                        Text(String(format: "%.1f mi", session.distanceToPOI))
                            .font(.subheadline)
                            .fontWeight(.semibold)
                            .foregroundStyle(.white)
                    } else {
                        Text("-- mi")
                            .font(.subheadline)
                            .foregroundStyle(.white.opacity(0.5))
                    }
                }

                // ETA
                VStack(spacing: 4) {
                    Text("ETA")
                        .font(.caption2)
                        .foregroundStyle(.white.opacity(0.7))

                    if let eta = audioTourManager.etaToNextPOI {
                        Text(formatETA(eta))
                            .font(.subheadline)
                            .fontWeight(.semibold)
                            .foregroundStyle(.white)
                    } else {
                        Text("-- min")
                            .font(.subheadline)
                            .foregroundStyle(.white.opacity(0.5))
                    }
                }
            }

            // Traffic delay warning
            if audioTourManager.trafficDelayMinutes > 0 {
                HStack(spacing: 6) {
                    Image(systemName: "car.fill")
                        .font(.caption2)
                        .foregroundStyle(.red)

                    Text("+\(audioTourManager.trafficDelayMinutes) min delay")
                        .font(.caption)
                        .foregroundStyle(.red)
                }
                .padding(.horizontal, 10)
                .padding(.vertical, 4)
                .background(
                    Capsule()
                        .fill(.red.opacity(0.2))
                )
            }
        }
        .padding()
        .background(
            RoundedRectangle(cornerRadius: 16)
                .fill(.ultraThinMaterial)
        )
    }

    /// Formats ETA in seconds to human-readable string.
    private func formatETA(_ etaSeconds: TimeInterval) -> String {
        let minutes = Int(etaSeconds / 60)

        if minutes < 1 {
            return "< 1 min"
        } else if minutes < 60 {
            return "\(minutes) min"
        } else {
            let hours = minutes / 60
            let remainingMinutes = minutes % 60
            return "\(hours)h \(remainingMinutes)m"
        }
    }
}

#Preview {
    @Previewable @State var audioTourManager = AudioTourManager()

    ActiveTourView(
        narration: Narration(
            id: UUID(),
            poiId: UUID(),
            poiName: "Multnomah Falls",
            title: "Discovering Multnomah Falls",
            content: "Oregon's tallest waterfall...",
            durationSeconds: 60.0,
            source: "Wikipedia + AI"
        ),
        images: [
            POIImage(
                url: "https://picsum.photos/800/600",
                caption: "Multnomah Falls, Oregon",
                attribution: "John Smith (CC-BY)",
                source: "wikipedia"
            )
        ],
        audioTourManager: audioTourManager
    )
}
