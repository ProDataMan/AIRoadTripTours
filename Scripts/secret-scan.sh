#!/usr/bin/env bash
# Scans tracked, untracked (non-ignored) and staged files for likely API keys. Values are redacted.
# Usage: bash Scripts/secret-scan.sh
#
# Exit code is 1 when the scan finds a likely secret, so this can be a pre-commit hook:
#   printf '#!/bin/sh\nbash Scripts/secret-scan.sh\n' > .git/hooks/pre-commit
#   chmod +x .git/hooks/pre-commit

set -u
ROOT="$(git rev-parse --show-toplevel 2>/dev/null)" || { echo "Not inside a git repository." >&2; exit 2; }
cd "$ROOT" || exit 2

# Google keys, xAI, OpenAI, Anthropic, GitHub tokens, Slack tokens, private key blocks.
PATTERN='(AIza[0-9A-Za-z_-]{35}|xai-[0-9A-Za-z]{30,}|sk-(proj-|ant-)?[0-9A-Za-z_-]{30,}|gh[pousr]_[0-9A-Za-z]{36}|xox[baprs]-[0-9A-Za-z-]{10,}|-----BEGIN [A-Z ]*PRIVATE KEY-----)'

scan() {
  local hits
  # Tracked and untracked (non-ignored) files plus anything staged.
  hits="$( { git grep --untracked -I -n -E "$PATTERN" -- . ':!Scripts/secret-scan.sh' 2>/dev/null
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

scan
