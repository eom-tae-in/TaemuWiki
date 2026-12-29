# 겉모습이 다른 같은 지급, 내용이 바뀐 같은 사건, 읽을 수 없는 사건을 Kafka에 직접 넣어요. 먼저 ./box up pg kafka
. ./capstone.sh; trap cap_down EXIT; cap_build; cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A
export EVENTS=kafka KAFKA; k_fresh; app_up $A $L
now() { echo "  수신 $(cap_sql "SELECT count(*) FROM received_events WHERE consumer='reward'")건, 지급 $(cap_sql "SELECT count(*) FROM grants")건, 충돌 $(cap_sql "SELECT count(*) FROM conflicts")건, 잔액 U1 $(cap_sql "SELECT points FROM balances WHERE tenant_id='A' AND user_id='U1'")점 U2 $(cap_sql "SELECT points FROM balances WHERE tenant_id='A' AND user_id='U2'")점"; }
caught_up() { for _ in $(seq 40); do sleep 0.3; [ "$(k_cmd consumer-groups --group reward --describe | awk '$2=="ride-events"{n+=$6} END{print n+0}')" = 0 ] && return; done; echo "  (아직 밀려 있어요)"; }
new_id() { python3 -c 'import uuid; print(uuid.uuid4())'; }
echo "[R1을 반납. 사건 E1]"; ride_once lab-a-u1 K1 B17 > /dev/null; until_sql 1 "SELECT count(*) FROM grants"; now
e1=$(k_cmd console-consumer --topic ride-events --from-beginning --max-messages 1 --timeout-ms 8000)
id() { echo "$e1" | sed "s/\"event_id\": \"[^\"]*\"/\"event_id\": \"$1\"/"; }
echo "[E1을 그대로 한 번 더]";                 echo "A:R1|$e1" | k_put ride-events; caught_up; now
echo "[새 번호 E2, 같은 R1]";                 echo "A:R1|$(id $(new_id))" | k_put ride-events; caught_up; now
echo "[번호는 E1인데 받을 사람이 U2]";          echo "A:R1|${e1/\"U1\"/\"U2\"}" | k_put ride-events; caught_up; now
echo "[새 번호 E3, 같은 R1, 받을 사람이 U2]";    e3=$(id $(new_id)); echo "A:R1|${e3/\"U1\"/\"U2\"}" | k_put ride-events; caught_up; now
echo "[이름이 바뀐 칸(rider_id)으로 온 R90, 바로 뒤에 정상 R91. 같은 파티션]"
bad=$(id $(new_id) | sed 's/"R1"/"R90"/; s/user_id/rider_id/'); good=$(id $(new_id) | sed 's/"R1"/"R91"/; s/"U1"/"U2"/')
printf 'A:R1|%s\nA:R1|%s\n' "$bad" "$good" | k_put ride-events; caught_up; now; echo "  옆으로 치운 사건 $(k_count ride-events-dlt)건"
echo "[치운 사건의 칸 이름을 고쳐 다시 넣기]"
k_cmd console-consumer --topic ride-events-dlt --from-beginning --max-messages 1 --timeout-ms 8000 | sed 's/rider_id/user_id/; s/^/A:R1|/' | k_put ride-events; caught_up; now
