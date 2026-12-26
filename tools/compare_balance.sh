#!/usr/bin/env bash
# Mesmo simulador, parâmetros e sementes sobre as árvores anterior e candidata.
set -euo pipefail
cd "$(dirname "$0")/.."
base=${1:-bbb694b1deee749b4fa3e9a96f8d87b2b508d870}
trials=${2:-256}
mode=${3:-full-hub}
case "$mode" in
  full-hub) expected=d9d4e0890a2e10b91a699fad7d291b7cc5bd5945; version=0.22.0 ;;
  mines-only) expected=abf83e7849ae54722172e92fdb09919f30e33c9b; version=0.23.0 ;;
  first-expedition|living-nexus) expected=4b2bd09628651e5be184ad495c78cfb527be5927; version=0.24.0 ;;
  *) echo "Modo de comparação desconhecido: $mode" >&2; exit 2 ;;
esac
actual="$(git rev-parse --verify "$base^{tree}")"
if [[ "$actual" != "$expected" ]]; then
  printf 'Comparação recusada: a referência precisa ter a árvore publicada da versão %s (%s).\n' "$version" "$expected" >&2
  exit 2
fi
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp/base" "$tmp/classes-base" "$tmp/classes-atual"
core=src/main/java/br/com/mineflux/core
config=src/main/java/br/com/mineflux/mine/MiningConfig.java
git archive "$base" -- "$core" "$config" | tar -x -C "$tmp/base"
javac -encoding UTF-8 -d "$tmp/classes-base" "$tmp/base/$core/"*.java tools/BalanceMatrix.java tools/BalanceGeometryCompat.java
mapfile -d '' current_core < <(find "$core" -type f -name '*.java' -print0 | sort -z)
javac -encoding UTF-8 -d "$tmp/classes-atual" "${current_core[@]}" tools/BalanceMatrix.java tools/BalanceGeometryCompat.java
java -Xmx384m -cp "$tmp/classes-base" BalanceGeometryCompat > "$tmp/base-layout.sha"
java -Xmx384m -cp "$tmp/classes-atual" BalanceGeometryCompat > "$tmp/current-layout.sha"
if [[ "$mode" == first-expedition || "$mode" == living-nexus ]]; then
  if [[ "$mode" == living-nexus ]]; then
    # Toda a grade fora do friso norte continua idêntica. A impressão integral
    # também cobre as oito novas faixas, de modo que nenhum voxel fique sem teste.
    # 0.24 → 0.48.1: o gate original continua a ser executado com o código histórico.
    # 0.48.1 → 0.49: as duas galerias são deltas autorizados explícitos; testar todo
    # o restante e cada posição/sorteio do poço contra a 0.48.1, em ambos os binários.
    v39=df2e20e04c7081f9482ba214321e7cf8e6742698
    mkdir -p "$tmp/v39" "$tmp/classes-v39"
    git archive "$v39" -- "$core" | tar -x -C "$tmp/v39"
    javac -encoding UTF-8 -d "$tmp/classes-v39" "$tmp/v39/$core/"*.java tools/BalanceGeometryCompat.java
    java -Xmx384m -cp "$tmp/classes-v39" BalanceGeometryCompat > "$tmp/v39-layout.sha"
    diff -u tools/living-nexus.geometry.sha "$tmp/v39-layout.sha"
    for version in base v39; do
      java -Xmx384m -cp "$tmp/classes-$version" BalanceGeometryCompat protected > "$tmp/$version-protected"
    done
    diff -u <(tail -n +2 "$tmp/base-protected") <(tail -n +2 "$tmp/v39-protected")
    for version in v39 atual; do
      javac -encoding UTF-8 -cp "$tmp/classes-$version" -d "$tmp/classes-$version" tools/JointMineGeometryQA.java
      java -Xmx256m -cp "$tmp/classes-$version" JointMineGeometryQA "$tmp/$version-room.sha"
      diff -u tools/joint-0.48.1-mines.sha "$tmp/$version-room.sha"
    done
    diff -u tools/joint-0.49.geometry.sha "$tmp/current-layout.sha"
    printf 'Geometria integral aprovada; poços inalterados, delta restrito às galerias e ao Nexus.\n'
  else
    diff -u "$tmp/base-layout.sha" "$tmp/current-layout.sha"
    printf 'Nexus e oito minas/poços idênticos à 0.24.0.\n'
  fi
  java -Xmx512m -cp "$tmp/classes-base" BalanceMatrix "$tmp/base/$config" "$trials" > "$tmp/base-balance"
  java -Xmx512m -cp "$tmp/classes-atual" BalanceMatrix "$config" "$trials" > "$tmp/current-balance"
  diff -u "$tmp/base-balance" "$tmp/current-balance"
  printf 'Equilíbrio idêntico em %s amostras por cenário.\n' "$trials"
  javac -encoding UTF-8 -cp "$tmp/classes-base" -d "$tmp/classes-base" tools/ExpeditionCompatibility.java
  javac -encoding UTF-8 -cp "$tmp/classes-atual" -d "$tmp/classes-atual" tools/ExpeditionCompatibility.java
  java -cp "$tmp/classes-base" ExpeditionCompatibility > "$tmp/base-expedition"
  java -cp "$tmp/classes-atual" ExpeditionCompatibility > "$tmp/current-expedition"
  diff -u "$tmp/base-expedition" "$tmp/current-expedition"
  cat "$tmp/current-expedition"
  # Alterar o mecanismo de persistência não pode alterar codecs nem economia.
  git diff --exit-code "$base" -- "$config" "$core/Economy.java" \
      src/main/java/br/com/mineflux/player/FluxBuildPresetCodec.java
  python3 tools/verify_profile_guard_balance.py "$base"
  # Exceção revisada: correção do talento com rank 0. Qualquer outra mudança nestes arquivos falha.
  for par in ProgressionCatalog:c383c20ea1c67a09f0aa6c975469e2c97f78e5ea ProgressionData:71b28fe4822473ec180734f1d4fd36338f9c3763; do
    if [[ "$(git hash-object "$core/${par%:*}.java")" != "${par#*:}" ]]; then
      echo "Mudança não revisada em ${par%:*}.java" >&2; exit 1
    fi
  done
  printf 'Configuração, saldo e codecs inalterados; a persistência exige o gate de reabertura histórica.\n'
