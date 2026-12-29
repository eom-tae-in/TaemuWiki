# 지역 A와 B에 같은 번호의 자전거와 이용자가 있어요. 여덟 사람이 A의 자원을 다섯 방법으로 건드려 봐요. 먼저 ./box up pg redis
. ./capstone.sh; trap cap_down EXIT; cap_build; cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A
export MAP=true MAP_PG_URL="${PG_URL/user=postgres/user=map_reader}"; docker exec "$REDIS_BOX" redis-cli flushall > /dev/null; app_up $A $L
cap_sql "INSERT INTO bikes(tenant_id, bike_id, station_id) SELECT 'A', 'E' || n, 'S1' FROM generate_series(1, 30) n;
         WITH r AS (INSERT INTO rides(tenant_id, bike_id, user_id, state, held_version) SELECT 'A', 'E' || n, 'U9', 'ACTIVE', 8 FROM generate_series(1, 30) n RETURNING 1) SELECT 1 FROM r LIMIT 0"
hold() { curl -s -X POST "http://127.0.0.1:$A/v1/ride-intents" -H "Authorization: Bearer $1" -H "Idempotency-Key: K1" -H 'Content-Type: application/json' -d '{"bike_id":"B17"}' | grep -o 'R[0-9]*' | head -1; }
a=$(hold lab-a-u1); b=$(hold lab-b-u1); until_sql 0 "SELECT count(*) FROM rides WHERE state = 'HELD'"
echo "A의 U1이 B17을 빌려 $a, B의 U1이 B17을 빌려 $b"
RUN_BUILT=1 ./run ch45.Border "http://127.0.0.1:$A" "$a" "$PG_URL" 2>&1 | grep -v Picked
echo "[같은 좌표의 지도. A가 먼저 봐서 캐시에 담겼어요]"
for t in lab-a-u1 lab-b-u1; do echo "  $t: $(curl -s "http://127.0.0.1:$A/v1/stations/nearby?lon=127.001&lat=37.501&radius=300" -H "Authorization: Bearer $t" | grep -o '"name":"[^"]*"' | cut -d'"' -f4 | paste -sd,)"; done
echo "[접근 기록]"; cap_sql "SELECT '  ' || actor || ' ' || action || CASE WHEN allowed THEN ' 허용, ' || row_count || '줄' ELSE ' 거절' END FROM access_log WHERE actor LIKE 'HQ%' ORDER BY id"
echo "[로그에 남으면 안 되는 것] 토큰 $(grep -c 'lab-[ab]-\|Bearer' .runtime/app-$A.log)번, 좌표 $(grep -c '127\.00\|37\.50' .runtime/app-$A.log)번 (모두 $(grep -c 'trace=' .runtime/app-$A.log)줄)"
