# V3에서 보상이 밀린 채 V1로 돌아가면? 먼저 ./box up pg kafka
. ./capstone.sh; trap cap_down EXIT; cap_build; cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A; LOCK=$!; k_fresh
off()  { kill $APP_PID; wait $APP_PID 2> /dev/null; }
now()  { echo "  끝냄으로 적힌 사건 $(cap_sql "SELECT count(*) FROM outbox WHERE done_at IS NOT NULL")건, 지급 $(cap_sql "SELECT count(*) FROM grants")건"; }
echo "[V3. 보상 작업자는 멈춰 있고 한 건을 반납]"; EVENTS=kafka KAFKA=$KAFKA ROLES=relay app_up $A $L
ride_once lab-a-u1 K1 B17 > /dev/null; until_sql 0 "SELECT count(*) FROM outbox WHERE done_at IS NULL"; now; off
echo "[그대로 V1로 돌아가서 5초 뒤]"; EVENTS=table app_up $A $L; sleep 5; now
echo "  $(docker exec -i "$PG_BOX" psql -X -q -U postgres -d modutta -At < sql/56-check.sql | grep 기다리는)"; off
echo "[V3로 다시 가서 보상을 켜고 따라잡은 뒤]"; EVENTS=kafka KAFKA=$KAFKA app_up $A $L; until_sql 1 "SELECT count(*) FROM grants"; now
