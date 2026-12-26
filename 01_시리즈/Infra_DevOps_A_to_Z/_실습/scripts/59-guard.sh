# 59장: 56장의 사고를 다음에는 배포 전에 막을 수 있나. 옛 점검과 새 점검에 후보 셋을 넣어 봐요. 이용자는 내내 r1을 봐요
. "$(dirname "$0")/../common.sh"; image moduta > /dev/null; C="$LAB/capstone/cap"; export EDGE_PORT=$(free_port); undo "$C down"; "$C" up > /dev/null || exit 1
"$C" sql "insert into bikes select 'T', 'CHECK' || g, 'AVAILABLE', 1 from generate_series(1, 9) g; insert into wallets values ('CHECK', 0) on conflict do nothing" > /dev/null      # 점검용 지역. 진짜 자전거가 없는 곳이에요
ask() { "$C" dc exec -T edge curl -s -o /dev/null -w '%{http_code} %{time_total}' --max-time 5 "$@"; }
old_check() { [[ $(ask http://api-r2:8080/api/bikes/B17) == 200* ]] && echo "통과" || echo "막음"; }
#region guard
new_check() {      # 후보에게 직접, 점검용 지역 T의 자전거를 빌려 봐요
  local got code sec
  local body="{\"userId\":\"CHECK\",\"region\":\"T\",\"bikeId\":\"CHECK$1\"}"
  got=$(ask -X POST http://api-r2:8080/api/rides -d "$body" \
    -H 'Content-Type: application/json' -H "Idempotency-Key: check-$1")
  code=${got% *} sec=${got#* } sec=${sec%.*}
  if [ "$code" = 202 ] && [ "$sec" -lt 2 ]; then echo "통과 (${sec}초대)"
  else echo "막음 ($code, ${sec}초대)"; fi
}
#endregion guard
n=0; { printf '후보\t옛 점검: 지도만\t새 점검: 대여가 2초 안에 끝나나\n'
  for c in "지도가 꺼진 r2|false|0ms" "영수증에 7초 쓰는 r2|true|7s" "고친 r2 (영수증은 나중에)|true|0ms"; do IFS='|' read -r name m r <<< "$c"; n=$((n + 1))
    R2_MAP=$m R2_RECEIPT=$r "$C" dc up -d --no-deps --force-recreate api-r2 > /dev/null 2>&1; until_ok 100 "[ \"\$('$C' dc exec -T edge curl -s -o /dev/null -w '%{http_code}' http://api-r2:9090/actuator/health/readiness)\" = 200 ]"
    printf '%s\t%s\t%s\n' "$name" "$(old_check)" "$(new_check $n)"; done; } | table
say; say "점검 뒤 이용자가 보는 것: $(curl -s http://127.0.0.1:$EDGE_PORT/api/bikes/B17)"
say "점검이 남긴 대여: $("$C" sql "select count(*) from rides where region = 'T'")건, 모두 점검용 지역이에요. A와 B의 대여: $("$C" sql "select count(*) from rides where region <> 'T'")건"
