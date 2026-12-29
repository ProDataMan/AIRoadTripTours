import PhotosUI
import SwiftUI
import AIRoadTripToursCore
import AIRoadTripToursServices

/// Connects the app to the Central API (shared stories, community details, XP).
@available(iOS 17.0, *)
struct ServerSettingsView: View {
    @Bindable var session: DriveTourSession
    let defaultName: String?
    @Environment(\.dismiss) private var dismiss

    @State private var url = CentralAPIClient.Settings.baseURL?.absoluteString ?? ""
    @State private var displayName = ""
    @State private var registrationKey = ""
    @State private var isWorking = false
    @State private var message: String?

    var body: some View {
        NavigationStack {
            Form {
                if let account = session.account {
                    Section("Signed in") {
                        LabeledContent("Name", value: account.displayName)
                        LabeledContent("Role", value: account.role.replacingOccurrences(of: "_", with: " ").capitalized)
                        LabeledContent("XP", value: "\(account.xp) · \(account.level.replacingOccurrences(of: "_", with: " ").capitalized)")
                        if let url = CentralAPIClient.Settings.baseURL {
                            Link("Open the community console", destination: url)
                        }
                        Button("Sign out", role: .destructive) { session.signOutOfServer() }
                    }
                    Section("Photos") {
                        NavigationLink { MySightPhotosView() } label: { Label("Your photos", systemImage: "photo.stack") }
                        if account.isModerator {
                            NavigationLink { PhotoModerationView(session: session) } label: {
                                Label("Photos to check", systemImage: "checkmark.shield")
                            }
                        }
                    }
                    Section("Community moderators") {
                        NavigationLink { ModeratorProgramView(session: session) } label: {
                            Label(account.isModerator ? "Moderator program" : "Become a moderator", systemImage: "person.badge.shield.checkmark")
                        }
                    }
                } else {
                    Section {
                        TextField("https://central-api….azurecontainerapps.io", text: $url)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                            .keyboardType(.URL)
                        TextField("Your display name", text: $displayName)
                        SecureField("Registration key", text: $registrationKey)
                        Button {
                            connect()
                        } label: {
                            if isWorking { ProgressView() } else { Text("Connect and create account") }
                        }
                        .disabled(url.isEmpty || displayName.trimmingCharacters(in: .whitespaces).isEmpty || isWorking)
                    } header: {
                        Text("Central API")
                    } footer: {
                        Text("Optional. When connected, each place's story is shared with every user (written once), and you can add community details and earn XP. Without a server everything stays on this phone.")
                    }
                }
                if let message {
                    Section { Text(message).font(.footnote).foregroundStyle(.secondary) }
                }
            }
            .navigationTitle("Server")
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Done") { dismiss() } } }
            .task {
                if displayName.isEmpty { displayName = defaultName ?? "" }
                await session.refreshAccount()
            }
        }
    }

    private func connect() {
        isWorking = true
        message = nil
        Task {
            do {
                try await session.connectServer(
                    url: url,
                    displayName: displayName,
                    registrationKey: registrationKey.isEmpty ? nil : registrationKey
                )
                message = "Connected. The first request after the server has been idle can take a few seconds."
            } catch {
                message = error.localizedDescription
            }
            isWorking = false
        }
    }
}

/// Write a community detail or a story correction for one sight.
@available(iOS 17.0, *)
struct CommunityDetailComposerView: View {
    let session: DriveTourSession
    let stop: DriveByStop
    let isCorrection: Bool
    /// What the listener heard and flagged, shown above the form.
    var heardText: String?
    var onSent: () -> Void = {}
    @Environment(\.dismiss) private var dismiss

    @State private var text = ""
    @State private var sourceURL = ""
    @State private var isSending = false
    @State private var errorMessage: String?

    private var characterCount: Int { text.trimmingCharacters(in: .whitespacesAndNewlines).count }

