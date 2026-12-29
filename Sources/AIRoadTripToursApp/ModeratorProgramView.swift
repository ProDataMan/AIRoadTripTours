import CoreLocation
import SwiftUI
import AIRoadTripToursCore
import AIRoadTripToursServices

/// Applying to be a community moderator, and where an application stands.
@available(iOS 17.0, *)
struct ModeratorProgramView: View {
    let session: DriveTourSession

    @State private var program: CentralAPIClient.ModeratorProgram?
    @State private var errorMessage: String?
    @State private var isConfirmingStepDown = false
    @State private var isWorking = false

    var body: some View {
        List {
            if let errorMessage { Text(errorMessage).font(.footnote).foregroundStyle(.red) }
            if let program { content(program) }
        }
        .overlay {
            if program == nil, errorMessage == nil { ProgressView() }
        }
        .navigationTitle("Moderators")
        .navigationBarTitleDisplayMode(.inline)
        .task { await load() }
        .refreshable { await load() }
        .confirmationDialog("Step down as a moderator?", isPresented: $isConfirmingStepDown, titleVisibility: .visible) {
            Button("Step down", role: .destructive) { stepDown() }
        } message: {
            Text("You keep your account and XP. To moderate again, you'd need to apply again.")
        }
    }

    @ViewBuilder private func content(_ program: CentralAPIClient.ModeratorProgram) -> some View {
        if let status = statusText(program) {
            Section("Your status") {
                Text(status)
                if let note = program.application?.note {
                    LabeledContent("Note from the owner") { Text(note) }
                }
            }
        }
        if !program.isModerator, program.application?.status != "pending" {
            Section {
                ForEach(program.requirements, id: \.key) { item in
                    Label {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(item.label)
                            Text(item.progress).font(.caption).foregroundStyle(.secondary)
                        }
                    } icon: {
                        Image(systemName: item.met ? "checkmark.circle.fill" : "circle")
                            .foregroundStyle(item.met ? Color.green : Color.secondary)
                    }
                    .accessibilityElement(children: .combine)
                    .accessibilityValue(item.met ? "Done" : "Not done yet")
                }
            } header: {
                Text("What you need")
            } footer: {
                Text("Moderators check details and photos before other travelers hear or see them. The owner reads every application.")
            }
            Section {
                if !program.quiz.passed {
                    NavigationLink("Take the quiz") {
                        ModeratorQuizView(quiz: program.quiz) { await load() }
                    }
                    .disabled(program.quiz.retryAt.map { $0 > Date() } ?? false)
                }
                NavigationLink("Apply") {
                    ModeratorApplicationForm { await load() }
                }
                .disabled(!program.canApply)
            } footer: {
                if let text = waitText(program) { Text(text) }
            }
        }
        Section("Guidelines") {
            ForEach(program.guidelines, id: \.self) { Text($0).font(.callout) }
        }
        if program.canStepDown {
            Section {
                Button("Step down as a moderator", role: .destructive) { isConfirmingStepDown = true }.disabled(isWorking)
            }
        }
    }

    private func statusText(_ program: CentralAPIClient.ModeratorProgram) -> String? {
        switch program.application?.status {
        case "pending":
            return "Your application is waiting for the owner. You'll see the answer here."
        case "probation" where program.isModerator:
            guard let end = program.application?.probationEndsAt, end > Date() else {
                return "You're a moderator. Your probation is over, and the owner will confirm the result."
            }
            return "You're a moderator, on probation until \(end.formatted(date: .long, time: .omitted)). The owner looks at everything you check."
        case "declined":
            return "Your application wasn't accepted this time."
        case "removed":
            return "You're no longer a moderator."
        case "stepped_down":
            return "You stepped down as a moderator."
        default:
            return program.isModerator ? "You're a moderator. Thank you!" : nil
        }
    }

    private func waitText(_ program: CentralAPIClient.ModeratorProgram) -> String? {
        if let date = program.reapplyAt {
            return "You can apply again after \(date.formatted(date: .long, time: .omitted))."
        }
        if let date = program.quiz.retryAt, date > Date() {
            let score = program.quiz.lastScore.map { "You got \($0) of \(program.quiz.questions.count) right. " } ?? ""
            return score + "You can try the quiz again after \(date.formatted(date: .abbreviated, time: .shortened))."
        }
        return nil
    }

    private func load() async {
        errorMessage = nil
        do {
            program = try await CentralAPIClient.shared.moderatorProgram()
            if program?.isModerator != session.account?.isModerator { await session.refreshAccount() }
        } catch {
            if !Task.isCancelled { errorMessage = error.localizedDescription }
        }
    }

    private func stepDown() {
        isWorking = true
        Task {
            do {
                try await CentralAPIClient.shared.stepDownAsModerator()
                await load()
            } catch {
                errorMessage = error.localizedDescription
            }
            isWorking = false
        }
    }
}

// MARK: - Quiz

@available(iOS 17.0, *)
private struct ModeratorQuizView: View {
    let quiz: CentralAPIClient.ModeratorProgram.Quiz
    let onFinished: () async -> Void
    @Environment(\.dismiss) private var dismiss

    @State private var answers: [Int: Int] = [:]
    @State private var result: CentralAPIClient.QuizResult?
    @State private var errorMessage: String?
    @State private var isWorking = false

