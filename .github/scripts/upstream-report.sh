#!/usr/bin/env bash
# Lists the NuvioMedia/NuvioTV commits this fork has not taken yet, for the weekly upstream check.
#
# This fork takes upstream changes by cherry-picking: a full merge conflicts with its own changes.
# So nothing is merged here. Each upstream commit from the last $DAYS days is tried on its own
# against the checked-out branch and reported as clean, conflicting (with the files) or already
# here. Expects an "upstream" remote that has been fetched. Writes Markdown to
# $GITHUB_STEP_SUMMARY (stdout when unset). The working tree is left as it was.
set -euo pipefail

days="${DAYS:-8}"
summary="${GITHUB_STEP_SUMMARY:-/dev/stdout}"
upstream_ref="${UPSTREAM_REF:-upstream/dev}"
repo_url="https://github.com/NuvioMedia/NuvioTV"

if [ -n "$(git status --porcelain)" ]; then
  echo "::error::The working tree has changes; run this on a clean checkout." >&2
  exit 1
fi

# Upstream commits with no equivalent patch here (a cherry-pick counts as taken).
total=$(git log --no-merges --cherry-pick --right-only --format=%H "HEAD...$upstream_ref" | grep -c . || true)
recent=$(git log --no-merges --cherry-pick --right-only --reverse \
  --since="$days days ago" --format=%H "HEAD...$upstream_ref")
recent_count=$(printf '%s' "$recent" | grep -c . || true)

clean=()
conflict=()
present=()
cleanup() { git cherry-pick --abort >/dev/null 2>&1 || true; git reset --hard -q HEAD; }
trap cleanup EXIT

for c in $recent; do
  subject=$(git log -1 --format=%s "$c" | sed 's/|/\\|/g')
  row="| [\`${c:0:9}\`]($repo_url/commit/$c) | $subject |"
  if git cherry-pick --no-commit "$c" >/dev/null 2>&1; then
    if git diff --cached --quiet; then present+=("$row"); else clean+=("$row"); fi
  else
    files=$(git diff --name-only --diff-filter=U | sed 's#^app/src/##' | sed 's/.*/`&`/' | paste -sd, - | sed 's/,/, /g')
    if [ -z "$files" ] && git diff --cached --quiet; then
      present+=("$row")
    else
      conflict+=("$row ${files:-(see a local cherry-pick)} |")
    fi
  fi
  cleanup
done

{
  echo "## Upstream commits not taken yet"
  echo
  echo "$total upstream commits have no equivalent here in all; $recent_count are from the last $days days."
  echo "Each commit was tried on its own against dev. Clean means it applies, not that it builds: take"
  echo "them with \`git cherry-pick -x <sha>\` (oldest first), then run the unit tests. A conflict can also"
  echo "mean the commit needs an earlier upstream commit, or touches a screen this fork removed."
  echo
  echo "### Apply cleanly (${#clean[@]})"
  if [ ${#clean[@]} -gt 0 ]; then echo; echo "| Commit | Subject |"; echo "|---|---|"; printf '%s\n' "${clean[@]}"; fi
  echo
  echo "### Conflict (${#conflict[@]})"
  if [ ${#conflict[@]} -gt 0 ]; then echo; echo "| Commit | Subject | Files |"; echo "|---|---|---|"; printf '%s\n' "${conflict[@]}"; fi
  echo
  echo "### Already here (${#present[@]})"
  if [ ${#present[@]} -gt 0 ]; then echo; echo "| Commit | Subject |"; echo "|---|---|"; printf '%s\n' "${present[@]}"; fi
} >> "$summary"

echo "::notice::${#clean[@]} clean, ${#conflict[@]} conflicting, ${#present[@]} already here, of $recent_count upstream commits from the last $days days ($total not taken in all)."
