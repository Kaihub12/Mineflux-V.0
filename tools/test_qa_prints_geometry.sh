#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out="$(mktemp -d)"
trap 'rmdir "$out" 2>/dev/null || true' EXIT
mapfile -d '' -t core < <(find src/main/java/br/com/mineflux/core -name '*.java' -print0 | sort -z)
if command -v javac >/dev/null; then compiler=(javac); else compiler=(java -m jdk.compiler/com.sun.tools.javac.Main); fi
"${compiler[@]}" -encoding UTF-8 -d "$out" "${core[@]}" tools/fixtures/qa_prints/QaPrintGeometryTest.java tools/fixtures/mf_admin/MfAdminContractTest.java tools/QaViewsProof.java tools/TestPolicyTest.java tools/TestCatalogBackendTest.java tools/AdminPolicyTest.java
java -cp "$out" MfAdminContractTest
java -cp "$out" TestPolicyTest
java -cp "$out" TestCatalogBackendTest
java -cp "$out" AdminPolicyTest
java -Xmx1G -cp "$out" QaViewsProof . docs/QA_MF_GEOMETRY.tsv
java -Xmx1G -cp "$out" QaPrintGeometryTest tools/fixtures/qa_prints/geometry.tsv
"${compiler[@]}" -encoding UTF-8 -cp "$out" -d "$out" src/main/java/br/com/mineflux/client/TestsLayout.java src/test/java/br/com/mineflux/client/TestsLayoutContractTest.java src/test/java/br/com/mineflux/core/qa/AdminRequestIdentityTest.java
java -cp "$out" br.com.mineflux.client.TestsLayoutContractTest
java -cp "$out" br.com.mineflux.core.qa.AdminRequestIdentityTest
# Remove only compiled verifier output inside our fresh mktemp dir.
find "$out" -type f -name '*.class' -delete
find "$out" -type d -empty -delete
