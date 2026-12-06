#!/usr/bin/env bash
# Language gate: Homa never calls providers "pros" (Features page, plan §7).
# Scans code and copy, never docs/ (which quote the rule).
set -euo pipefail
cd "$(dirname "$0")/.."

targets=()
for dir in backend/src backend/scripts app/src console/src; do
  [ -d "$dir" ] && targets+=("$dir")
done

if grep -rniw --include='*' -- 'pros' "${targets[@]}"; then
  echo "Language check failed: use 'provider', never 'pros'." >&2
  exit 1
fi
echo "Language check: no 'pros' in ${targets[*]}"
