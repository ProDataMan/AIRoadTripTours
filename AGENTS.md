# AI Road Trip Tours · start here

Model-independent entry point for every contributor and client. No earlier conversation is needed: the repository holds everything.

**Note:** until the open PR stack (#1 → #2 → #3 → `chore/handoff-standard`) merges, `STATE.md` lives on `chore/handoff-standard` instead of master; read and edit it there. Delete this note once it is on master.

**Read first:** [STATE.md](STATE.md) (current state, next action, claims) · [project context](docs/CONTEXT.md) (architecture, services, which docs are current) · [development skill](skills/roadtrip-dev/SKILL.md) · [README.md](README.md) · [Central API](Server/README.md) · [requirements](ProjectRequirements/). Most root-level `*.md` files are historical snapshots; CONTEXT.md says which to skip. History and past decisions are in [devlog/](devlog/).

## Project guardrails

- **Secrets.** This repo is public. Keys belong in `.env` (iOS/Swift), `AIRoadTripToursAndroid/gradle.properties` (Android) or a local, unshared Xcode scheme, never in source or docs. Run `bash Scripts/secret-scan.sh` before every commit.
- **Platforms.** iOS (Swift package plus Xcode app) is the reference implementation. When shared behaviour changes (narration, POI selection, cost tracking, tour flow), record the Android impact in the devlog entry even if you don't port it.
- **Cost.** Free sources first. Keep the backend small and scaled to zero. Ask the owner before spending money: paid API calls at volume, or new cloud resources.
- **Owner approval.** Also ask before publishing to the App Store or Play Store, deploying the Central API, rewriting git history or deleting docs. Never force-push master.
- **Tests.** Swift: `swift test --no-parallel` on a Mac. Server: `cd Server && swift test`. Android: `cd AIRoadTripToursAndroid && ./gradlew assembleDebug test`. CI (`ios-ci.yml`, `server-ci.yml`) covers iOS and the server; there is no Android CI, so say where Android changes were checked.
- **Merging.** master has no deploy step (the Central API deploy is a manual workflow). Merge when iOS and Server CI pass.

## Shared workflow · same in every ProDataMan repo

GitHub is the only source of truth. Model memory, chat history and uncommitted local files are not. Every contributor follows these steps, whatever the client (phone, laptop, web) or model (Claude, ChatGPT, Gemini, Grok, Copilot or a person).

### Files

| File | What it holds | How it changes |
|---|---|---|
| `AGENTS.md` | Rules and guardrails (this file) | Rarely |
| `CLAUDE.md`, `CHATGPT.md`, `GEMINI.md`, `GROK.md` | One-line pointers to this file | Never |
| `STATE.md` | Current state, next action and claims. At most one screen | **Replaced** at every checkpoint, **on master only** |
| `devlog/` | History: one file per session, `YYYY-MM-DD-<slug>.md` | New file per session; never edit old ones |
| `skills/<name>/SKILL.md` | Reusable procedures (how to test, deploy, debug) | When a procedure changes |
| Spec, API and README files named below | Requirements, interfaces and setup | When behaviour changes |

### Start of every session

1. Get the latest: `git fetch --all --prune`, check out the branch you'll work on and `git pull --ff-only`. On a laptop, `bash Scripts/resume.sh` does the fetch and prints branch status, STATE.md, open PRs and recent CI. A client that can't run scripts reads `STATE.md` on master and the open pull requests on GitHub.
2. Read `STATE.md` and the skills it names. Read `devlog/` only when you need history.
3. Claim the task before you edit anything (next section).

### Claims · stop two sessions doing the same work

`STATE.md` on master has a **Claims** table: task, branch, who (client and model), claimed and expires (UTC). Default expiry is 4 hours after claiming.

- **To claim:** pull master, add your row, commit only `STATE.md` with message `claim: <task>`, push to master. If the push is rejected, someone else changed STATE.md first: pull, re-read and choose again. Never force-push.
- **Live claim:** don't start that task. Pick another, or ask the owner.
- **Expired claim:** you may take it over; say so in your devlog entry.
- **Release:** remove your row when you checkpoint.

### Checkpoint · when you finish, pause, hit a blocker, switch model or device, or context runs low

1. On your branch, add `devlog/YYYY-MM-DD-<slug>.md` from the template below.
2. Update the spec, API, README or `skills/` if behaviour, interfaces, setup or a reusable procedure changed.
3. Commit code and docs together in **one** commit and push. API and phone clients use a single multi-file commit too (for example the GitHub tool's push_files), never one commit per file.
4. On master, replace `STATE.md`: active branch and PR, what is verified, the next action with its starting file and success condition, blockers, and claims with yours removed. Push.
5. Confirm both pushes reached GitHub. Report the branch, commit, checks run with results, what is still unverified, and the next action. Never claim a save you haven't seen on the remote.

### Branches and merging

- Work on a branch with a draft PR. The list of open PRs is the list of active work.
- Never edit `STATE.md` on a branch. It lives on master so every client reads the same copy and merges never conflict on it.
- `master` holds the latest merged, tested work. Merge when CI passes and the guardrails below allow it.

### Verification

- Report exactly what ran and what it returned. "Written, not run" is an honest status; "should pass" is not a result.
- A client that can't build or test (phone, web chat) pushes to a branch and lets CI run the checks. The next session reads the CI result before building on that work.
- Keep these separate: implemented, tested, deployed, activated.
- Keep secrets, personal data, private media and chat transcripts out of Git. Check the diff before every push.

### Devlog template

```markdown
# YYYY-MM-DD · <task> · complete | partial | blocked

- Branch, base commit, last verified commit; client and model
- Goal, acceptance criterion and owner decisions
- Changes (paths) and why
- Checks run with results; checks not run
- Unfinished work and blockers
- Next action, starting file, success condition
```
