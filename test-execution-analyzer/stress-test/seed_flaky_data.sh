#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${1:-http://localhost:8080}"
API_KEY="${TESTVIZ_API_KEY:-dev-secret-123}"
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

post_file() {
  local file="$1"
  curl -sS -o /dev/null -w "HTTP %{http_code}\n" \
    -X POST \
    -H "X-API-KEY: ${API_KEY}" \
    -F "file=@${file};type=application/xml" \
    "${BASE_URL}/api/reports/upload"
}

echo "Seeding 5 JUnit runs with PASS/FAIL flips..."
post_file "${DIR}/junit_pass.xml"   # run 1: PASS
post_file "${DIR}/junit_fail.xml"   # run 2: FAIL (flip 1)
post_file "${DIR}/junit_pass.xml"   # run 3: PASS (flip 2)
post_file "${DIR}/junit_pass.xml"   # run 4: PASS
post_file "${DIR}/junit_fail.xml"   # run 5: FAIL (flip 3)

echo "Fetching analytics..."
echo "--- /api/reports/latest ---"
curl -sS "${BASE_URL}/api/reports/latest"; echo

echo "--- /api/reports/trends ---"
curl -sS "${BASE_URL}/api/reports/trends"; echo

echo "--- /api/reports/flaky ---"
curl -sS "${BASE_URL}/api/reports/flaky"; echo

echo "Done."
