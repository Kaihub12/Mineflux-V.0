#!/usr/bin/env bash
# Não mascara erros de código; alterna espelhos Maven somente após falha HTTP transitória.
set -euo pipefail
log="$(mktemp)"
trap 'rm -f "$log"' EXIT
delay="${GRADLE_RETRY_DELAY_SECONDS:-30}"
routes=(central google repo1)
for attempt in 1 2 3; do
  export MINEFLUX_MAVEN_ROUTE="${routes[$((attempt - 1))]}"
  printf 'Gradle: tentativa %s/3, Maven Gson: %s\n' "$attempt" "$MINEFLUX_MAVEN_ROUTE"
  if bash ./gradlew clean build --stacktrace 2>&1 | tee "$log"; then
    exit 0
  else
    status=${PIPESTATUS[0]}
  fi
  if [[ "$status" -eq 0 ]]; then
    echo 'Falha ao registrar o log do Gradle.' >&2
    exit 1
  fi
  if [[ "$attempt" -eq 3 ]] || ! grep -Eiq '(received status code|status code|HTTP[/ ]+[^ ]* ) *(429|502|503|504)([^0-9]|$)' "$log" || grep -Eiq 'error:|Compilation failed|Task .*compileJava.*FAILED|Task .*compileTestJava.*FAILED' "$log"; then
    exit "$status"
  fi
  printf 'Falha HTTP transitória. Nova tentativa em %s segundos.\n' "$delay"
  sleep "$delay"
  delay=$((delay * 2))
done
