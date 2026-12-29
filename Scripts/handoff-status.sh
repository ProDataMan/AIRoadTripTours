#!/usr/bin/env bash
# Prints a context snapshot for whoever picks up the work next (human or AI model)
# and scans tracked and staged files for likely API keys.
#
# Usage:  bash Scripts/handoff-status.sh            # snapshot + secret scan
#         bash Scripts/handoff-status.sh --scan     # secret scan only (use before commit)
#
# Exit code is 1 when the scan finds a likely secret, so this can be a pre-commit hook:
#   printf '#!/bin/sh\nbash Scripts/handoff-status.sh --scan\n' > .git/hooks/pre-commit
#   chmod +x .git/hooks/pre-commit

set -u
ROOT="$(git rev-parse --show-toplevel 2>/dev/null)" || { echo "Not inside a git repository." >&2; exit 2; }
cd "$ROOT" || exit 2
HANDOFF="docs/handoff/HANDOFF.md"

# Google keys, xAI, OpenAI, Anthropic, GitHub tokens, Slack tokens, private key blocks.
PATTERN='(AIza[0-9A-Za-z_-]{35}|xai-[0-9A-Za-z]{30,}|sk-(proj-|ant-)?[0-9A-Za-z_-]{30,}|gh[pousr]_[0-9A-Za-z]{36}|xox[baprs]-[0-9A-Za-z-]{10,}|-----BEGIN [A-Z ]*PRIVATE KEY-----)'

scan() {
  local hits
  # Tracked and untracked (non-ignored) files plus anything staged.
  hits="$( { git grep --untracked -I -n -E "$PATTERN" -- . ':!Scripts/handoff-status.sh' 2>/dev/null
             git diff --cached -U0 | grep -E '^\+' | grep -n -E "$PATTERN" 2>/dev/null | sed 's/^/staged:/'; } \
           | sed -E 's/(AIza|xai-|sk-|gh[pousr]_|xox[baprs]-)([0-9A-Za-z_-]{4})[0-9A-Za-z_-]+/\1\2…REDACTED/g' )"
  if [ -n "$hits" ]; then
    echo "!! Possible secrets found (values redacted):"
    echo "$hits"
    echo "!! Move them to .env / gradle.properties (both gitignored), then rotate any key that was ever pushed."
    return 1
  fi
  echo "Secret scan: clean."
  return 0
}

if [ "${1:-}" = "--scan" ]; then scan; exit $?; fi

echo "== Repository ============================================="
echo "Branch:   $(git branch --show-current)"
echo "Upstream: $(git rev-parse --abbrev-ref --symbolic-full-name @{u} 2>/dev/null || echo 'none')"
echo "HEAD:     $(git log -1 --format='%h %ad %s' --date=short)"
echo
echo "== Recent commits ========================================="
git log -10 --format='%h %ad %s' --date=short
echo
echo "== Uncommitted changes ===================================="
if [ -z "$(git status --porcelain)" ]; then echo "(clean)"; else git status --short; fi
echo
echo "== Resume here (from $HANDOFF) ==="
if [ -f "$HANDOFF" ]; then
  awk '/^## Resume here/{p=1} p&&/^## /&&!/^## Resume here/{exit} p' "$HANDOFF"
else
  echo "Missing $HANDOFF. Create it from the template in AGENTS.md."
fi
echo
echo "== Secret scan ============================================"
scan
