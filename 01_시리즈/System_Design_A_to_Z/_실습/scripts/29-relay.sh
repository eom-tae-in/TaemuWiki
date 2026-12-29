# 반납을 Kafka로 전해요. 브로커가 멈춘 동안, 보냈다고 적기 전에 꺼진 뒤, 읽은 자리를 잃은 뒤를 봐요. 먼저 ./box up pg kafka
. ./capstone.sh; trap 'docker unpause "$KAFKA_BOX" > /dev/null 2>&1; cap_down' EXIT; cap_build; cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A
export EVENTS=kafka KAFKA; k_fresh; app_up $A $L
now() { echo "  반납된 대여 $(cap_sql "SELECT count(*) FROM rides WHERE state='RETURNED'")건, 아직 안 보낸 사건 $(cap_sql "SELECT count(*) FROM outbox WHERE done_at IS NULL")건, 지급 $(cap_sql "SELECT count(*) FROM grants")건, U1의 잔액 $(cap_sql "SELECT points FROM balances WHERE tenant_id='A' AND user_id='U1'")점"; }
echo "[브로커를 멈추고 R1을 반납]"; docker pause "$KAFKA_BOX" > /dev/null; ride_once lab-a-u1 K1 B17 > /dev/null; sleep 1.5; now
echo "  빠진 보상 찾기: $(cap_sql "$(cat scripts/29-missing.sql)")"
echo "[브로커가 돌아오면]"; docker unpause "$KAFKA_BOX" > /dev/null; until_sql 1 "SELECT count(*) FROM grants"; until_sql 0 "SELECT count(*) FROM outbox WHERE done_at IS NULL"; now
echo "  빠진 보상 찾기: $(cap_sql "$(cat scripts/29-missing.sql)" | wc -l)건"; sleep 1; n=$(k_count ride-events)
echo "[보냈다는 표시를 지우면 (표시하기 전에 꺼진 것과 같은 상태)]"
cap_sql "UPDATE outbox SET done_at = NULL"; until_sql 0 "SELECT count(*) FROM outbox WHERE done_at IS NULL"; sleep 1
echo "  토픽의 기록 ${n}건 → $(k_count ride-events)건"; now
echo "[보상 소비자가 읽은 자리를 잃고 처음부터 다시]"
kill $APP_PID; wait $APP_PID 2> /dev/null; k_cmd consumer-groups --group reward --topic ride-events --reset-offsets --to-earliest --execute > /dev/null
app_up $A $L; for _ in $(seq 40); do [ "$(k_cmd consumer-groups --group reward --describe | awk '$2=="ride-events"{n+=$6} END{print n+0}')" = 0 ] && break; sleep 0.3; done; now
echo "  발송사: $(curl -s "http://127.0.0.1:$L/notices")"
