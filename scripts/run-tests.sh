#!/usr/bin/env bash
set -e
cd "$(dirname "$0")/.."
(cd backend && ./mvnw -B test)
(cd frontend && npm test && npm run build)
echo "All tests and the build passed."
