#!/usr/bin/env bash
# Copyright 2026 Adobe
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#     http://www.apache.org/licenses/LICENSE-2.0
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SUMMARIZE="${SCRIPT_DIR}/summarize-it.js"

work=$(mktemp -d)
trap 'rm -rf "${work}"' EXIT

passing_report() {
    mkdir -p "$1"
    cat > "$1/TEST-example.xml" <<'XML'
<testsuite tests="1" failures="0" errors="0" skipped="0">
  <testcase classname="Smoke" name="passes"/>
</testsuite>
XML
}

expect_in() {
    [[ "$1" == *"$2"* ]] || { printf 'Expected "%s" in:\n%s\n' "$2" "$1" >&2; exit 1; }
}

expect_not_in() {
    [[ "$1" != *"$2"* ]] || { printf 'Did not expect "%s" in:\n%s\n' "$2" "$1" >&2; exit 1; }
}

# Every expected leg reported and passed.
passing_report "${work}/complete/it-http-6.5-reports/failsafe-reports"
passing_report "${work}/complete/it-browser-6.5-group1-playwright-reports/failsafe-reports"
out=$(node "${SUMMARIZE}" --expect http-6.5 --expect browser-6.5-group1-playwright "${work}/complete")
expect_in "${out}" "All tests passed."
expect_not_in "${out}" "Legs without test reports"
echo 'Passed complete run.'

# An expected leg uploaded nothing (issue #3115): not "All tests passed".
passing_report "${work}/missing/it-http-6.5-reports/failsafe-reports"
out=$(node "${SUMMARIZE}" --expect http-6.5 --expect browser-6.5-group1-playwright "${work}/missing")
expect_not_in "${out}" "All tests passed."
expect_in "${out}" "the run is incomplete"
expect_in "${out}" "### Legs without test reports (1)"
expect_in "${out}" "- browser-6.5-group1-playwright"
echo 'Passed missing expected leg.'

# A leg uploaded only logs, no TEST-*.xml: missing even without --expect.
passing_report "${work}/logs-only/it-http-6.5-reports/failsafe-reports"
mkdir -p "${work}/logs-only/it-http-LTS-reports/aem-logs"
out=$(node "${SUMMARIZE}" "${work}/logs-only")
expect_not_in "${out}" "All tests passed."
expect_in "${out}" "- http-LTS"
echo 'Passed leg with logs only.'

# A failing test is still listed; the missing leg is listed beside it.
mkdir -p "${work}/failing/it-http-6.5-reports"
cat > "${work}/failing/it-http-6.5-reports/TEST-failing.xml" <<'XML'
<testsuite tests="1" failures="1" errors="0" skipped="0">
  <testcase classname="Smoke" name="fails"><failure message="boom"/></testcase>
</testsuite>
XML
out=$(node "${SUMMARIZE}" --expect http-6.5 --expect http-LTS "${work}/failing")
expect_in "${out}" "### Failing tests (1)"
expect_in "${out}" "- http-LTS"
echo 'Passed failing test with a missing leg.'

# No reports at all: expected legs are still named.
mkdir -p "${work}/empty"
out=$(node "${SUMMARIZE}" --expect http-6.5 "${work}/empty")
expect_in "${out}" "_No test reports were found._"
expect_in "${out}" "- http-6.5"
echo 'Passed no reports.'

# Reports directly in the given directory (local use): unchanged behaviour.
passing_report "${work}/flat"
mkdir -p "${work}/flat/some-subdir"
out=$(node "${SUMMARIZE}" "${work}/flat")
expect_in "${out}" "All tests passed."
echo 'Passed flat report directory.'