    var body: some View {
        NavigationStack {
            Form {
                if let heardText {
                    Section("What you heard") { Text(heardText).font(.callout) }
                }
                Section {
                    TextEditor(text: $text)
                        .frame(minHeight: 140)
                } header: {
                    Text(isCorrection ? "What's wrong in the story, and the fix" : "Something interesting about \(stop.poi.name)")
                } footer: {
                    Text("\(characterCount)/400 · 20–400 characters, about 15–25 seconds spoken. Other travelers review it for accuracy, usefulness and writing; a local moderator verifies it before it's narrated. +2 XP now, +\(isCorrection ? 25 : 20) XP if approved.")
                }
                Section("Source (optional, helps verification)") {
                    TextField("https://…", text: $sourceURL)
                        .textInputAutocapitalization(.never)
                        .keyboardType(.URL)
                }
                if let errorMessage {
                    Section { Text(errorMessage).foregroundStyle(.red).font(.footnote) }
                }
            }
            .navigationTitle(isCorrection ? "Suggest a correction" : "Community detail")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Send") { send() }
                        .disabled(!(20...400).contains(characterCount) || isSending)
                }
            }
        }
    }

    private func send() {
        isSending = true
        errorMessage = nil
        Task {
            do {
                try await session.submitCommunityDetail(
                    for: stop,
                    text: text.trimmingCharacters(in: .whitespacesAndNewlines),
                    isCorrection: isCorrection,
                    sourceURL: sourceURL.isEmpty ? nil : sourceURL
                )
                onSent()
                dismiss()
            } catch {
                errorMessage = error.localizedDescription
            }
            isSending = false
        }
    }
}

/// Add a photo of one sight.
@available(iOS 17.0, *)
struct SightPhotoUploadView: View {
    let session: DriveTourSession
    let stop: DriveByStop
    @Environment(\.dismiss) private var dismiss

    @State private var selection: PhotosPickerItem?
    @State private var photo: PreparedSightPhoto?
    @State private var caption = ""
    @State private var sharesCaptureDetails = true
    @State private var acceptsTerms = false
    @State private var isWorking = false
    @State private var isSent = false
    @State private var errorMessage: String?

    private static let maximumCaptionLength = 200

    var body: some View {
        NavigationStack {
            Form {
                if isSent {
                    Section {
                        Label("Thanks! A moderator checks your photo before other travelers see it. +5 XP if it's approved.", systemImage: "checkmark.circle.fill")
                    }
                } else {
                    photoSection
                    Section("Caption (optional)") {
                        TextField("What does it show?", text: $caption, axis: .vertical)
                        if caption.count > Self.maximumCaptionLength {
                            Text("\(caption.count)/\(Self.maximumCaptionLength)").font(.footnote).foregroundStyle(.red)
                        }
                    }
                    Section {
                        Toggle("Share where and when it was taken", isOn: $sharesCaptureDetails)
                        Toggle("I took this photo and accept the photo terms", isOn: $acceptsTerms)
                    } footer: {
                        Text("Photo terms: you allow AI Road Trip Tours to show this photo to other travelers and to use it in 3-D reconstructions of this place. Location, direction, time and phone model help with that; other travelers never see them. Please avoid recognizable faces and license plates.")
                    }
                }
                if let errorMessage {
                    Section { Text(errorMessage).foregroundStyle(.red).font(.footnote) }
                }
            }
            .navigationTitle(stop.poi.name)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                if isSent {
                    ToolbarItem(placement: .confirmationAction) { Button("Done") { dismiss() } }
                } else {
                    ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Upload") { upload() }
                            .disabled(photo == nil || !acceptsTerms || isWorking || caption.count > Self.maximumCaptionLength)
                    }
                }
            }
            .task(id: selection) { await loadSelection() }
        }
    }

    private var photoSection: some View {
        Section {
            if let photo, let image = UIImage(data: photo.jpeg) {
                Image(uiImage: image)
                    .resizable()
                    .scaledToFit()
                    .frame(maxHeight: 260)
                    .frame(maxWidth: .infinity)
                    .accessibilityLabel("Selected photo")
            }
            PhotosPicker(selection: $selection, matching: .images) {
                Label(photo == nil ? "Choose a photo" : "Choose a different photo", systemImage: "photo.on.rectangle")
            }
            .disabled(isWorking)
            if isWorking { ProgressView() }
        }
    }

    private func loadSelection() async {
        guard let selection else { return }
        isWorking = true
        errorMessage = nil
        photo = nil
        let data = try? await selection.loadTransferable(type: Data.self)
        let prepared = await Task.detached { data.flatMap(SightPhotoPreparer.prepare) }.value
        guard !Task.isCancelled else { return }
        photo = prepared
        if prepared == nil { errorMessage = "That photo couldn't be opened. Please choose another one." }
        isWorking = false
    }

    private func upload() {
        guard var photo else { return }
        if !sharesCaptureDetails { photo = PreparedSightPhoto(jpeg: photo.jpeg) }
        let toSend = photo
        isWorking = true
        errorMessage = nil
        Task {
            do {
                try await session.submitPhoto(for: stop, photo: toSend, caption: caption.trimmingCharacters(in: .whitespacesAndNewlines))
                isSent = true
            } catch {
                errorMessage = error.localizedDescription
            }
            isWorking = false
        }
    }
}
