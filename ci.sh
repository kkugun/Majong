#!/usr/bin/env bash
# GitHub Actions에서 호출: 빌드 → 성공하면 "latest" 릴리스에 APK, 실패하면 "build-log" 릴리스에 오류 요약
set -uo pipefail
PROJ="$(cd "$(dirname "$0")" && pwd)"
cd "$PROJ"
chmod +x gradlew
./gradlew assembleDebug --no-daemon 2>&1 | tee "$PROJ/build.log"
status=${PIPESTATUS[0]}
cd "${GITHUB_WORKSPACE:-$PROJ}"
gh release delete build-log -y --cleanup-tag >/dev/null 2>&1 || true
if [ "$status" -ne 0 ]; then
  {
    echo "빌드 실패 (${GITHUB_SHA:0:7})"
    echo '```'
    grep -E '^e: |error:|Unresolved|FAILED' "$PROJ/build.log" | head -60
    grep -A6 'What went wrong' "$PROJ/build.log" | head -20
    echo '```'
  } > build-notes.md
  gh release create build-log --title "빌드 실패 로그" --notes-file build-notes.md --prerelease || true
  exit 1
fi
cp "$PROJ/app/build/outputs/apk/debug/app-debug.apk" RiichiMahjong.apk
gh release delete latest -y --cleanup-tag || true
gh release create latest RiichiMahjong.apk --title "최신 빌드" --notes "자동 빌드 ${GITHUB_SHA:0:7}"
