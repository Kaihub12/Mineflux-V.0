#!/usr/bin/env bash
# Headless boundary fixtures: actual server adapter + pure production classes; Minecraft edges are stubs.
set -euo pipefail
cd "$(dirname "$0")/.."
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
javac -source 21 -target 21 -d "$out" \
  src/main/java/br/com/mineflux/core/{SnapAcceptedBatch,SnapServerEnvelope,SnapWire}.java \
  src/main/java/br/com/mineflux/mine/SnapWaveAdapter.java \
  $(find tools/fixtures/estalo/server_contract -name '*.java' | sort)
java -cp "$out" br.com.mineflux.mine.SnapWaveAdapterContractTest
