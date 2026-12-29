# 자물쇠가 명령은 받는데 확인을 안 보내요. HTTP와 업무 표는 각각 무엇이라고 말할까요? 먼저 ./box up pg. 1분쯤 걸려요
. ./capstone.sh; P=$PWD/.runtime/prom; trap 'cap_down; docker rm -f sd-prom > /dev/null 2>&1' EXIT
cap_build; cap_db; A=$(free_port); L=$(free_port); W=$(free_port); lock_up $L http://127.0.0.1:$A; app_up $A $L
cap_sql "INSERT INTO bikes(tenant_id, bike_id, station_id) SELECT 'A', 'E' || n, 'S1' FROM generate_series(1, 200) n"
mkdir -p "$P"; cp prometheus/rules.yml "$P/"; cat > "$P/prometheus.yml" <<Y
global: {scrape_interval: 1s, evaluation_interval: 1s}
rule_files: [rules.yml]
scrape_configs: [{job_name: modutta, metrics_path: /actuator/prometheus, static_configs: [{targets: ["127.0.0.1:$A"]}]}]
Y
docker rm -f sd-prom > /dev/null 2>&1; docker run -d --rm --name sd-prom --label sd-lab=box --network host -v "$P:/etc/prometheus:ro" prom/prometheus:v3.5.5 \
  --config.file=/etc/prometheus/prometheus.yml --web.listen-address=127.0.0.1:$W > /dev/null; cap_wait "http://127.0.0.1:$W/-/ready"
ask() { curl -s "http://127.0.0.1:$W/api/v1/query" --data-urlencode "query=$1" | grep -o '"value":\[[^]]*' | sed 's/.*,"//; s/"//' | head -1; }
ringing() { curl -s "http://127.0.0.1:$W/api/v1/alerts" | grep -o '"alertname":"[A-Za-z]*"[^}]*}[^}]*}[^}]*"state":"firing"' | grep -o '"alertname":"[A-Za-z]*"' | cut -d'"' -f4 | sort -u | paste -sd, ; }
hold() { curl -s -o /dev/null -w '%{http_code}\n' -X POST "http://127.0.0.1:$A/v1/ride-intents" -H "Authorization: Bearer lab-a-u1" -H "Idempotency-Key: K$1" -H 'Content-Type: application/json' -d "{\"bike_id\":\"E$1\"}"; }
n=0; lend() { for _ in $(seq "$1"); do n=$((n+1)); hold $n; sleep 0.05; done | sort | uniq -c | awk '{print $2 " " $1 "번"}' | paste -sd,; n=$((n+$1)); }
line() { local at=$1 bad=$(ask '{"bad:5m"}') wait=$(ask 'max(ride_waiting_oldest_seconds)') many=$(ask 'sum(ride_waiting)') r=$(ringing)
  printf '  %3d초   %5.1f%%   %6d건  %8.0f초     %s\n' "$at" "$(echo "${bad:-0}*100" | bc -l)" "${many:-0}" "${wait:-0}" "${r:--}"; }
echo "[평소] 20건을 빌림: $(lend 20)"; sleep 3
echo "[자물쇠의 확인이 멈춤]"; curl -s -X POST -d 'confirm=off' "http://127.0.0.1:$L/mode"; from=$(date +%s)
echo "  30건을 빌림: $(n=20 lend 30)"; echo "  지난 시간  나쁜 응답  기다리는 대여  가장 오래된   울린 경보"
for t in 4 8 12 16 20 24; do while [ $(($(date +%s) - from)) -lt $t ]; do sleep 0.1; done; line $t; done
echo "[조사: 어디까지 갔나]"
cap_sql "SELECT '  대여 ' || r.state || ', 명령 ' || c.status || ', 장치가 받았다고 답한 것 ' || count(c.sent_at) || ', 확인 ' || count(c.confirmed_at) || ': ' || count(*) || '건' FROM rides r JOIN lock_commands c ON c.ride_id = r.id GROUP BY r.state, c.status ORDER BY 1"
echo "  이용자 화면: $(curl -s "http://127.0.0.1:$A/v1/ride-intents/R40" -H "Authorization: Bearer lab-a-u1" | grep -o '"state":"[A-Z]*"\|"next_actions":[^]]*]' | paste -sd' ')"
echo "[확인을 다시 켜고, 같은 번호의 명령을 다시 보냄]"; curl -s -X POST -d 'confirm=on' "http://127.0.0.1:$L/mode"
cap_sql "UPDATE lock_commands SET status = 'PENDING', lease_until = NULL WHERE confirmed_at IS NULL"
until_sql 0 "SELECT count(*) FROM rides WHERE state <> 'ACTIVE'"; sleep 3; line $(($(date +%s) - from))
echo "  자물쇠가 두 번 움직인 자전거: $(curl -s "http://127.0.0.1:$L/moves" | grep -o 'E[0-9]*=[0-9]*' | grep -vc '=1$')대"
echo "[대여 서버가 통째로 꺼지면]"; kill $APP_PID; wait $APP_PID 2> /dev/null; sleep 9; echo "  울린 경보: $(ringing)"
