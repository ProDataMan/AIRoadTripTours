import Foundation
import Testing
@testable import AIRoadTripToursServices

@Suite("Moderator program")
struct ModeratorProgramTests {

    /// Captured from the real server for someone on probation, then shortened.
    private let response = #"""
    {
        "guidelines": [
            "Accuracy: approve only what you know is true or have checked. If you can't confirm it, reject it with a reason."
        ],
        "application": {
            "note": "Welcome!",
            "submittedAt": "2026-12-29T08:58:55Z",
            "quizScore": 8,
            "status": "probation",
            "probationEndsAt": "2027-01-28T08:59:01Z",
            "homeAreaName": "San Francisco",
            "id": "E4F0BEDD-04F1-4CA5-8768-F83FE9CE17ED",
            "motivation": "I like checking facts."
        },
        "isModerator": true,
        "canApply": false,
        "requirements": [
            {
                "key": "account_age",
                "label": "Account at least 7 days old",
                "met": true,
                "progress": "7 of 7 days"
            },
            {
                "key": "strikes",
                "label": "No strikes",
                "met": true,
                "progress": "0 strikes"
            },
            {
                "key": "quiz",
                "label": "Quiz passed",
                "met": true,
                "progress": "Passed"
            }
        ],
        "canStepDown": true,
        "foundingPeriod": true,
        "quiz": {
            "passed": true,
            "lastScore": 8,
            "version": 1,
            "questions": [
                {
                    "options": [
                        "Approve it, because the reviewers liked it",
                        "Reject it, and say what source would help",
                        "Approve it with a note that it's unconfirmed"
                    ],
                    "text": "A detail sounds plausible, but you can't confirm it anywhere. What do you do?"
                }
            ],
            "passMark": 7
        }
    }
    """#

    @Test("Reads the server's response")
    func decodes() throws {
        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .iso8601
        let program = try decoder.decode(CentralAPIClient.ModeratorProgram.self, from: Data(response.utf8))
        #expect(program.isModerator)
        #expect(program.canStepDown)
        #expect(!program.canApply)
        #expect(program.application?.status == "probation")
        #expect(program.application?.note == "Welcome!")
        #expect(program.application?.probationEndsAt != nil)
        #expect(program.quiz.passed)
        #expect(program.quiz.questions.first?.options.count == 3)
        #expect(program.requirements.map(\.key) == ["account_age", "strikes", "quiz"])
    }
}
