#!/usr/bin/env bash
set -euo pipefail
script="$(cd "$(dirname "$0")" && pwd)/ci_gradle_build.sh"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
cd "$tmp"
export GRADLE_RETRY_DELAY_SECONDS=0
cat > gradlew <<'MOCK'
#!/usr/bin/env bash
n=0
[[ ! -f calls ]] || read -r n < calls
n=$((n+1)); echo "$n" > calls
printf '%s\n' "$MINEFLUX_MAVEN_ROUTE" >> routes_seen
case "$CASE" in
  recovered)
    if [[ "$n" -eq 1 ]]; then
      echo 'Received status code 429 from server: Too Many Requests'; exit 1
    fi
    exit 0;;
  compile) echo 'error: cannot find symbol'; exit 7;;
  exhausted) echo 'Received status code 503 from server'; exit 9;;
  mixed) echo 'Received status code 429 from server'; echo 'error: cannot find symbol'; exit 8;;
  success) exit 0;;
esac
MOCK
for test in 'recovered:0:2' 'compile:7:1' 'exhausted:9:3' 'mixed:8:1' 'success:0:1'; do
  IFS=: read -r CASE expected count <<< "$test"
  export CASE
  rm -f calls routes_seen
  status=0
  bash "$script" || status=$?
  [[ "$status" -eq "$expected" && "$(cat calls)" -eq "$count" ]]
  expected_routes=$(printf '%s\n' central google repo1 | head -n "$count")
  [[ "$(cat routes_seen)" == "$expected_routes" ]]
done
echo 'OK: recuperação HTTP, limite de tentativas e propagação de erro.'
