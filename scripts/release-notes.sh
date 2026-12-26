#!/usr/bin/env bash
# Prints the release notes of one version from CHANGELOG.md — the body of its "## [x.y.z]" section.
#
#   scripts/release-notes.sh v1.2.0 [CHANGELOG.md]
#
# The Android workflow feeds this output to the GitHub Release, so every published version
# carries the notes written for it in the changelog. A version without a section makes the
# script fail: a release must never go out with an empty or auto-generated page.
set -euo pipefail

version="${1:-}"
version="${version#v}"
file="${2:-CHANGELOG.md}"

if [ -z "$version" ]; then
  echo "usage: $0 <tag> [changelog]" >&2
  exit 2
fi
if [ ! -f "$file" ]; then
  echo "changelog not found: $file" >&2
  exit 2
fi

# The heading is matched as plain text ("## [1.2.0]" from the first character), so the dots of
# the version are literal and "1.2" can never pick the section of "1.2.0".
notes=$(awk -v ver="$version" '
  index($0, "## [" ver "]") == 1 { found = 1; next }
  found && /^## \[/ { exit }
  found { print }
' "$file")

if [ -z "${notes//[[:space:]]/}" ]; then
  echo "no release notes for $version in $file" >&2
  exit 1
fi

printf '%s\n' "$notes"
