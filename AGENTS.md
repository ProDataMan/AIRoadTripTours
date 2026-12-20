# AI Road Trip Tours · start here

This is the entry point for any contributor, human or AI (Claude, ChatGPT/Codex, Grok, Gemini, Copilot). Everything needed to resume work is in this repository. No earlier conversation is required.

## Read in this order

1. **[docs/handoff/HANDOFF.md](docs/handoff/HANDOFF.md)**: read the *Resume here* section first. It gives the current state, the active branch and the next concrete task.
2. **[docs/handoff/CONTEXT.md](docs/handoff/CONTEXT.md)**: what the product is, how the code is laid out, which services it calls and which docs are current or historical.
3. **[docs/handoff/SKILLS.md](docs/handoff/SKILLS.md)**: build, test and debugging procedures you can run from any assistant or terminal.
4. Open other docs only when the task needs them. CONTEXT.md lists them with their status. Most root-level `*.md` files are historical snapshots, so reading all of them uses up context without telling you how the project stands now.

Quick orientation: `bash Scripts/handoff-status.sh` prints the branch, recent commits, uncommitted files, the current *Resume here* block and a secret scan of the working tree.

## Ground rules

1. **Check git first.** Run `git status`, check the current branch, read `git log -10` and review open PRs. Keep unrelated work intact. Never force-push `master`.
2. **This repo is public. Never commit secrets.** API keys belong in `.env` (iOS/Swift, gitignored), `AIRoadTripToursAndroid/gradle.properties` (Android, gitignored) or a local, unshared Xcode scheme. Use placeholders such as `your_api_key_here` in docs. Run the secret scan in `Scripts/handoff-status.sh` before every commit.
3. **Keep both platforms in mind.** iOS (Swift package plus Xcode app) is the reference implementation. When you change shared behaviour (narration, POI selection, cost tracking, tour flow), note the Android impact in HANDOFF.md even if you do not port it.
4. **Mark verification honestly.** Say whether a check ran on a Mac or Android toolchain, in a simulator, on a device or not at all. Never call untested behaviour "working".
5. **Ask the owner before** spending money (paid API calls at volume, cloud resources), publishing to the App Store or Play Store, rewriting git history, or deleting docs.

## Required checkpoint for every development cycle

A cycle ends when you finish a task, pause, hit a blocker, switch models, hand work to someone else or **approach your context/token limit**. A chat summary is not a checkpoint. Only the repository is.

- **Before starting:** read *Resume here* and check it against the branch and the latest diff. Name the task you are taking on and the constraints that still apply.
- **During work:** checkpoint after each meaningful milestone. If your context is filling up, checkpoint **before** you run out: write down unfinished edits, failing tests and the exact next step while you still have the details.
- **Before stopping:** rewrite *Resume here* in HANDOFF.md (date, branch, state, first concrete next action). Append a dated log entry using the template in that file. Keep earlier entries.
- **Keep knowledge current:** update CONTEXT.md when architecture, services or doc status change, SKILLS.md when you learn a reusable procedure and README.md when features or setup change.
- **Persist and verify:** commit the handoff together with the work on the active branch. When you are authorised to push, push and confirm the remote branch contains the checkpoint. Without write access, leave a patch or the exact handoff text and say what remains unpublished.
- **Report:** the branch, checkpoint commit, checks run, open items and the next action.

## Suggested restart prompt

> Read AGENTS.md and the documents it links on the active branch of ProDataMan/AIRoadTripTours. Run `bash Scripts/handoff-status.sh`, compare HANDOFF.md with the latest diff and continue with the next task under *Resume here*. Update the handoff before you stop or run low on context.
