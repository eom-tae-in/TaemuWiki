#!/usr/bin/env bash
# 웹 라이브러리 없이 유스케이스를 컴파일해 봐요. 야간 작업(배치) 프로그램에 유스케이스를 가져다 쓰는 상황이에요.
cd "$(dirname "$0")/.." || exit 2
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT; src=java/src/main/java/ch18
try() { local n=$1; shift; if javac -d "$out/$n" "$@" 2> "$out/err"; then echo "$n: 됨. 필요한 라이브러리 0개"; else echo "$n: 안 됨. 모르는 이름 $(grep -c 'error:' "$out/err")개"; grep 'error:' "$out/err" | sed 's/.*error: /    /' | sort | uniq -c | sed 's/^ *\([0-9]*\) */    \1번: /'; fi; }
try "안쪽으로만 아는 판" $src/good/domain/*.java $src/good/usecase/*.java
try "HTTP를 아는 판" $src/bad/domain/*.java $src/bad/db/*.java $src/bad/usecase/*.java
