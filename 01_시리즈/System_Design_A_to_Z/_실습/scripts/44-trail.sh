# 한 대여를 끝까지 따라가요. 추적 번호로는 어디서 끊기고, 대여 번호로는 무엇이 이어질까요? 먼저 ./box up pg
. ./capstone.sh; trap cap_down EXIT; cap_build; cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A; app_up $A $L
call() { curl -s -o /dev/null "http://127.0.0.1:$A$2" -X "$1" -H "traceparent: 00-$3-00f067aa0ba902b7-01" -H "Authorization: Bearer lab-a-u1" -H 'Content-Type: application/json' "${@:4}"; }
t() { printf "%s%031d" "$1" 0; }                                              # 알아보기 쉬운 추적 번호: a000…, b000…
call POST /v1/ride-intents "$(t a)" -H 'Idempotency-Key: K1' -d '{"bike_id":"B17"}'    # 응답이 사라졌다고 쳐요
call POST /v1/ride-intents "$(t b)" -H 'Idempotency-Key: K1' -d '{"bike_id":"B17"}'    # 앱이 같은 키로 다시 물었어요
until_sql ACTIVE "SELECT state FROM rides WHERE id = 1"
call GET /v1/ride-intents/R1 "$(t c)"; call POST /v1/rides/R1/return "$(t d)"
curl -s "http://127.0.0.1:$L/lock?command=C1&bike=B17&gen=8&result=LOCKED" > /dev/null; until_sql 1 "SELECT count(*) FROM grants WHERE ride_id = 1"; cap_down
echo "[추적 a로 찾은 기록]"; grep -h 'trace=a' .runtime/app-$A.log | sed 's/.*trace=/  trace=/'
echo "[대여 R1로 찾은 기록]"; grep -h 'ride=R1$' .runtime/app-$A.log | sed 's/.*trace=/  trace=/'
cap_sql "SELECT '  ' || e FROM (
  SELECT 1 n, '대여 요청  키 ' || idem_key || ' -> R' || ride_id || ' (한 줄)' e FROM ride_intents WHERE ride_id = 1
  UNION ALL SELECT 2, '장치 명령  C' || id || ', 세대 ' || generation || ', ' || status FROM lock_commands WHERE ride_id = 1
  UNION ALL SELECT 3, '반납 사건  ' || type || ' ' || left(event_id::text, 8) || CASE WHEN done_at IS NULL THEN ' 대기' ELSE ' 전달함' END FROM outbox WHERE ride_id = 1
  UNION ALL SELECT 4, '보상 원장  ' || user_id || '에게 ' || points || '점' FROM grants WHERE ride_id = 1) t ORDER BY n"
