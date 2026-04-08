#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SAMPLE_XML="${1:-${SCRIPT_DIR}/sample_jacoco.xml}"
CONCURRENCY="${2:-50}"
LARGE_XML="${SCRIPT_DIR}/large_jacoco.xml"
URL="http://localhost:8080/api/reports/upload"
API_KEY="${TESTVIZ_API_KEY:-dev-secret-123}"

# One-click generation step.
python3 "${SCRIPT_DIR}/bloat_xml.py" \
  --input "${SAMPLE_XML}" \
  --output "${LARGE_XML}" \
  --multiplier 200 \
  --min-mb 20

echo "Starting ${CONCURRENCY} concurrent uploads..."

for i in $(seq 1 "${CONCURRENCY}"); do
  (
    curl -sS -o /dev/null \
      -w "Request ${i}: HTTP %{http_code}\n" \
      -X POST \
      -H "X-API-KEY: ${API_KEY}" \
      -F "file=@${LARGE_XML};type=application/xml" \
      "${URL}"
  ) &
done

wait
echo "All requests sent!"
