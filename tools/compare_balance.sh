#!/usr/bin/env bash
# Mesmo simulador, parâmetros e sementes sobre as árvores anterior e candidata.
set -euo pipefail
cd "$(dirname "$0")/.."
base=${1:-bbb694b1deee749b4fa3e9a96f8d87b2b508d870}
trials=${2:-256}
expected=d9d4e0890a2e10b91a699fad7d291b7cc5bd5945
actual="$(git rev-parse --verify "$base^{tree}")"
if [[ "$actual" != "$expected" ]]; then
  printf 'Comparação recusada: a referência precisa ter a árvore publicada da rodada 0.22 (%s).\n' "$expected" >&2
  exit 2
fi
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp/base" "$tmp/classes-base" "$tmp/classes-atual"
core=src/main/java/br/com/mineflux/core
config=src/main/java/br/com/mineflux/mine/MiningConfig.java
git archive "$base" -- "$core" "$config" | tar -x -C "$tmp/base"
javac -encoding UTF-8 -d "$tmp/classes-base" "$tmp/base/$core/"*.java tools/BalanceMatrix.java tools/BalanceGeometryCompat.java
javac -encoding UTF-8 -d "$tmp/classes-atual" "$core/"*.java tools/BalanceMatrix.java tools/BalanceGeometryCompat.java
java -Xmx384m -cp "$tmp/classes-base" BalanceGeometryCompat > "$tmp/base-layout.sha"
java -Xmx384m -cp "$tmp/classes-atual" BalanceGeometryCompat > "$tmp/current-layout.sha"
diff -u "$tmp/base-layout.sha" "$tmp/current-layout.sha"
printf 'Geometria idêntica: Nexus + oito salas/poços gerados com a mesma semente.\n'
printf '\n=== Base 0.22.0 (%s) ===\n' "$base"
java -Xmx512m -cp "$tmp/classes-base" BalanceMatrix "$tmp/base/$config" "$trials"
printf '\n=== Candidata (%s) ===\n' "$(git rev-parse --short HEAD)"
java -Xmx512m -cp "$tmp/classes-atual" BalanceMatrix "$config" "$trials"
