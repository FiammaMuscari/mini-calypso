#!/usr/bin/env bash
# Uso: ./run.sh            demo por consola
#      ./run.sh --web      dashboard en http://localhost:8080
#      ./run.sh --test     tests
#      ./run.sh --snapshot snapshot/index.html
set -euo pipefail
cd "$(dirname "$0")"
rm -rf out
javac -encoding UTF-8 -d out $(find src -name '*.java')
java -Dfile.encoding=UTF-8 -cp out minicalypso.Main "$@"
