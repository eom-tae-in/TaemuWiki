# 두 지역의 손님이 계속 오는 동안 A에만 사고를 내요. B는 정말 그대로일까요? 먼저 ./box up pg
. ./capstone.sh; trap cap_down EXIT; cap_build
try() { # try 이름 줄을나누나
  cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A; LANES=$2 app_up $A $L
  cap_sql "INSERT INTO bikes(tenant_id, bike_id, station_id) SELECT t, 'D' || n, 'S1' FROM generate_series(0, 2500) n, (VALUES ('A'), ('B')) v(t); ANALYZE bikes"
  echo "[$1]"; RUN_BUILT=1 ./run ch58.Traffic "http://127.0.0.1:$A" "http://127.0.0.1:$L" "${PG_URL}" 2>&1 | grep --line-buffered -v Picked
  sleep 1; docker exec -i "$PG_BOX" psql -X -q -U postgres -d modutta -At < sql/56-check.sql | python3 -c 'import sys; n=[l for l in sys.stdin if l[0]=="I"]; print(f"  대사: 업무 규칙 {len(n)}가지 중 어긋난 것 {sum("<-" in l for l in n)}가지")'; cap_down; }
try "명령을 한 줄로 보냄"  false
try "지역마다 줄을 나눔"  true
