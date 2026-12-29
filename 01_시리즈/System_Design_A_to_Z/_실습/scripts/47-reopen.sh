# 대여 DB만 옛 백업으로 돌아왔어요. 자물쇠와 보상 원장은 앞서 있어요. 그냥 열면, 그리고 대사하고 열면? 먼저 ./box up pg
. ./capstone.sh; D=$PWD/.runtime/dump; mkdir -p "$D"; trap cap_down EXIT; cap_build; cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A; LOCK=$!; app_up $A $L
dump() { docker exec "$PG_BOX" pg_dump -U postgres -d modutta "$@"; }
hold() { curl -s -X POST "http://127.0.0.1:$A/v1/ride-intents" -H "Authorization: Bearer $1" -H "Idempotency-Key: $2" -H 'Content-Type: application/json' -d "{\"bike_id\":\"$3\"}"; }
code() { grep -o '"ride_id":"R[0-9]*"\|"title":"[^"]*"' | cut -d'"' -f4; }
rides() { cap_sql "SELECT string_agg('R' || id || ' ' || bike_id || ' ' || user_id || ' ' || state, ',  ' ORDER BY id) FROM rides"; }
clock() { echo "$(date +%s.%N) - $hurt" | bc | xargs printf '%.1f초'; }
ride_once lab-a-u1 K1 B17 > /dev/null; hold lab-a-u2 K2 B18 > /dev/null; until_sql ACTIVE "SELECT state FROM rides WHERE id = 2"
echo "[백업을 뜬 때]        $(rides)"; dump -Fc > "$D/rides.dump"
curl -s -o /dev/null -X POST "http://127.0.0.1:$A/v1/rides/R2/return" -H "Authorization: Bearer lab-a-u2"; curl -s "http://127.0.0.1:$L/lock?command=C2&bike=B18&gen=8&result=LOCKED" > /dev/null
hold lab-a-u1 K3 B19 > /dev/null; until_sql ACTIVE "SELECT state FROM rides WHERE id = 3"; until_sql 2 "SELECT count(*) FROM grants"
echo "[DB를 잃기 직전]      $(rides)"; dump -a -t grants -t balances -t received_events > "$D/ledger.sql"     # 보상 원장은 다른 DB에 있었다고 쳐요
restore() { # 앱을 끄고, 대여는 옛 백업으로, 보상은 앞서간 그대로
  kill $APP_PID; wait $APP_PID 2> /dev/null; hurt=$(date +%s.%N); cap_db;
  docker exec -i "$PG_BOX" pg_restore -U postgres -d modutta < "$D/rides.dump"; cap_sql "TRUNCATE grants, balances, received_events"; docker exec -i "$PG_BOX" psql -X -q -U postgres -d modutta < "$D/ledger.sql" > /dev/null; }
restore; echo "[복구한 DB]           $(rides)"
echo; echo "[그냥 열면]"; app_up $A $L
echo "  U1이 타고 있는 B19를 U2가 누르면: $(hold lab-a-u2 K4 B19 | code)"; until_sql ACTIVE "SELECT state FROM rides WHERE id = 3"; echo "  U2의 화면: $(rides | grep -o 'R3.*')   자물쇠가 움직인 횟수: $(curl -s "http://127.0.0.1:$L/moves" | grep -o 'B19=[0-9]*')"
curl -s -o /dev/null -X POST "http://127.0.0.1:$A/v1/rides/R1/return" -H "Authorization: Bearer lab-a-u1"
echo; echo "[대사하고 열면]"; restore; echo "  $(clock)  DB가 켜지고 복구가 끝남. 아직 아무에게도 안 열어요"
# #region forward
jump="SELECT setval('rides_id_seq', max(id) + 100000) FROM rides;
SELECT setval('lock_commands_id_seq', max(id) + 100000) FROM lock_commands;
UPDATE bikes SET version = version + 100000"        # 장치가 견주는 세대예요
# #endregion
cap_sql "$jump" > /dev/null      # 이미 나간 번호와 겹치지 않게 멀리 건너뛰어요
# #region compare
curl -s "http://127.0.0.1:$L/state" | sed 's#/# #' > "$D/lock.txt"    # 자물쇠가 마지막으로 따른 세대
cap_sql "CREATE TABLE lock_seen(tenant_id text, bike_id text, gen bigint)"
docker exec -i "$PG_BOX" psql -X -q -U postgres -d modutta -c "COPY lock_seen FROM STDIN (DELIMITER ' ')" < "$D/lock.txt"
cap_sql "WITH known AS (SELECT tenant_id, bike_id, max(held_version) AS gen FROM rides GROUP BY 1, 2),
  odd AS (SELECT s.tenant_id, s.bike_id FROM lock_seen s LEFT JOIN known k USING (tenant_id, bike_id) WHERE s.gen > coalesce(k.gen, 0))
  UPDATE bikes b SET in_service = false FROM odd WHERE (b.tenant_id, b.bike_id) = (odd.tenant_id, odd.bike_id)
  RETURNING '  확인 대기로 둠: ' || b.bike_id || ' (자물쇠가 DB보다 앞서 있어요)'"
cap_sql "SELECT '  보상 원장에만 있는 끝난 대여: R' || g.ride_id || ', DB에서는 ' || coalesce(r.state, '없음') FROM grants g LEFT JOIN rides r ON r.id = g.ride_id WHERE r.state IS DISTINCT FROM 'RETURNED'"
# #endregion
echo "  $(clock)  대사 끝"; app_up $A $L
echo "  $(clock)  U2가 B17: $(hold lab-a-u2 K5 B17 | code)"; until_sql ACTIVE "SELECT state FROM rides WHERE bike_id = 'B17' ORDER BY id DESC LIMIT 1"; echo "  $(clock)  자물쇠까지 열림. 정상 대여가 다시 됨"
echo "  U2가 B19: $(hold lab-a-u2 K6 B19 | code)"
echo "  남은 확인: 자전거 $(cap_sql "SELECT count(*) FROM bikes WHERE NOT in_service")대, 대여 $(cap_sql "SELECT count(*) FROM grants g JOIN rides r ON r.id = g.ride_id WHERE r.state <> 'RETURNED'")건"
