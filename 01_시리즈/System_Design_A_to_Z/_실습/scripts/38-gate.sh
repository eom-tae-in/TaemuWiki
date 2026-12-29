# A의 B17 줄이 3초 동안 잠겨서 A의 대여가 모두 기다려요. 그사이 B의 대여는 되나요? 먼저 ./box up pg
. ./capstone.sh; trap cap_down EXIT; cap_build; L=$(free_port)
hold() { curl -s -o /dev/null -w '%{http_code} %{time_total}\n' -X POST "http://127.0.0.1:$A/v1/ride-intents" -H "Authorization: Bearer $1" -H "Idempotency-Key: $2" -H 'Content-Type: application/json' -d "{\"bike_id\":\"$3\"}"; }
for seats in 0 6; do
  cap_db; A=$(free_port); export GATE_REGION=$seats; app_up $A $L
  hold lab-b-u1 WARM B99 > /dev/null; hold lab-a-u1 WARM B99 > /dev/null
  [ $seats = 0 ] && echo "[문 없음. DB 연결 12개를 모두가 함께 씀]" || echo "[지역마다 여섯 자리]"
  cap_sql "BEGIN; SELECT 1 FROM bikes WHERE tenant_id='A' AND bike_id='B17' FOR UPDATE; SELECT pg_sleep(3); COMMIT" > /dev/null & lock=$!
  sleep 0.5; : > .runtime/a.txt; for i in $(seq 40); do hold lab-a-u1 "K$i" B17 >> .runtime/a.txt & all="${all:-} $!"; done
  sleep 0.4; echo "  B의 대여: $(hold lab-b-u1 K1 B17 | awk '{printf "%s, %.1f초", $1, $2}')"
  wait $all $lock; all=""; echo "  A의 대여 40건: $(awk '{n[$1]++} END {for (c in n) printf "%s %d건\n", c, n[c]}' .runtime/a.txt | sort | paste -sd, | sed 's/,/, /g')"
  cap_down
done
echo "[한 사람이 한꺼번에 다섯 번까지, 그 뒤로 초당 한 번]"
cap_db; A=$(free_port); export GATE_REGION=0 GATE_USER=5; app_up $A $L
echo "  U1이 여덟 번: $(for i in $(seq 8); do hold lab-a-u1 "K$i" B18 | cut -d' ' -f1; done | paste -sd' ')"
echo "  같은 때 U2:   $(hold lab-a-u2 K1 B19 | cut -d' ' -f1)"
curl -si -X POST "http://127.0.0.1:$A/v1/ride-intents" -H "Authorization: Bearer lab-a-u1" -H "Idempotency-Key: K9" -H 'Content-Type: application/json' -d '{"bike_id":"B18"}' | tr -d '\r' | grep -E '^HTTP|^Retry' | sed 's/^/  /'
