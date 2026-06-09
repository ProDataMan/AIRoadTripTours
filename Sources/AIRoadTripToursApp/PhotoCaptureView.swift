import SwiftUI
#if canImport(PhotosUI)
import PhotosUI
#endif
#if canImport(UIKit)
import UIKit
#endif
import AIRoadTripToursCore
import AIRoadTripToursServices

#if os(iOS)
/// View for capturing or selecting photos to contribute to a POI.
@available(iOS 17.0, *)
public struct PhotoCaptureView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(AppState.self) private var appState

    let poi: POI
    @State private var selectedPhoto: PhotosPickerItem?
    @State private var capturedImage: UIImage?
    @State private var caption: String = ""
    @State private var isValidating = false
    @State private var validationResult: PhotoValidationResult?
    @State private var showCamera = false
    @State private var showSuccess = false
    @State private var isUploading = false

    private let photoStorage = LocalPhotoStorage()

    public init(poi: POI) {
        self.poi = poi
    }

    public var body: some View {
        NavigationStack {
            Form {
                Section("Add Photo") {
                    if let image = capturedImage {
                        Image(uiImage: image)
                            .resizable()
                            .scaledToFit()
                            .frame(maxHeight: 300)
                            .cornerRadius(12)

                        Button("Remove Photo", role: .destructive) {
                            capturedImage = nil
                            selectedPhoto = nil
                            validationResult = nil
                        }
                    } else {
                        HStack(spacing: 16) {
                            Button {
                                showCamera = true
                            } label: {
                                Label("Take Photo", systemImage: "camera.fill")
                                    .frame(maxWidth: .infinity)
                            }
                            .buttonStyle(.bordered)

                            PhotosPicker(selection: $selectedPhoto, matching: .images) {
                                Label("Choose Photo", systemImage: "photo.fill")
                                    .frame(maxWidth: .infinity)
                            }
                            .buttonStyle(.bordered)
                        }
                    }
                }

                if capturedImage != nil {
                    Section("Caption (Optional)") {
                        TextField("Add a caption...", text: $caption, axis: .vertical)
                            .lineLimit(3...6)
                    }

                    Section("Guidelines") {
                        ForEach(PhotoGuidelines.requirements, id: \.self) { requirement in
                            HStack(alignment: .top, spacing: 8) {
                                Image(systemName: "checkmark.circle.fill")
                                    .foregroundStyle(.green)
                                    .font(.caption)
                                Text(requirement)
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                        }
                    }

                    if let validation = validationResult {
                        Section {
                            switch validation {
                            case .valid:
                                HStack {
                                    Image(systemName: "checkmark.circle.fill")
                                        .foregroundStyle(.green)
                                    Text("Photo meets all guidelines")
                                        .font(.caption)
                                }
                            case .containsPeople:
                                ValidationWarning(message: "Photo appears to contain people. Only photos of the place itself are allowed.")
                            case .poorQuality:
                                ValidationWarning(message: "Photo quality is too low. Please use a clearer, better-lit photo.")
                            case .invalidFormat:
                                ValidationWarning(message: "Invalid photo format.")
                            case .tooSmall:
                                ValidationWarning(message: "Photo resolution is too small. Minimum: 1024x768 pixels")
                            case .notOriginal:
                                ValidationWarning(message: "Photo appears to be a stock photo or downloaded image")
                            }
                        }
                    }
                }
            }
            .navigationTitle("Contribute Photo")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") {
                        dismiss()
                    }
                }

                ToolbarItem(placement: .confirmationAction) {
                    Button("Submit") {
                        Task {
                            await submitPhoto()
                        }
                    }
                    .disabled(capturedImage == nil || isValidating || isUploading)
                }
            }
            .sheet(isPresented: $showCamera) {
                CameraView(image: $capturedImage)
            }
            .alert("Photo Submitted!", isPresented: $showSuccess) {
                Button("Done") {
                    dismiss()
                }
            } message: {
                Text("Thank you for contributing! You've earned 1 token. Your photo will be reviewed before being added to the community.")
            }
            .onChange(of: selectedPhoto) { oldValue, newValue in
                Task {
                    if let photo = newValue {
                        await loadPhoto(photo)
                    }
                }
            }
            .overlay {
                if isUploading {
                    ZStack {
                        Color.black.opacity(0.3)
                            .ignoresSafeArea()

                        VStack(spacing: 16) {
                            ProgressView()
                                .scaleEffect(1.5)
                            Text("Uploading photo...")
                                .foregroundStyle(.white)
                        }
                        .padding(32)
                        .background(.ultraThinMaterial)
                        .cornerRadius(16)
                    }
                }
            }
        }
    }

    private func loadPhoto(_ photo: PhotosPickerItem) async {
        guard let data = try? await photo.loadTransferable(type: Data.self),
              let image = UIImage(data: data) else {
            return
        }
        capturedImage = image
        await validatePhoto(image)
    }

    private func validatePhoto(_ image: UIImage) async {
        isValidating = true

        // Basic validation checks
        let size = image.size
        let scale = image.scale
        let pixelWidth = size.width * scale
        let pixelHeight = size.height * scale

        // Check minimum resolution
        if pixelWidth < 1024 || pixelHeight < 768 {
            validationResult = .tooSmall
            isValidating = false
            return
        }

        // TODO: Add AI-based validation for people detection
        // For now, assume photos are valid
        validationResult = .valid
        isValidating = false
    }

    private func submitPhoto() async {
        guard let image = capturedImage,
              let user = appState.currentUser,
              let imageData = image.jpegData(compressionQuality: 0.8) else {
            return
        }

        isUploading = true

        do {
            let userPhoto = UserPhoto(
                userId: user.id,
                poiId: poi.id,
                localFilePath: "", // Will be set by storage service
                caption: caption.isEmpty ? nil : caption,
                uploadedAt: Date()
            )

            let metadata = PhotoMetadata(
                userId: user.id,
                poiId: poi.id,
                poiName: poi.name,
                location: poi.location,
                caption: caption.isEmpty ? nil : caption,
                uploadedAt: Date(),
                category: poi.category
            )

            let result = try await photoStorage.upload(
                photo: userPhoto,
                imageData: imageData,
                metadata: metadata
            )

            // Award tokens
            appState.currentUser?.awardTokens(1, reason: "Photo uploaded for \(poi.name)")

            isUploading = false
            showSuccess = true
        } catch {
            print("Error uploading photo: \(error)")
            isUploading = false
        }
    }
}

