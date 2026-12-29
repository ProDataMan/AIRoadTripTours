import Foundation

public enum ModeratorApplicationStatus: String, Codable, Sendable {
    /// Waiting for the owner.
    case pending
    case declined
    /// Approved and moderating, with every check audited until the owner confirms.
    case probation
    case confirmed
    case removed
    case steppedDown = "stepped_down"
}

/// What the eligibility rules look at.
public struct ModeratorRecord: Sendable, Equatable {
    public var accountAgeDays: Int
    public var strikes: Int
    public var xp: Int
    /// Reviews of details that were approved or rejected in the end.
    public var decidedReviews: Int
    public var agreedReviews: Int
    public var passedQuiz: Bool

    public init(accountAgeDays: Int, strikes: Int, xp: Int, decidedReviews: Int, agreedReviews: Int, passedQuiz: Bool) {
        self.accountAgeDays = accountAgeDays
        self.strikes = strikes
        self.xp = xp
        self.decidedReviews = decidedReviews
        self.agreedReviews = agreedReviews
        self.passedQuiz = passedQuiz
    }

    public var agreementPercent: Int { decidedReviews == 0 ? 0 : agreedReviews * 100 / decidedReviews }
}

public struct ModeratorRequirement: Codable, Sendable, Equatable {
    public let key: String
    public let label: String
    /// Where the person stands now, e.g. "3 of 7 days".
    public let progress: String
    public let met: Bool
}

/// Who can apply to moderate, and for how long the waits last. See docs/features/COMMUNITY_DETAILS.md.
public enum ModeratorRules {
    public static let probationDays = 30
    public static let reapplyAfterDays = 30
    public static let motivationLength = 20...1_000
    public static let maximumConnectionsLength = 500
    public static let maximumNoteLength = 500

    /// During the founding period a short account age and the quiz are enough, because nobody can have a long record yet.
    public static func requirements(_ record: ModeratorRecord, foundingPeriod: Bool) -> [ModeratorRequirement] {
        let days = foundingPeriod ? 7 : 30
        var list = [
            ModeratorRequirement(
                key: "account_age", label: "Account at least \(days) days old",
                progress: "\(min(record.accountAgeDays, days)) of \(days) days", met: record.accountAgeDays >= days
            ),
            ModeratorRequirement(
                key: "strikes", label: "No strikes",
                progress: record.strikes == 1 ? "1 strike" : "\(record.strikes) strikes", met: record.strikes == 0
            ),
        ]
        if !foundingPeriod {
            list += [
                ModeratorRequirement(
                    key: "level", label: "Trusted Reviewer level",
                    progress: "\(record.xp) of 1500 XP", met: XPLevel.level(forXP: record.xp) == .trustedReviewer
                ),
                ModeratorRequirement(
                    key: "reviews", label: "50 reviews of details that were decided",
                    progress: "\(record.decidedReviews) of 50", met: record.decidedReviews >= 50
                ),
                ModeratorRequirement(
                    key: "agreement", label: "85% of those reviews matched the outcome",
                    progress: "\(record.agreementPercent)%",
                    met: record.decidedReviews > 0 && record.agreedReviews * 100 >= record.decidedReviews * 85
                ),
            ]
        }
        list.append(ModeratorRequirement(
            key: "quiz", label: "Quiz passed", progress: record.passedQuiz ? "Passed" : "Not passed yet", met: record.passedQuiz
        ))
        return list
    }

    public static let guidelines = [
        "Accuracy: approve only what you know is true or have checked. If you can't confirm it, reject it with a reason.",
        "Sources: prefer museums, parks, local archives, newspapers and official sites. A copied blog post or an AI answer is not a source.",
        "Safety: reject anything that distracts a driver or sends someone onto private or dangerous ground, even if it's true.",
        "Privacy: reject photos with recognizable faces or readable license plates, and stories about private people.",
        "Fairness: never check your own work, or anything about a business, person or group you're connected to. Leave it for someone else.",
        "Kindness: a real person wrote it. Say what was wrong and how to fix it.",
    ]
}

/// Marked on the server; `correct` must never be sent to a client.
public enum ModeratorQuiz {
    /// Raise this when questions change, so answers to an older set aren't marked against the new one.
    public static let version = 1
    public static let passMark = 7
    public static let retryAfter: TimeInterval = 86_400

    public struct Question: Sendable {
        public let text: String
        public let options: [String]
        public let correct: Int
    }

    public static let questions = [
        Question(text: "A detail sounds plausible, but you can't confirm it anywhere. What do you do?", options: [
            "Approve it, because the reviewers liked it",
            "Reject it, and say what source would help",
            "Approve it with a note that it's unconfirmed",
        ], correct: 1),
        Question(text: "Which is the best source for the year a bridge opened?", options: [
            "The transportation agency that runs the bridge",
            "A travel blog with good photos",
            "An answer from an AI assistant",
        ], correct: 0),
        Question(text: "A detail says \"pull over on the shoulder for the best view\". The view really is great. What do you do?", options: [
            "Approve it, because it's accurate",
            "Approve it if other travelers agree",
            "Reject it, because it's unsafe for drivers",
        ], correct: 2),
        Question(text: "Someone submits a detail about the cafe your sister owns. What do you do?", options: [
            "Leave it for another moderator",
            "Check it extra carefully, then approve it",
            "Reject it, so it's fair to other cafes",
        ], correct: 0),
        Question(text: "A lovely photo of a pier shows a stranger's face clearly in the foreground. What do you do?", options: [
            "Approve it, because the pier is a public place",
            "Reject it, because the person is recognizable",
            "Approve it if the caption doesn't name them",
        ], correct: 1),
        Question(text: "Three listeners report an approved detail as wrong. You find one weak source that supports it. What do you do?", options: [
            "Put it back, because it was approved before",
            "Put it back, because one source is enough",
            "Look for a better source, and reject it if you can't find one",
        ], correct: 2),
        Question(text: "A true story names a private person who lives near the road. What do you do?", options: [
            "Approve it, because it's true",
            "Reject it, because it's about a private person",
            "Approve it if it's flattering",
        ], correct: 1),
        Question(text: "You submitted a detail yourself, and it's waiting for a moderator. What do you do?", options: [
            "Wait for a different moderator to check it",
            "Approve it, because you know your sources",
            "Ask a friend with a moderator account to approve it",
        ], correct: 0),
    ]

    /// The number of right answers, or nil if the answers don't fit the questions.
    public static func score(_ answers: [Int]) -> Int? {
        guard answers.count == questions.count,
              zip(answers, questions).allSatisfy({ $1.options.indices.contains($0) }) else { return nil }
        return zip(answers, questions).filter { $0 == $1.correct }.count
    }
}
