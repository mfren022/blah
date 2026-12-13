#!/usr/bin/env bash
# Publishes a GitHub release from a local build of the current commit, for when the workflow can't
# (say a download error that its retry didn't get past). The tag, name, notes and APK file name match
# what the workflow publishes, so Obtainium treats it like any other update.
#
# Needs gh signed in with write access to the repo, jq, and a pushed commit. From TrophyTracker/:
#   ./gradlew :app:assembleRelease && tools/publish_release.sh
set -euo pipefail
cd "$(dirname "$0")/.."

repo="${REPO:-mfren022/blah}"
meta=app/build/outputs/apk/release/output-metadata.json
apk=app/build/outputs/apk/release/app-release.apk

fail() { echo "$*" >&2; exit 1; }

[ -f "$meta" ] && [ -f "$apk" ] || fail "No release build: run ./gradlew :app:assembleRelease first."
git diff --quiet HEAD -- app/src app/build.gradle.kts build.gradle.kts settings.gradle.kts gradle tools \
  || fail "There are uncommitted changes to the app: commit, push and rebuild first."
[ -n "$(git branch -r --contains HEAD)" ] || fail "This commit isn't pushed yet: push it first."

# The version comes from the commit time (see app/build.gradle.kts), so the build must match HEAD.
version=$(jq -r '.elements[0].versionName' "$meta")
expected="1.0.$(( ($(git log -1 --format=%ct) - 1767225600) / 60 ))"
[ "$version" = "$expected" ] || fail "The build is $version but this commit is $expected: rebuild first."

if gh api "repos/$repo/releases/tags/v$version" --silent 2>/dev/null; then
  echo "v$version is already published."
  exit 0
fi

id=$(gh api -X POST "repos/$repo/releases" \
  -f tag_name="v$version" \
  -f target_commitish="$(git rev-parse HEAD)" \
  -f name="Trophy Tracker $version" \
  -f body="$(git log -1 --format=%B)" \
  -f make_latest=true \
  --jq .id)
gh api -X POST "https://uploads.github.com/repos/$repo/releases/$id/assets?name=TrophyTracker-$version.apk" \
  -H "Content-Type: application/vnd.android.package-archive" \
  --input "$apk" --jq .browser_download_url