/// Camera view using UIImagePickerController.
struct CameraView: UIViewControllerRepresentable {
    @Binding var image: UIImage?
    @Environment(\.dismiss) private var dismiss

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = .camera
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ uiViewController: UIImagePickerController, context: Context) {}

    func makeCoordinator() -> Coordinator {
        Coordinator(self)
    }

    class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        let parent: CameraView

        init(_ parent: CameraView) {
            self.parent = parent
        }

        func imagePickerController(_ picker: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey : Any]) {
            if let image = info[.originalImage] as? UIImage {
                parent.image = image
            }
            parent.dismiss()
        }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
            parent.dismiss()
        }
    }
}

@ViewBuilder
private func ValidationWarning(message: String) -> some View {
    HStack(alignment: .top, spacing: 8) {
        Image(systemName: "exclamationmark.triangle.fill")
            .foregroundStyle(.orange)
        Text(message)
            .font(.caption)
            .foregroundStyle(.secondary)
    }
}

#Preview {
    PhotoCaptureView(
        poi: POI(
            name: "Multnomah Falls",
            description: "Oregon's tallest waterfall",
            category: .waterfall,
            location: GeoLocation(latitude: 45.5762, longitude: -122.1158),
            tags: ["nature", "hiking"]
        )
    )
    .environment(AppState())
}
#endif
