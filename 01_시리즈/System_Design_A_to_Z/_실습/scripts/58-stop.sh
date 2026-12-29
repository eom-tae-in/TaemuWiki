# 보상 작업자가 멈춘 사이 반납이 쌓여요. 다시 켜면 얼마 만에 따라잡고, B는 A의 뒤에서 기다리나요? 먼저 ./box up pg kafka
. ./capstone.sh; trap cap_down EXIT; cap_build; cap_db; A=$(free_port); B=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A
export EVENTS=kafka KAFKA; k_fresh; ROLES=relay,stats app_up $A $L
made() { # made 지역 건수. 끝난 대여와 알릴 사건을 한꺼번에 만들어요
  cap_sql "WITH r AS (INSERT INTO rides(tenant_id, bike_id, user_id, state, held_version, returned_at) SELECT '$1', 'B17', 'U1', 'RETURNED', 7, now() FROM generate_series(1, $2) RETURNING *)
  INSERT INTO outbox(tenant_id, type, ride_id, payload) SELECT tenant_id, 'ride.returned', id, jsonb_build_object('schema', 1, 'ride_id', 'R' || id, 'user_id', user_id, 'bike_id', bike_id, 'held_version', held_version, 'returned_at', returned_at) FROM r"; }
since() { cap_sql "SELECT to_char(max(extract(epoch FROM granted_at)) - $1, 'FM990.0') || '초' FROM grants WHERE tenant_id = '$2'"; }
made A 3000; made B 60; until_sql 3060 "SELECT sum(returns) FROM daily_returns"
echo "[보상 작업자가 멈춘 동안]"
echo "  반납 $(cap_sql "SELECT count(*) FROM rides")건, 통계 $(cap_sql "SELECT sum(returns) FROM daily_returns")건, 지급 $(cap_sql "SELECT count(*) FROM grants")건, 새 대여는 $(curl -s -o /dev/null -w '%{http_code}' -X POST "http://127.0.0.1:$A/v1/ride-intents" -H "Authorization: Bearer lab-b-u1" -H "Idempotency-Key: N1" -H 'Content-Type: application/json' -d '{"bike_id":"B17"}')"
ROLES=reward app_up $B $L; until_sql 3060 "SELECT count(*) FROM grants"
from=$(cap_sql "SELECT extract(epoch FROM min(granted_at)) FROM grants")
echo "[다시 켠 뒤]"
echo "  3,060건을 $(since $from A | sed 's/초//' | xargs -I{} echo "3060 / {}" | bc)건/s로 따라잡음. A는 $(since $from A), B의 60건은 $(since $from B) 만에 끝남"
echo "  잔액: A의 U1 $(cap_sql "SELECT points FROM balances WHERE (tenant_id, user_id) = ('A','U1')")점, B의 U1 $(cap_sql "SELECT points FROM balances WHERE (tenant_id, user_id) = ('B','U1')")점, 원본과 다른 하루 반납 수 $(docker exec -i "$PG_BOX" psql -X -q -U postgres -d modutta -At < sql/56-check.sql | grep '^사본' | grep -o '[0-9]*$')"
