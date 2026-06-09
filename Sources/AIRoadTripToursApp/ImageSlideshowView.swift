import SwiftUI
import AIRoadTripToursCore

/// A slideshow view that displays POI images with captions, attribution, and interactive zoom.
@available(iOS 17.0, *)
struct ImageSlideshowView: View {

    let images: [POIImage]
    let interval: TimeInterval

    @State private var currentIndex: Int = 0
    @State private var timer: Timer?
    @State private var scale: CGFloat = 1.0
    @State private var offset: CGSize = .zero
    @State private var isPaused = false

    init(images: [POIImage], interval: TimeInterval = 12.0) {
        self.images = images
        self.interval = interval
    }

    var body: some View {
        GeometryReader { geometry in
            ZStack {
                if !images.isEmpty {
                    // Image with zoom and pan gestures
                    TabView(selection: $currentIndex) {
                        ForEach(0..<images.count, id: \.self) { index in
                            ZoomableImageView(
                                imageURL: images[index].url,
                                onZoomChanged: { isZoomed in
                                    if isZoomed {
                                        pauseSlideshow()
                                    } else {
                                        resumeSlideshow()
                                    }
                                }
                            )
                            .tag(index)
                        }
                    }
                    #if os(iOS)
                    .tabViewStyle(.page(indexDisplayMode: .never))
                    #endif
                    .onChange(of: currentIndex) { _, _ in
                        scale = 1.0
                        offset = .zero
                    }

                    // Gradient overlay for readability
                    LinearGradient(
                        colors: [.clear, .black.opacity(0.7)],
                        startPoint: .center,
                        endPoint: .bottom
                    )
                    .allowsHitTesting(false)

                    // Caption and attribution
                    VStack {
                        Spacer()

                        VStack(alignment: .leading, spacing: 8) {
                            if let caption = images[currentIndex].caption, !caption.isEmpty {
                                Text(caption)
                                    .font(.body)
                                    .foregroundStyle(.white)
                                    .lineLimit(2)
                            }

                            if let attribution = images[currentIndex].attribution, !attribution.isEmpty {
                                Text("Photo: \(attribution)")
                                    .font(.caption)
                                    .foregroundStyle(.white.opacity(0.8))
                                    .lineLimit(1)
                            }

                            // Page indicator
                            HStack(spacing: 6) {
                                ForEach(0..<images.count, id: \.self) { index in
                                    Circle()
                                        .fill(index == currentIndex ? Color.white : Color.white.opacity(0.5))
                                        .frame(width: 6, height: 6)
                                }
                            }
                        }
                        .padding(.horizontal, 20)
                        .padding(.bottom, 20)
                    }
                    .allowsHitTesting(false)

                    // Control buttons
                    if images.count > 1 {
                        VStack {
                            HStack {
                                Spacer()
                                Button {
                                    if isPaused {
                                        resumeSlideshow()
                                    } else {
                                        pauseSlideshow()
                                    }
                                } label: {
                                    Image(systemName: isPaused ? "play.circle.fill" : "pause.circle.fill")
                                        .font(.title2)
                                        .foregroundStyle(.white)
                                        .shadow(radius: 2)
                                }
                                .padding()
                            }
                            Spacer()
                        }
                    }
                } else {
                    // Placeholder when no images available
                    VStack(spacing: 16) {
                        Image(systemName: "photo.on.rectangle.angled")
                            .font(.system(size: 60))
                            .foregroundStyle(.gray)
                        Text("No images available")
                            .font(.body)
                            .foregroundStyle(.secondary)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
            }
        }
        .onAppear {
            startSlideshow()
        }
        .onDisappear {
            stopSlideshow()
        }
    }

    // MARK: - Private

    private func startSlideshow() {
        guard images.count > 1 else { return }

        timer = Timer.scheduledTimer(withTimeInterval: interval, repeats: true) { _ in
            Task { @MainActor in
                withAnimation(.easeInOut(duration: 0.5)) {
                    currentIndex = (currentIndex + 1) % images.count
                }
            }
        }
    }

    private func stopSlideshow() {
        timer?.invalidate()
        timer = nil
    }

    private func pauseSlideshow() {
        isPaused = true
        stopSlideshow()
    }

    private func resumeSlideshow() {
        isPaused = false
        startSlideshow()
    }
}

// MARK: - Zoomable Image View

@available(iOS 17.0, *)
struct ZoomableImageView: View {
    let imageURL: String
    let onZoomChanged: (Bool) -> Void

    @State private var scale: CGFloat = 1.0
    @State private var lastScale: CGFloat = 1.0
    @State private var offset: CGSize = .zero
    @State private var lastOffset: CGSize = .zero

    private let minScale: CGFloat = 1.0
    private let maxScale: CGFloat = 4.0

    var body: some View {
        GeometryReader { geometry in
            AsyncImage(url: URL(string: imageURL)) { phase in
                switch phase {
                case .empty:
                    ProgressView()
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                case .success(let image):
                    image
                        .resizable()
                        .aspectRatio(contentMode: .fill)
                        .frame(width: geometry.size.width, height: geometry.size.height)
                        .scaleEffect(scale)
                        .offset(offset)
                        .clipped()
                        .gesture(
                            MagnificationGesture()
                                .onChanged { value in
                                    let delta = value / lastScale
                                    lastScale = value
                                    let newScale = scale * delta
                                    scale = min(max(newScale, minScale), maxScale)
                                }
                                .onEnded { _ in
                                    lastScale = 1.0
                                    if scale <= minScale {
                                        withAnimation(.spring(response: 0.3)) {
                                            scale = minScale
                                            offset = .zero
                                        }
                                        onZoomChanged(false)
                                    } else {
                                        onZoomChanged(true)
                                    }
                                }
                        )
                        .gesture(
                            DragGesture()
                                .onChanged { value in
                                    if scale > minScale {
                                        let maxOffsetX = (geometry.size.width * (scale - 1)) / 2
                                        let maxOffsetY = (geometry.size.height * (scale - 1)) / 2

                                        var newOffset = CGSize(
                                            width: lastOffset.width + value.translation.width,
                                            height: lastOffset.height + value.translation.height
                                        )

                                        newOffset.width = min(max(newOffset.width, -maxOffsetX), maxOffsetX)
                                        newOffset.height = min(max(newOffset.height, -maxOffsetY), maxOffsetY)

                                        offset = newOffset
                                    }
                                }
                                .onEnded { _ in
                                    lastOffset = offset
                                }
                        )
                        .onTapGesture(count: 2) {
                            withAnimation(.spring(response: 0.3)) {
                                if scale > minScale {
                                    scale = minScale
                                    offset = .zero
                                    lastOffset = .zero
                                    onZoomChanged(false)
                                } else {
                                    scale = 2.0
                                    onZoomChanged(true)
                                }
                            }
                        }
                case .failure:
                    Image(systemName: "photo")
                        .font(.system(size: 60))
                        .foregroundStyle(.gray)
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                @unknown default:
                    EmptyView()
                }
            }
        }
    }
}

#Preview("Single Image") {
    ImageSlideshowView(
        images: [
            POIImage(
                url: "https://picsum.photos/800/600",
                caption: "Multnomah Falls, Oregon",
                attribution: "John Smith (CC-BY)",
                source: "wikipedia"
            )
        ]
    )
}

#Preview("Multiple Images") {
    ImageSlideshowView(
        images: [
            POIImage(
                url: "https://picsum.photos/800/600?random=1",
                caption: "Multnomah Falls from below",
                attribution: "Jane Doe (CC-BY)",
                source: "wikipedia"
            ),
            POIImage(
                url: "https://picsum.photos/800/600?random=2",
                caption: "Benson Bridge spanning the falls",
                attribution: "Bob Johnson (CC-BY)",
                source: "wikipedia"
            ),
            POIImage(
                url: "https://picsum.photos/800/600?random=3",
                caption: "View from the top of the falls",
                attribution: "Alice Williams (CC-BY)",
                source: "wikipedia"
            )
        ],
        interval: 5.0 // Faster for preview
    )
}