elif [[ "$mode" == mines-only ]]; then
  diff -u <(tail -n +2 "$tmp/base-layout.sha") <(tail -n +2 "$tmp/current-layout.sha")
  printf 'Oito salas/poços idênticos à 0.23.0; o Nexus tem gate separado de circulação e migração.\n'
  java -Xmx512m -cp "$tmp/classes-base" BalanceMatrix "$tmp/base/$config" "$trials" > "$tmp/base-balance"
  java -Xmx512m -cp "$tmp/classes-atual" BalanceMatrix "$config" "$trials" > "$tmp/current-balance"
  diff -u "$tmp/base-balance" "$tmp/current-balance"
  printf 'Cenários de equilíbrio reproduzidos sem alteração em %s amostras por cenário.\n' "$trials"
else
  diff -u "$tmp/base-layout.sha" "$tmp/current-layout.sha"
  printf 'Geometria idêntica: Nexus + oito salas/poços gerados com a mesma semente.\n'
  printf '\n=== Base %s (%s) ===\n' "$version" "$base"
  java -Xmx512m -cp "$tmp/classes-base" BalanceMatrix "$tmp/base/$config" "$trials"
  printf '\n=== Candidata (%s) ===\n' "$(git rev-parse --short HEAD)"
  java -Xmx512m -cp "$tmp/classes-atual" BalanceMatrix "$config" "$trials"
fi