    var body: some View {
        List {
            ForEach(Array(quiz.questions.enumerated()), id: \.offset) { index, question in
                Section {
                    ForEach(Array(question.options.enumerated()), id: \.offset) { option, text in
                        Button { answers[index] = option } label: {
                            HStack {
                                Text(text).foregroundStyle(.primary)
                                Spacer()
                                if answers[index] == option {
                                    Image(systemName: "checkmark").foregroundStyle(.tint)
                                }
                            }
                            .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        .accessibilityAddTraits(answers[index] == option ? .isSelected : [])
                    }
                } header: {
                    Text("\(index + 1). \(question.text)").textCase(nil)
                }
            }
            Section {
                Button { send() } label: {
                    if isWorking { ProgressView() } else { Text("Send answers") }
                }
                .disabled(answers.count < quiz.questions.count || isWorking)
                if let errorMessage { Text(errorMessage).font(.footnote).foregroundStyle(.red) }
            } footer: {
                Text("You need \(quiz.passMark) of \(quiz.questions.count) right. If you don't pass, you can try again after 24 hours.")
            }
        }
        .navigationTitle("Quiz")
        .navigationBarTitleDisplayMode(.inline)
        .alert(
            result?.passed == true ? "You passed" : "Not this time",
            isPresented: Binding(get: { result != nil }, set: { if !$0 { result = nil } }),
            presenting: result
        ) { _ in
            Button("OK") {
                // Close first: reloading removes the link that opened this screen.
                dismiss()
                Task { await onFinished() }
            }
        } message: { result in
            Text("You got \(result.score) of \(quiz.questions.count) right." + (result.passed ? "" : " Read the guidelines, then try again after 24 hours."))
        }
    }

    private func send() {
        isWorking = true
        errorMessage = nil
        let ordered = quiz.questions.indices.compactMap { answers[$0] }
        Task {
            do {
                result = try await CentralAPIClient.shared.submitModeratorQuiz(version: quiz.version, answers: ordered)
            } catch {
                errorMessage = error.localizedDescription
            }
            isWorking = false
        }
    }
}

// MARK: - Application

@available(iOS 17.0, *)
private struct ModeratorApplicationForm: View {
    let onSent: () async -> Void
    @Environment(\.dismiss) private var dismiss

    private struct Area { let name: String; let latitude: Double; let longitude: Double }

    @State private var motivation = ""
    @State private var connections = ""
    @State private var search = ""
    @State private var area: Area?
    @State private var errorMessage: String?
    @State private var isWorking = false

    private var motivationLength: Int { motivation.trimmingCharacters(in: .whitespacesAndNewlines).count }

    var body: some View {
        Form {
            Section {
                TextField("City or area", text: $search)
                    .onSubmit { findArea() }
                    .onChange(of: search) { area = nil }
                if let area {
                    Label(area.name, systemImage: "mappin.and.ellipse")
                } else {
                    Button("Find") { findArea() }
                        .disabled(search.trimmingCharacters(in: .whitespaces).isEmpty || isWorking)
                }
            } header: {
                Text("Home area")
            } footer: {
                Text("Your queues show nearby places first. Only the approximate location is saved.")
            }
            Section {
                TextField("Why would you like to moderate?", text: $motivation, axis: .vertical).lineLimit(4...10)
            } header: {
                Text("Why you")
            } footer: {
                Text("\(motivationLength)/1000 · at least 20 characters")
            }
            Section {
                TextField("Businesses or groups (optional)", text: $connections, axis: .vertical).lineLimit(2...6)
            } header: {
                Text("Connections")
            } footer: {
                Text("List any business or group you own, work for or are close to. You can't check anything about them. Only the owner sees this.")
            }
            Section {
                Button { send() } label: {
                    if isWorking { ProgressView() } else { Text("Send application") }
                }
                .disabled(area == nil || !(20...1_000).contains(motivationLength) || connections.count > 500 || isWorking)
                if let errorMessage { Text(errorMessage).font(.footnote).foregroundStyle(.red) }
            }
        }
        .navigationTitle("Apply")
        .navigationBarTitleDisplayMode(.inline)
    }

    private func findArea() {
        let query = search.trimmingCharacters(in: .whitespaces)
        guard !query.isEmpty, !isWorking else { return }
        isWorking = true
        errorMessage = nil
        Task {
            do {
                let places = try await CLGeocoder().geocodeAddressString(query)
                if search.trimmingCharacters(in: .whitespaces) == query, let place = places.first, let location = place.location {
                    let name = [place.locality ?? place.name, place.administrativeArea].compactMap { $0 }.joined(separator: ", ")
                    area = Area(
                        name: String((name.isEmpty ? query : name).prefix(80)),
                        latitude: location.coordinate.latitude, longitude: location.coordinate.longitude
                    )
                }
            } catch {
                errorMessage = "That place wasn't found. Check the spelling and your connection."
            }
            isWorking = false
        }
    }

    private func send() {
        guard let area else { return }
        isWorking = true
        errorMessage = nil
        Task {
            do {
                try await CentralAPIClient.shared.applyToModerate(
                    motivation: motivation, homeAreaName: area.name,
                    homeLatitude: area.latitude, homeLongitude: area.longitude, connections: connections
                )
                // Close first: reloading removes the link that opened this screen.
                dismiss()
                await onSent()
            } catch {
                errorMessage = error.localizedDescription
            }
            isWorking = false
        }
    }
}
