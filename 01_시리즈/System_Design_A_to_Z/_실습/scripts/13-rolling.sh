# 대여 서비스 두 대에 초당 100건을 보내면서 한 대를 내려요. 내리는 방법 셋을 견줘요. 먼저 ./box up pg
. ./capstone.sh; . ./front.sh; trap 'front_down; cap_down' EXIT; cap_build; cap_db; A=$(free_port); B=$(free_port); W=$(free_port); L=$(free_port)
lock_up "$L" "http://127.0.0.1:$W"
app_up "$B" "$L"
cap_sql "INSERT INTO bikes(tenant_id, bike_id) SELECT 'A', k || g FROM generate_series(0, 599) g, unnest(ARRAY['X', 'Y', 'Z', 'WX', 'WY', 'WZ', 'WB']) k"
# 저장이 0.1초 걸리게 만들어요. 내리는 순간 처리 중인 요청이 있어야 하니까요
cap_sql "CREATE FUNCTION slow() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN PERFORM pg_sleep(0.1); RETURN NEW; END'; CREATE TRIGGER slow BEFORE INSERT ON ride_intents FOR EACH ROW EXECUTE FUNCTION slow()"
cat > .runtime/haproxy.cfg <<C
global
  stats socket /tmp/admin.sock mode 600 level admin
defaults
  mode http
  retries 0
  timeout connect 1s
  timeout client 30s
  timeout server 30s
frontend web
  bind 127.0.0.1:$W
  default_backend app
backend app
  balance roundrobin
  option httpchk GET /actuator/health/readiness
  default-server check inter 500ms fall 2 rise 1
  server a 127.0.0.1:$A
  server b 127.0.0.1:$B
C
front_up haproxy:3.2 .runtime/haproxy.cfg /usr/local/etc/haproxy/haproxy.cfg "$W"
tell() { echo "$1" | docker exec -i "$FRONT" socat stdio /tmp/admin.sock > /dev/null; }
load() { RUN_BUILT=1 ./run ch13.Rolling "http://127.0.0.1:$1" "$2" "$3" "$PG_URL" 2>&1 | grep -v '^Picked up'; }
once() { curl -s -o /dev/null -w '%{time_total}초' -X POST "http://127.0.0.1:$B/v1/ride-intents" -H 'Authorization: Bearer lab-a-u1' -H "Idempotency-Key: $1" -H 'Content-Type: application/json' -d "{\"bike_id\":\"$1\"}"; }
echo "[갓 켠 서버] 첫 대여 $(once WB500), 다음 대여 $(once WB501)"
load "$B" WB 2 > /dev/null                       # 갓 켠 자바는 느려요. 재기 전에 직접 불러 몸을 풀어요
way() { echo "[$1]"; app_up "$A" "$L"; load "$A" "W$2" 2 > /dev/null; tell "set server app/a state ready"; sleep 1.2
  load "$W" "$2" 5 & local loading=$!
  sleep 2.5; $3; wait $loading; }
pull()   { kill -9 $APP_PID; wait $APP_PID 2> /dev/null; }
polite() { kill -TERM $APP_PID; }
drain()  { tell "set server app/a state drain"; sleep 1; kill -TERM $APP_PID; }
way "바로 죽이기 (kill -9)" X pull
way "하던 일만 끝내고 닫기 (SIGTERM)" Y polite
way "새 요청부터 끊고, 기다렸다가 닫기" Z drain
