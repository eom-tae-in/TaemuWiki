#!/usr/bin/env bash
# 진짜 Chrome을 화면 없이 띄워 XSS와 CSRF를 확인해요. 다른 이름이면 CHROME 변수로 바꿔요.
set -euo pipefail
CHROME=${CHROME:-google-chrome}; dir=$(mktemp -d); log=$dir/server.log
java Web.java > "$log" & server=$!
trap 'kill $server; rm -rf "$dir"' EXIT
until grep -q 준비됨 "$log"; do sleep 0.2; done
open() { timeout 40 "$CHROME" --headless=new --no-sandbox --disable-gpu --user-data-dir="$dir/profile" --virtual-time-budget=2000 --dump-dom "$1" 2>/dev/null; }
title() { open "$1" | grep -o '<title>[^<]*' | sed 's/<title>//'; }

echo "[XSS] 회원 메모를 보여 주는 화면의 제목"
echo "  그대로 넣으면       : $(title http://localhost:8081/memo)"
echo "  HTML 인코딩하면     : $(title 'http://localhost:8081/memo?safe')"
echo "  그대로 + CSP만 켜면 : $(title 'http://localhost:8081/memo?csp')"

echo "[CSRF] 로그인한 뒤, 서버가 받은 요청"
open http://localhost:8081/login > /dev/null
for u in http://localhost:8081/mypage http://127.0.0.1:8082/post http://127.0.0.1:8082/link; do
  open "$u" > /dev/null; echo "  $u 를 열면"; echo "    $(tail -1 "$log")"
done
