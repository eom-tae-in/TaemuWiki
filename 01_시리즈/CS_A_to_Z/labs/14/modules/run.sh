#!/usr/bin/env bash
# 한 프로그램 안에서도 모듈의 경계를 컴파일러가 지키게 할 수 있어요
set -uo pipefail
cd "$(dirname "$0")"; out=$(mktemp -d); trap 'rm -rf "$out"' EXIT
javac -d "$out/rental" $(find rental -name '*.java')
javac -d "$out/stats" -p "$out/rental" $(find stats -name '*.java')
echo "[공개된 문으로] $(java -p "$out/rental:$out/stats" -m stats/stats.Report)"
echo "[속을 직접 만지면]"; javac -d "$out/bad" -p "$out/rental" $(find stats_bad -name '*.java') 2>&1 | sed 's/^/  /'
