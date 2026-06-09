import SwiftUI
import AIRoadTripToursCore

/// Comprehensive settings and preferences view.
@available(iOS 17.0, *)
public struct SettingsView: View {
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    @State private var showingInterestsPicker = false
    @State private var showingAbout = false

    public init() {}

    public var body: some View {
        NavigationStack {
            Form {
                // User Profile Section
                if let user = appState.currentUser {
                    Section("Profile") {
                        LabeledContent("Name") {
                            Text(user.displayName)
                        }

                        NavigationLink {
                            InterestsSelectionView()
                        } label: {
                            LabeledContent("Interests") {
                                Text("\(user.interests.count) selected")
                                    .foregroundStyle(.secondary)
                            }
                        }

                        // TODO: Add distance unit preference
                        /*
                        Picker("Distance Unit", selection: Binding(
                            get: { user.distanceUnit },
                            set: { newValue in
                                appState.currentUser?.distanceUnit = newValue
                            }
                        )) {
                            Text("Miles").tag(DistanceUnit.miles)
                            Text("Kilometers").tag(DistanceUnit.kilometers)
                        }
                        */
                    }
                }

                // Tour Playback Settings
                Section {
                    NavigationLink {
                        TourPlaybackSettingsView()
                    } label: {
                        Label("Tour Playback", systemImage: "play.circle.fill")
                    }

                    NavigationLink {
                        VoiceSettingsView()
                    } label: {
                        Label("Voice & Audio", systemImage: "speaker.wave.3.fill")
                    }

                    NavigationLink {
                        MapSettingsView()
                    } label: {
                        Label("Map Display", systemImage: "map.fill")
                    }
                } header: {
                    Text("Tour Settings")
                }

                // TODO: Add notification preferences to User model or app settings
                /*
                // Notifications
                Section("Notifications") {
                    Toggle("Notifications Enabled", isOn: Binding(
                        get: { appState.currentUser?.notificationsEnabled ?? true },
                        set: { newValue in
                            appState.currentUser?.notificationsEnabled = newValue
                        }
                    ))
                }
                */

                // App Information
                Section {
                    NavigationLink {
                        AboutView()
                    } label: {
                        Label("About", systemImage: "info.circle.fill")
                    }

                    LabeledContent("Version") {
                        Text(Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.0")
                            .foregroundStyle(.secondary)
                    }
                } header: {
                    Text("App")
                }
            }
            .navigationTitle("Settings")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Done") {
                        dismiss()
                    }
                }
            }
        }
    }
}

// MARK: - Interests Selection View

@available(iOS 17.0, *)
struct InterestsSelectionView: View {
    @Environment(AppState.self) private var appState

    var body: some View {
        Form {
            Section {
                // TODO: Implement interests selection when interest categories are defined
                Text("Interest selection coming soon")
                    .foregroundStyle(.secondary)
            } header: {
                Text("Select Your Interests")
            } footer: {
                Text("Your interests help personalize tour narrations to topics you care about.")
            }
        }
        .navigationTitle("Interests")
        #if os(iOS)
        .navigationBarTitleDisplayMode(.inline)
        #endif
    }
}

// MARK: - Tour Playback Settings View

@available(iOS 17.0, *)
struct TourPlaybackSettingsView: View {
    @AppStorage("tourPlayback.narrationVerbosity") private var narrationVerbosity: NarrationVerbosity = .balanced
    @AppStorage("tourPlayback.autoPlay") private var autoPlay = true
    @AppStorage("tourPlayback.autoAdvance") private var autoAdvance = false
    @AppStorage("tourPlayback.proximityTrigger") private var proximityTrigger = 0.1 // miles

    var body: some View {
        Form {
            Section {
                Picker("Narration Verbosity", selection: $narrationVerbosity) {
                    Text("Concise").tag(NarrationVerbosity.concise)
                    Text("Balanced").tag(NarrationVerbosity.balanced)
                    Text("Detailed").tag(NarrationVerbosity.detailed)
                }
                .pickerStyle(.segmented)
            } header: {
                Text("Narration Style")
            } footer: {
                Text(narrationVerbosity.description)
            }

            Section("Playback Behavior") {
                Toggle("Auto-play on tour start", isOn: $autoPlay)

                Toggle("Auto-advance to next POI", isOn: $autoAdvance)

                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text("Trigger Distance")
                        Spacer()
                        Text(String(format: "%.1f mi", proximityTrigger))
                            .foregroundStyle(.secondary)
                    }

                    Slider(value: $proximityTrigger, in: 0.05...0.5, step: 0.05)
                }
            }
        }
        .navigationTitle("Tour Playback")
        #if os(iOS)
        .navigationBarTitleDisplayMode(.inline)
        #endif
    }
}

// MARK: - Voice Settings View

@available(iOS 17.0, *)
struct VoiceSettingsView: View {
    @Environment(AppState.self) private var appState
    @AppStorage("voice.speed") private var voiceSpeed: Double = 1.0
    @AppStorage("voice.volume") private var volume: Double = 0.8
    @AppStorage("voice.enableBackgroundAudio") private var enableBackgroundAudio = true

