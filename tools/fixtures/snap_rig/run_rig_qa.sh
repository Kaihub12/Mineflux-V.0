#!/usr/bin/env bash
# Execute against the assembled Git checkout and a tar archive of the 0.53 baseline.
set -euo pipefail
[[ $# == 2 ]] || { echo "Usage: $0 ROOT_CHECKOUT BASELINE_TAR_GZ" >&2; exit 2; }
root="$(realpath "$1")"; tar="$(realpath "$2")"; cd "$(dirname "$0")"
export OPENBLAS_NUM_THREADS=1 PYTHONDONTWRITEBYTECODE=1
python3 -u rig_qa.py "$root" "$tar" | tee final-sat.log
for n in initial current; do
   java -m jdk.compiler/com.sun.tools.javac.Main -Xlint:all -Werror -cp "${n}-classes" -d "${n}-classes" HingeDump.java
   mode=snap; file=hinge-current.csv
   if [[ $n == initial ]]; then mode=idle; file=hinge-native.csv; fi
   java -Xmx96m -cp "${n}-classes" HingeDump "$mode" "$file"
done
python3 -u hinge_qa.py "$root" "$tar" | tee hinge-sat.log
