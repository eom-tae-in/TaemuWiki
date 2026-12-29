# 한 대여를 처음부터 끝까지 따라가요. 응답 유실, 늦은 확인, 옛 지도, 꺼짐, 중복을 차례로 넣어요. 먼저 ./box up pg redis kafka
. ./capstone.sh; trap 'docker unpause "$KAFKA_BOX" > /dev/null 2>&1; cap_down' EXIT; [ -n "${CAP_READY:-}" ] || cap_build; cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A
export EVENTS=kafka KAFKA MAP=true REDIS_PORT MAP_PG_URL="${PG_URL%%\?*}"; k_fresh; docker exec "$REDIS_BOX" redis-cli flushall > /dev/null; app_up $A $L --modutta.map.fresh-for=2s
R() { docker exec "$REDIS_BOX" redis-cli --raw "$@" < /dev/null; }
hold()  { curl -s -X POST "http://127.0.0.1:$A/v1/ride-intents" -H "Authorization: Bearer $1" -H "Idempotency-Key: $2" -H 'Content-Type: application/json' -d '{"bike_id":"B17"}' | grep -o '"ride_id":"R[0-9]*"\|"title":"[^"]*"' | cut -d'"' -f4; }
said()  { curl -s "http://127.0.0.1:$L/lock?command=$1&bike=B17&gen=$2&result=$3"; }
bike()  { cap_sql "SELECT '배정 버전 ' || version || ', 주인 ' || coalesce('R' || held_by, '없음') FROM bikes WHERE tenant_id='$1' AND bike_id='B17'"; }
ride()  { cap_sql "SELECT 'R' || r.id || ' ' || state || ', C' || c.id || ' ' || status FROM rides r JOIN lock_commands c ON c.ride_id = r.id WHERE r.id = $1"; }
map()   { curl -s "http://127.0.0.1:$A/v1/stations/nearby?lon=127.0&lat=37.5" -H "Authorization: Bearer lab-a-u2" | python3 -c 'import json,sys; d=json.load(sys.stdin); from datetime import datetime,timedelta as t; print("S1 %d대, 본 시각 %s" % (next(i["bikes"] for i in d["items"] if i["station_id"]=="S1"), (datetime.fromisoformat(d["observed_at"][:19])+t(hours=9)).strftime("%H:%M:%S")))'; }
money() { echo "수신 $(cap_sql "SELECT count(*) FROM received_events WHERE consumer='reward'"), 지급 $(cap_sql "SELECT count(*) FROM grants"), 충돌 $(cap_sql "SELECT count(*) FROM conflicts"), 잔액 $(cap_sql "SELECT points FROM balances WHERE tenant_id='A' AND user_id='U1'")점"; }
caught_up() { local g; for g in reward stats-v1 notice; do for _ in $(seq 40); do [ "$(k_cmd consumer-groups --group $g --describe | awk '$2=="ride-events"{n+=$6} END{print n+0}')" = 0 ] && break; sleep 0.3; done; done; sleep 0.3; }
lost()  { python3 - "$A" "$1" "$2" <<'P'
import socket, sys                                           # 요청을 다 보내고, 답을 읽지 않은 채 끊어요
port, token, key = sys.argv[1:]; body = '{"bike_id":"B17"}'
s = socket.create_connection(("127.0.0.1", int(port)))
s.sendall(f"POST /v1/ride-intents HTTP/1.1\r\nHost: x\r\nAuthorization: Bearer {token}\r\nIdempotency-Key: {key}\r\nContent-Type: application/json\r\nContent-Length: {len(body)}\r\n\r\n{body}".encode()); s.close()
P
}
echo "[준비]        A의 B17: $(bike A)   B의 B17: $(bike B)"
echo "              A의 U1: $(cap_sql "SELECT points FROM balances WHERE tenant_id='A' AND user_id='U1'")점"
echo "[첫 지도]      $(map)"; K=map:v1:A:12700:3750; at=$(R hget $K at); body=$(R hget $K body)      # 늦게 도착할 옛 칸을 챙겨 둬요
curl -s -X POST -d 'confirm=off' "http://127.0.0.1:$L/mode"
echo "[동시 요청]    U1이 K1을 보내고 답을 못 받음"; lost lab-a-u1 K1; until_sql 1 "SELECT count(*) FROM ride_intents WHERE outcome IS NOT NULL"
echo "              같은 K1으로 다시: $(hold lab-a-u1 K1)   U2가 K2로: $(hold lab-a-u2 K2)"
echo "              대여 $(cap_sql "SELECT count(*) FROM rides")건, 명령 $(cap_sql "SELECT count(*) FROM lock_commands")건, A는 $(bike A)"
echo "              B의 B17: $(bike B)"
until_sql UNKNOWN "SELECT state FROM rides WHERE id = 1"
echo "[늦은 확인]    $(ride 1)   U2가 K3으로: $(hold lab-a-u2 K3)"
echo "              옛 세대의 확인: $(said C1 7 UNLOCKED)   맞는 확인: $(said C1 8 UNLOCKED)   또 한 번: $(said C1 8 UNLOCKED)"
echo "              $(ride 1), 자물쇠가 움직인 횟수 $(curl -s "http://127.0.0.1:$L/moves")"
R flushall > /dev/null; R hset $K at "$at" body "$body" > /dev/null
echo "[옛 지도]      Redis를 다 잃고 옛 칸이 도착: S1 $(R hget $K body | grep -o '"S1"[^}]*"bikes":[0-9]' | sed 's/.*://')대"
echo "              그걸 보고 U2가 K4로: $(hold lab-a-u2 K4)"
echo "              원본에서 다시 읽은 지도: $(map)"
echo "[반납과 꺼짐]   Kafka가 멈춘 사이에 반납하고, 서버를 강제로 끔"; docker pause "$KAFKA_BOX" > /dev/null
curl -s -o /dev/null -X POST "http://127.0.0.1:$A/v1/rides/R1/return" -H "Authorization: Bearer lab-a-u1"; said C1 8 LOCKED > /dev/null
kill -9 $APP_PID; wait $APP_PID 2> /dev/null; docker unpause "$KAFKA_BOX" > /dev/null
echo "              꺼진 동안: 대여 $(cap_sql "SELECT state FROM rides WHERE id=1"), $(bike A), 못 알린 사건 $(cap_sql "SELECT count(*) FROM outbox WHERE done_at IS NULL")건"
echo "              $(money)"
from=$(date +%s); app_up $A $L --modutta.map.fresh-for=2s; up=$(($(date +%s) - from))
for t in grants notices daily_returns; do for _ in $(seq 400); do [ "$(cap_sql "SELECT count(*) FROM $t")" = 1 ] && break; sleep 0.2; done; done
echo "              ${up}초 뒤 다시 켜지고, $(($(date +%s) - from))초 뒤 지급과 알림까지 끝남"
echo "              못 알린 사건 $(cap_sql "SELECT count(*) FROM outbox WHERE done_at IS NULL")건, $(money)"
e1=$(k_cmd console-consumer --topic ride-events --from-beginning --max-messages 1 --timeout-ms 8000); old=$(echo "$e1" | grep -o '"event_id": "[^"]*"')
{ echo "A:R1|$e1"; echo "A:R1|${e1/$old/\"event_id\": \"$(python3 -c 'import uuid; print(uuid.uuid4())')\"}"; echo "A:R1|${e1/\"U1\"/\"U2\"}"; } | k_put ride-events; caught_up
echo "[지급]        E1 다시, 새 번호 E2, 내용이 바뀐 E1을 넣음 (토픽에 $(k_count ride-events)건)"
echo "              $(money)"
echo "              통계 $(cap_sql "SELECT sum(returns) FROM daily_returns WHERE version='v1'")건, 알림 $(cap_sql "SELECT count(*) FROM notices")건 ($(curl -s "http://127.0.0.1:$L/notices"))"
echo "[다음 대여]    U2가 K5로: $(hold lab-a-u2 K5), $(bike A)"; until_sql SENT "SELECT status FROM lock_commands WHERE id = 2"
echo "              R1의 옛 확인이 또 도착: $(said C1 8 UNLOCKED)   R1은 $(cap_sql "SELECT state FROM rides WHERE id=1")"
said C2 10 UNLOCKED > /dev/null
until_sql ACTIVE "SELECT state FROM rides ORDER BY id DESC LIMIT 1"
echo "[R1의 증거]    요청부터 흐른 시간 | 남은 기록"
cap_sql "WITH r AS (SELECT * FROM rides WHERE id = 1), t(at, said) AS (
  SELECT i.created_at, '요청 ' || idem_key || ' -> R1' FROM ride_intents i WHERE ride_id = 1
  UNION ALL SELECT created_at, '확보. 배정 버전 ' || held_version FROM r
  UNION ALL SELECT sent_at, '명령 C' || id || '을 자물쇠에 보냄. 세대 ' || generation || ', ' || attempts || '번 시도' FROM lock_commands WHERE ride_id = 1
  UNION ALL SELECT confirmed_at, '명령 C' || id || '의 동작을 확인' FROM lock_commands WHERE ride_id = 1
  UNION ALL SELECT returned_at, '반납 확정' FROM r
  UNION ALL SELECT o.created_at, '사건 ' || left(event_id::text, 8) || '을 함께 적음' FROM outbox o WHERE ride_id = 1
  UNION ALL SELECT o.done_at, '사건을 Kafka에 넘김' FROM outbox o WHERE ride_id = 1
  UNION ALL SELECT granted_at, user_id || '에게 ' || points || '점 지급. 규칙 ' || rule_version || '판' FROM grants WHERE ride_id = 1
  UNION ALL SELECT accepted_at, '알림을 발송사가 받음' FROM notices WHERE ride_id = 1)
SELECT '              ' || to_char(extract(epoch FROM t.at - r.created_at), '990.0') || '초', said FROM t, r ORDER BY t.at, said"
echo "[대사]"; docker exec -i "$PG_BOX" psql -X -q -U postgres -d modutta -At < sql/56-check.sql | sed 's/^/  /'