    var body: some View {
        Form {
            Section {
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text("Speech Rate")
                        Spacer()
                        Text(String(format: "%.1fx", voiceSpeed))
                            .foregroundStyle(.secondary)
                    }

                    Slider(value: $voiceSpeed, in: 0.5...2.0, step: 0.1)

                    HStack(spacing: 8) {
                        Image(systemName: "tortoise.fill")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                        Spacer()
                        Image(systemName: "hare.fill")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
            } header: {
                Text("Voice Settings")
            }

            Section {
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text("Volume")
                        Spacer()
                        Text("\(Int(volume * 100))%")
                            .foregroundStyle(.secondary)
                    }

                    Slider(value: $volume, in: 0.0...1.0)

                    HStack(spacing: 8) {
                        Image(systemName: "speaker.fill")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                        Spacer()
                        Image(systemName: "speaker.wave.3.fill")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
            } header: {
                Text("Audio Output")
            }

            Section {
                Toggle("Enable background playback", isOn: $enableBackgroundAudio)
            } footer: {
                Text("Allow audio narration to continue when the app is in the background or the screen is locked.")
            }
        }
        .navigationTitle("Voice & Audio")
        #if os(iOS)
        .navigationBarTitleDisplayMode(.inline)
        #endif
        // TODO: Add voiceSpeed to User model or app preferences
        /*
        .onChange(of: voiceSpeed) { _, newValue in
            appState.currentUser?.voiceSpeed = Float(newValue)
        }
        */
    }
}

// MARK: - Map Settings View

@available(iOS 17.0, *)
struct MapSettingsView: View {
    @AppStorage("map.style") private var mapStyle: MapStylePreference = .standard
    @AppStorage("map.showTraffic") private var showTraffic = true
    @AppStorage("map.show3D") private var show3D = false
    @AppStorage("map.showPOILabels") private var showPOILabels = true
    @AppStorage("map.showCompass") private var showCompass = true

    var body: some View {
        Form {
            Section("Map Style") {
                Picker("Style", selection: $mapStyle) {
                    Text("Standard").tag(MapStylePreference.standard)
                    Text("Satellite").tag(MapStylePreference.satellite)
                    Text("Hybrid").tag(MapStylePreference.hybrid)
                }
                .pickerStyle(.segmented)
            }

            Section("Display Options") {
                Toggle("Show Traffic", isOn: $showTraffic)
                Toggle("3D Buildings", isOn: $show3D)
                Toggle("POI Labels", isOn: $showPOILabels)
                Toggle("Compass", isOn: $showCompass)
            }
        }
        .navigationTitle("Map Display")
        #if os(iOS)
        .navigationBarTitleDisplayMode(.inline)
        #endif
    }
}

// MARK: - About View

@available(iOS 17.0, *)
struct AboutView: View {
    var body: some View {
        ScrollView {
            VStack(spacing: 24) {
                Image(systemName: "map.circle.fill")
                    .font(.system(size: 80))
                    .foregroundStyle(.blue)

                Text("AI Road Trip Tours")
                    .font(.title)
                    .bold()

                Text("Discover amazing places with AI-powered audio tours")
                    .font(.body)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal)

                Divider()
                    .padding(.horizontal)

                VStack(alignment: .leading, spacing: 16) {
                    FeatureRow(
                        icon: "map.fill",
                        title: "Personalized Tours",
                        description: "AI generates tours based on your interests and preferences"
                    )

                    FeatureRow(
                        icon: "speaker.wave.3.fill",
                        title: "Audio Narration",
                        description: "Hands-free navigation with engaging audio commentary"
                    )

                    FeatureRow(
                        icon: "star.fill",
                        title: "Community Contributions",
                        description: "Share photos and reviews to help other travelers"
                    )

                    FeatureRow(
                        icon: "sparkles",
                        title: "Token Rewards",
                        description: "Earn tokens by contributing and use them to unlock premium content"
                    )
                }
                .padding(.horizontal)
            }
            .padding(.vertical, 32)
        }
        .navigationTitle("About")
        #if os(iOS)
        .navigationBarTitleDisplayMode(.inline)
        #endif
    }
}

struct FeatureRow: View {
    let icon: String
    let title: String
    let description: String

    var body: some View {
        HStack(alignment: .top, spacing: 16) {
            Image(systemName: icon)
                .font(.title2)
                .foregroundStyle(.blue)
                .frame(width: 32)

            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                    .font(.headline)
                Text(description)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
        }
    }
}

// MARK: - Supporting Types

enum NarrationVerbosity: String, CaseIterable {
    case concise
    case balanced
    case detailed

    var description: String {
        switch self {
        case .concise:
            return "Brief highlights and essential facts only"
        case .balanced:
            return "Mix of interesting facts and stories"
        case .detailed:
            return "Comprehensive information and detailed narratives"
        }
    }
}

enum MapStylePreference: String, CaseIterable {
    case standard
    case satellite
    case hybrid
}

#Preview {
    SettingsView()
        .environment(AppState())
}
