#!/usr/bin/env bash
# 프로파일러(JFR)를 켜고 실행한 뒤, CPU를 가장 많이 쓴 메서드를 보여 줘요
set -euo pipefail; cd "$(dirname "$0")"; out=$(mktemp -d); trap 'rm -r "$out"' EXIT; javac -d "$out" Nearest.java
for mode in slow fast; do
  echo "[$mode]"
  java -XX:StartFlightRecording=filename="$out/$mode.jfr",settings=profile -Xlog:jfr*=off -cp "$out" Nearest $mode | grep -v '^\[\|jcmd'
  jfr view --width 100 --truncate beginning hot-methods "$out/$mode.jfr" | sed -n '4,10p'
done
