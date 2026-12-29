# 2026-12-28 · Adopt the shared handoff layout · complete (not merged)

- Branch `chore/handoff-standard` from `feature/central-api` 902dfbf; Claude (Opus 5.6), laptop session.
- Goal: the owner asked for the same context saving across model switches that AI-Director and Ohana_Belltown have. Based on the top of the PR stack because the older `docs/handoff/` files were last updated there.
- Changes: AGENTS.md rewritten around the shared workflow, with this repo's guardrails; new STATE.md with claims; `docs/handoff/HANDOFF.md` moved to `devlog/2026-12-20-development-history.md` (only its AGENTS.md link changed); `docs/handoff/CONTEXT.md` moved to `docs/CONTEXT.md`; `docs/handoff/SKILLS.md` moved to `skills/roadtrip-dev/SKILL.md` with front matter; CLAUDE, CHATGPT, GEMINI and GROK pointers; `Scripts/resume.sh`; `Scripts/handoff-status.sh` reduced to `Scripts/secret-scan.sh`; links and banners updated; iOS CI skips pushes that only change STATE.md or devlog/.
- Differences from the other repos: the default branch is master, and scripts live in the existing `Scripts/` (a lowercase `scripts/` would collide on macOS). `resume.sh` shows the checkout's STATE.md when master has none.
- Checks: both scripts ran, links in the changed handoff files resolve, workflow YAML parses. No application code changed; no Swift or Gradle build ran.
- Next: see STATE.md.
