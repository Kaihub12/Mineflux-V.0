#!/usr/bin/env bash
# Uso: bash tools/check_docs.sh [commit-base]
set -euo pipefail
base="${1:-HEAD~1}"
changed="$(git diff --name-only "$base"...HEAD)"

if ! grep -qE '^(src/|build\.gradle$|settings\.gradle$|gradle\.properties$)' <<<"$changed"; then
  echo "Sem mudança no mod: documentação não exigida."
  exit 0
fi

fail=0
version="$(sed -n 's/^mod_version[[:space:]]*=[[:space:]]*//p' gradle.properties | tr -d '\r ')"
[ -n "$version" ] || { echo "ERRO: mod_version não encontrado."; exit 1; }

for doc in CHANGELOG.md PROJECT_STATE.md; do
  grep -qxF "$doc" <<<"$changed" || { echo "ERRO: $doc não foi atualizado."; fail=1; }
done
for doc in README.md CHANGELOG.md PROJECT_STATE.md; do
  grep -qF "$version" "$doc" || { echo "ERRO: $doc não cita a versão $version."; fail=1; }
done

[ "$fail" -eq 0 ] && echo "Documentação OK ($version)."
exit "$fail"
