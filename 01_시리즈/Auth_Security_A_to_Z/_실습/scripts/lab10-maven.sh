#!/usr/bin/env bash
# 기준 파일의 자바 시험 30개. 원본 폴더를 더럽히지 않게 임시 폴더에 복사해서 돌려요.
set -e
cd "$(dirname "$0")/.."; export LC_ALL=C.UTF-8
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT; cp -r lab10/. "$tmp"
( cd "$tmp" && mvn -B -ntp clean test > maven.txt 2>&1 ) || true
grep -E 'Tests run:|BUILD|ERROR' "$tmp/maven.txt" | sed -E 's/^\[[A-Z]+\] //; s/, Time elapsed: [^-]*//; s/-- in study\./ · /' | awk '!s[$0]++'
echo "원본 파일: $(cd lab10 && sha256sum -c ../lab10.sha256 2>/dev/null | grep -c ': OK$')개가 처음 꺼낸 그대로"
