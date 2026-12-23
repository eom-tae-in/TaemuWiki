#!/bin/bash
# 손님 20명을 가입시키고 출입증을 받아 tokens.json에 담아요. 출입증은 10분짜리라 부하를 주기 직전에 돌려요
# 사용법: ./tokens.sh http://localhost:30080
set -euo pipefail
cafe=${1:-http://localhost:8080}
jar=$(mktemp); trap 'rm -f "$jar"' EXIT

token() {
  curl -s -o /dev/null -X POST -H 'Content-Type: application/json' \
    -d "{\"loginId\":\"$1\",\"password\":\"cafe1234!\",\"name\":\"$1\"}" "$cafe/api/members"          # 이미 있으면 409, 괜찮아요
  : > "$jar"
  local csrf; csrf=$(curl -s -c "$jar" "$cafe/login" | grep -o 'name="_csrf"[^>]*value="[^"]*"' | sed 's/.*value="//;s/"$//')
  curl -s -o /dev/null -b "$jar" -c "$jar" --data-urlencode "username=$1" --data-urlencode 'password=cafe1234!' \
    --data-urlencode "_csrf=$csrf" "$cafe/login"
  curl -s -o /dev/null -b "$jar" -c "$jar" "$cafe/"                                                   # CSRF 쿠키를 받아요
  curl -s -b "$jar" -X POST -H "X-XSRF-TOKEN: $(awk '/XSRF/{print $7}' "$jar")" "$cafe/auth/token" | sed 's/.*"accessToken":"\([^"]*\)".*/\1/'
  echo
}

for i in $(seq 1 20); do token "guest$i"; done | sed 's/.*/"&"/' | paste -sd, | sed 's/.*/[&]/' > "$(dirname "$0")/tokens.json"
echo "출입증 $(grep -o '"' "$(dirname "$0")/tokens.json" | wc -l | awk '{print $1/2}')장"
