#!/usr/bin/env bash
# Builds and tests every project folder, and checks each one gives the expected result.
# The starter and the capstone start are meant to have failing tests.
set -uo pipefail
cd "$(dirname "$0")/.."
status=0
check() {
  local dir=$1 expected=$2
  local out
  out=$(cd "$dir" && ./gradlew -q test --rerun 2>&1 | grep -E '^(✅|❌)' | tail -1)
  if [[ "$out" == "$expected" ]]; then
    printf '✅ %-32s %s\n' "$dir" "$out"
  else
    printf '❌ %-32s expected "%s" but got "%s"\n' "$dir" "$expected" "$out"
    status=1
  fi
}
check starter                          "❌ 9 of 9 tests failed"
check checkpoints/01-prologue           "✅ 9 tests passed"
check checkpoints/02-flat-stage         "✅ 18 tests passed"
check checkpoints/03-intermediate-sprint "✅ 26 tests passed"
check checkpoints/04-team-presentation  "✅ 32 tests passed"
check checkpoints/05-the-jerseys        "✅ 40 tests passed"
check checkpoints/06-route-book         "✅ 46 tests passed"
check checkpoints/07-descent            "✅ 52 tests passed"
check checkpoints/08-neutral-service    "✅ 57 tests passed"
check checkpoints/09-time-checks        "✅ 62 tests passed"
check checkpoints/10-live-race          "✅ 68 tests passed"
check checkpoints/11-finish-line        "✅ 76 tests passed"
check checkpoints/12-live-coverage      "✅ 80 tests passed"
check queen-stage                      "❌ 10 of 90 tests failed"
check checkpoints/99-queen-stage        "✅ 90 tests passed"
exit $status
