# V3의 DB만 옛 백업으로 돌아왔어요. 자물쇠와 Kafka는 앞서 있어요. 우리 대사는 알아챌까요? 먼저 ./box up pg kafka
. ./capstone.sh; D=$PWD/.runtime/dump; mkdir -p "$D"; trap cap_down EXIT; cap_build; cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A
export EVENTS=kafka KAFKA; k_fresh; app_up $A $L
hold()  { curl -s -X POST "http://127.0.0.1:$A/v1/ride-intents" -H "Authorization: Bearer $1" -H "Idempotency-Key: $2" -H 'Content-Type: application/json' -d "{\"bike_id\":\"$3\"}" | grep -o '"ride_id":"R[0-9]*"\|"title":"[^"]*"' | cut -d'"' -f4; }
rides() { cap_sql "SELECT string_agg('R' || id || ' ' || bike_id || ' ' || user_id || ' ' || state, ',  ' ORDER BY id) FROM rides"; }
money() { cap_sql "SELECT 'U1 ' || max(points) FILTER (WHERE user_id = 'U1') || '점, U2 ' || max(points) FILTER (WHERE user_id = 'U2') || '점' FROM balances WHERE tenant_id = 'A'"; }
check() { docker exec -i "$PG_BOX" psql -X -q -U postgres -d modutta -At < sql/56-check.sql | python3 -c 'import sys; b=[l.split("  ")[0] for l in sys.stdin if "어긋남" in l]; print("어긋난 규칙", ", ".join(b) if b else "없음")'; }
clock() { echo "$(date +%s.%N) - $hurt" | bc | xargs printf '%5.1f초'; }
stop()  { kill $APP_PID; wait $APP_PID 2> /dev/null; }
restore() { stop; hurt=$(date +%s.%N); cap_db; docker exec -i "$PG_BOX" pg_restore -U postgres -d modutta < "$D/v3.dump"; }
ride_once lab-a-u1 K1 B17 > /dev/null; until_sql 1 "SELECT count(*) FROM notices"; until_sql 1 "SELECT count(*) FROM daily_returns"; hold lab-a-u2 K2 B18 > /dev/null; until_sql ACTIVE "SELECT state FROM rides WHERE id = 2"
docker exec "$PG_BOX" pg_dump -Fc -U postgres -d modutta > "$D/v3.dump"; at=$(cap_sql "SELECT to_char(now() AT TIME ZONE 'UTC', 'YYYY-MM-DD\"T\"HH24:MI:SS.MS')")
echo "[백업을 뜬 때]   $(rides)"
curl -s -o /dev/null -X POST "http://127.0.0.1:$A/v1/rides/R2/return" -H "Authorization: Bearer lab-a-u2"; curl -s "http://127.0.0.1:$L/lock?command=C2&bike=B18&gen=8&result=LOCKED" > /dev/null
until_sql 2 "SELECT count(*) FROM grants"; until_sql 2 "SELECT count(*) FROM notices"; hold lab-a-u1 K3 B19 > /dev/null; until_sql ACTIVE "SELECT state FROM rides WHERE id = 3"; sleep 1
echo "[잃기 직전]     $(rides)"; echo "               $(money), $(curl -s "http://127.0.0.1:$L/notices" > /dev/null; curl -s "http://127.0.0.1:$L/notices" | grep -o '문자.*')"
echo; echo "[그냥 열면]"; restore; app_up $A $L; sleep 3
echo "  대여       $(rides)"; echo "  잔액       $(money)"; echo "  우리 대사   $(check)"
echo; echo "[밖과 견주고 열면]"; restore; echo "  $(clock)  DB를 되돌림. 아직 아무에게도 안 열어요"
psql_in() { docker exec -i "$PG_BOX" psql -X -q -U postgres -d modutta -c "$1"; }   # 파일을 표에 부어요
raw="FORMAT csv, QUOTE e'\\x01', DELIMITER e'\\x02'"                                  # 한 줄을 통째로 한 칸에
# #region outside
# 자물쇠가 마지막으로 따른 세대
curl -s "http://127.0.0.1:$L/state" | sed 's#/# #' > "$D/lock.txt"
# Kafka에 남은 반납
k_cmd console-consumer --topic ride-events --from-beginning \
  --timeout-ms 6000 > "$D/events.txt"
cap_sql "CREATE TABLE lock_seen(tenant_id text, bike_id text, gen bigint);
         CREATE TABLE event_seen(e jsonb);
         CREATE VIEW late AS SELECT r.id, r.state, e FROM event_seen JOIN rides r
             ON 'R' || r.id = e->'data'->>'ride_id'
            AND r.tenant_id = e->>'tenant_id'
          WHERE r.state <> 'RETURNED';
         CREATE VIEW ahead AS SELECT tenant_id, bike_id, gen, version
           FROM lock_seen JOIN bikes USING (tenant_id, bike_id) WHERE gen > version"
psql_in "COPY lock_seen FROM STDIN (DELIMITER ' ')" < "$D/lock.txt"
psql_in "COPY event_seen FROM STDIN ($raw)" < "$D/events.txt"
cap_sql "SELECT '           Kafka에는 반납, DB에는 ' || state || ': R' || id
           FROM late;
         SELECT '           자물쇠가 DB보다 앞섬: ' || bike_id || ' (세대 ' || gen ||
                ', DB의 버전 ' || version || ')' FROM ahead"
# #endregion
echo "  $(clock)  밖의 기록과 견줌"
# #region repair
cap_sql "BEGIN;
  SELECT setval('rides_id_seq', max(id) + 100000),                 -- 번호 건너뛰기
         setval('lock_commands_id_seq', max(id) + 100000) FROM rides;
  UPDATE bikes b SET in_service = false FROM ahead s               -- 모르면 멈추기
   WHERE (b.tenant_id, b.bike_id) = (s.tenant_id, s.bike_id);
  CREATE TEMP TABLE fix AS SELECT id, e, e->'data' AS d FROM late;
  UPDATE rides r SET state = 'RETURNED',
         returned_at = (d->>'returned_at')::timestamptz
    FROM fix WHERE fix.id = r.id;
  UPDATE bikes SET held_by = NULL WHERE held_by IN (SELECT id FROM fix);
  INSERT INTO outbox(event_id, tenant_id, type, ride_id, payload, done_at)
    SELECT (e->>'event_id')::uuid, e->>'tenant_id', e->>'type', id, d, now()
      FROM fix;                                                    -- 이미 나간 사건
  UPDATE bikes SET version = version + 100000;
COMMIT" > /dev/null
for g in reward stats-v1 notice; do                                # 되감기
  k_cmd consumer-groups --group $g --topic ride-events \
    --reset-offsets --to-datetime "$at" --execute > /dev/null
done
# #endregion
echo "  $(clock)  고치고, 소비자를 백업 때로 되감음"; app_up $A $L; until_sql 2 "SELECT count(*) FROM grants"; until_sql 2 "SELECT count(*) FROM notices"; until_sql 2 "SELECT sum(returns) FROM daily_returns"
echo "  $(clock)  다시 염. 지급까지 따라잡음"; echo "  대여       $(rides)"; echo "  잔액       $(money), $(curl -s "http://127.0.0.1:$L/notices" | grep -o '문자.*')"; echo "  우리 대사   $(check)"
echo "  U2가 B18:  $(hold lab-a-u2 K5 B18)"; echo "  U2가 B19:  $(hold lab-a-u2 K6 B19)"
