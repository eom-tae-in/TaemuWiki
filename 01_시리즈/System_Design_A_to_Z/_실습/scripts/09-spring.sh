# 스프링으로 만든 대여 서비스에서도 같은 키를 한꺼번에 보내고, 저장 도중에 실패시켜 봐요. 먼저 ./box up pg
. ./capstone.sh; trap cap_down EXIT; cap_build; cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A; app_up $A $L
ask() { curl -s -o /dev/null -w "%{http_code} %header{location}\n" -X POST "http://127.0.0.1:$A/v1/ride-intents" -H "Authorization: Bearer $1" -H "Idempotency-Key: $2" -H 'Content-Type: application/json' -d "{\"bike_id\":\"$3\"}"; }
echo "[같은 사람이 같은 키로 스무 번을 한꺼번에]"
(for _ in $(seq 20); do ask lab-a-u1 K1 B19 & done; wait) | sort | uniq -c
echo "  대여 $(cap_sql "SELECT count(*) FROM rides WHERE bike_id='B19'")건, 해제 명령 $(cap_sql "SELECT count(*) FROM lock_commands")건"
echo "[명령을 적는 순간 실패시키기]"
cap_sql "ALTER TABLE lock_commands ADD CONSTRAINT broken CHECK (false) NOT VALID"
echo "  답      $(ask lab-a-u1 K4 B20)"
echo "  B20     $(cap_sql "SELECT coalesce(held_by::text,'비어 있음'), 'v' || version FROM bikes WHERE tenant_id='A' AND bike_id='B20'")"
echo "  K4 기록  $(cap_sql "SELECT count(*) FROM ride_intents WHERE idem_key='K4'")건"
cap_sql "ALTER TABLE lock_commands DROP CONSTRAINT broken"
echo "[고친 뒤 같은 K4로 다시]"
echo "  답      $(ask lab-a-u1 K4 B20)"
echo "  B20     $(cap_sql "SELECT 'R' || held_by, 'v' || version FROM bikes WHERE tenant_id='A' AND bike_id='B20'")"
