# 사고 셋을 함께 내고, 운영 안내서의 첫 질문 다섯 개가 저마다 알맞은 곳을 가리키는지 봐요. 먼저 ./box up pg kafka
. ./capstone.sh; trap 'cap_down; kill $HOLD 2> /dev/null' EXIT; cap_build; cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A
export EVENTS=kafka KAFKA; k_fresh; ROLES=relay,stats,notice app_up $A $L      # 보상을 맡은 작업자가 없어요
cap_sql "INSERT INTO bikes(tenant_id, bike_id, station_id) SELECT t, 'E' || n, 'S1' FROM generate_series(1, 20) n, unnest(ARRAY['A','B']) t"
hold() { curl -s -o /dev/null -X POST "http://127.0.0.1:$A/v1/ride-intents" -H "Authorization: Bearer $1" -H "Idempotency-Key: $2" -H 'Content-Type: application/json' -d "{\"bike_id\":\"$3\"}"; }
# 첫째. 보상 작업자가 없는데 한 건을 반납해요
ride_once lab-a-u1 K1 B17 > /dev/null; until_sql 1 "SELECT count(*) FROM outbox WHERE done_at IS NOT NULL"
# 둘째. A의 장치만 답하지 않아요
curl -s -X POST -d 'hang=A' "http://127.0.0.1:$L/mode"
for n in 1 2 3 4 5 6; do hold lab-a-u1 "S$n" "E$n"; done; hold lab-b-u1 T1 E1
# 셋째. 누군가 psql로 E9의 줄을 고치다가 커밋을 잊었어요
(printf "BEGIN; UPDATE bikes SET in_service = false WHERE (tenant_id, bike_id) = ('A', 'E9');\n"; sleep 60) | docker exec -i "$PG_BOX" psql -X -q -U postgres -d modutta > /dev/null 2>&1 & HOLD=$!
sleep 4; hold lab-a-u2 W1 E9 & sleep 0.5
# 넷째. A의 운영자가 B의 대여를 들여다보려고 해요
for _ in 1 2 3; do curl -s -o /dev/null "http://127.0.0.1:$A/v1/ops/B/rides?state=ACTIVE" -H "Authorization: Bearer lab-a-op"; done
curl -s -o /dev/null "http://127.0.0.1:$A/v1/ops/A/rides/export" -H "Authorization: Bearer lab-a-op"
sleep 0.5
ask() { sed -n "/#region $1/,/#endregion/p" sql/58-look.sql | docker exec -i "$PG_BOX" psql -X -q -U postgres -d modutta -P footer=off; }
for q in "stuck 대여가 어디서 멈췄나" "blocked 누가 누구를 막고 있나" "seats DB 자리를 누가 쓰나" "pay 보상이 어디서 멈췄나" "denied 누가 거절당했나"; do echo "[${q#* }]"; ask "${q%% *}"; done
left() { docker exec -i "$PG_BOX" psql -X -q -U postgres -d modutta -At < sql/56-check.sql | grep '기다리는 일' | sed 's/^기다리는 일 *//'; }
echo "[고치기 전]  $(left)"
cap_sql "SELECT pg_terminate_backend(b.pid) FROM pg_stat_activity w CROSS JOIN LATERAL unnest(pg_blocking_pids(w.pid)) p(pid) JOIN pg_stat_activity b ON b.pid = p.pid" > /dev/null
curl -s -X POST -d 'hang=' "http://127.0.0.1:$L/mode"; B=$(free_port); ROLES=reward app_up $B $L
until_sql 0 "SELECT count(*) FROM rides WHERE state IN ('HELD','UNKNOWN','REVIEW')"; until_sql 1 "SELECT count(*) FROM grants"
echo "[고친 뒤]    $(left)"
