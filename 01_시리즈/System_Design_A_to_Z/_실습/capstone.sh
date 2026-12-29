# 통합 프로젝트를 켜고 끄는 함수예요.  . ./capstone.sh 로 불러 쓰고, 먼저 ./box up pg (V2는 redis, V3는 kafka도)
export LC_ALL="${LC_ALL:-C.UTF-8}"; . ".runtime/${BOX:-box}.env"
CAP=$PWD/capstone; RUNS=$PWD/.runtime; CAP_PIDS=""
free_port() { python3 -c 'import socket; s=socket.socket(); s.bind(("127.0.0.1",0)); print(s.getsockname()[1])'; }
cap_build() { [ -n "${RUN_BUILT:-}" ] && [ -f "$CAP/build/libs/modutta.jar" ] || (cd "$CAP" && ./gradlew -q bootJar) || return 1
  [ "$RUNS/cap/BOOT-INF" -nt "$CAP/build/libs/modutta.jar" ] || { rm -rf "$RUNS/cap"; mkdir -p "$RUNS/cap"; (cd "$RUNS/cap" && jar xf "$CAP/build/libs/modutta.jar" && touch BOOT-INF); }; }
# 앱만의 새 DB를 만들어요. 다른 실험의 표와 섞이지 않고, 부를 때마다 처음부터 시작해요
cap_db() { docker exec "$PG_BOX" psql -q -U postgres -c 'DROP DATABASE IF EXISTS modutta WITH (FORCE)' -c 'CREATE DATABASE modutta' 2> /dev/null; export PG_URL="${PG_URL/\/postgres?/\/modutta?}"; }
cap_sql() { docker exec -i "$PG_BOX" psql -X -q -U postgres -d modutta -At -F ' | ' -c "$1"; }
cap_wait() { local last=$!; for _ in $(seq 150); do curl -fs -o /dev/null "$1" && return 0; kill -0 $last 2> /dev/null || break; sleep 0.2; done; echo "켜지지 않았어요: $1"; exit 1; }
lock_up() { # lock_up 장치포트 대여서비스주소
  java -cp "$RUNS/cap/BOOT-INF/classes:$RUNS/cap/BOOT-INF/lib/*" modutta.mocklock.MockLock "$1" "$2" > "$RUNS/lock.log" 2>&1 & CAP_PIDS="$CAP_PIDS $!"; cap_wait "http://127.0.0.1:$1/moves"; }
app_up() { # app_up 포트 장치포트 [설정…]
  local p=$1 d=$2; shift 2
  PORT=$p DEVICE_URL=http://127.0.0.1:$d java -Xmx384m -jar "$CAP/build/libs/modutta.jar" "$@" > "$RUNS/app-$p.log" 2>&1 & APP_PID=$!; CAP_PIDS="$CAP_PIDS $APP_PID"
  cap_wait "http://127.0.0.1:$p/actuator/health/readiness"; }
cap_down() { [ -z "$CAP_PIDS" ] || kill $CAP_PIDS 2> /dev/null; wait $CAP_PIDS 2> /dev/null; CAP_PIDS=""; }
# 한 번 빌리고 반납까지 끝내요. ride_once 토큰 요청키 자전거. 대여 번호를 돌려줘요. A와 L에 앱과 장치의 포트가 있어야 해요
ride_once() {
  local r id g
  r=$(curl -s -X POST "http://127.0.0.1:$A/v1/ride-intents" -H "Authorization: Bearer $1" -H "Idempotency-Key: $2" -H 'Content-Type: application/json' -d "{\"bike_id\":\"$3\"}" | grep -o '"ride_id":"R[0-9]*"' | grep -o 'R[0-9]*'); id=${r#R}
  for _ in $(seq 60); do [ "$(cap_sql "SELECT state FROM rides WHERE id=$id")" = ACTIVE ] && break; sleep 0.1; done
  curl -s -o /dev/null -X POST "http://127.0.0.1:$A/v1/rides/$r/return" -H "Authorization: Bearer $1"
  g=$(cap_sql "SELECT 'command=C' || id || '&gen=' || generation FROM lock_commands WHERE ride_id=$id")
  curl -s "http://127.0.0.1:$L/lock?$g&bike=$3&result=LOCKED" > /dev/null; echo "$r"; }
# 조건이 맞을 때까지 기다려요. until_sql 원하는답 SQL
until_sql() { for _ in $(seq 100); do [ "$(cap_sql "$2")" = "$1" ] && return 0; sleep 0.2; done; echo "  (20초를 기다려도 안 됐어요: $2 → $(cap_sql "$2"))"; }
k_cmd() { local t=$1; shift; docker exec -i "$KAFKA_BOX" "/opt/kafka/bin/kafka-$t.sh" --bootstrap-server "$KAFKA" "$@" 2> /dev/null; }
k_fresh() { local g; for g in $(k_cmd consumer-groups --list); do k_cmd consumer-groups --delete --group "$g" > /dev/null; done                   # 앞 실험의 토픽과 읽은 자리를 지워요
  k_cmd topics --delete --if-exists --topic 'ride-events.*' > /dev/null; for _ in $(seq 20); do [ -z "$(k_cmd topics --list | grep ride-events)" ] && return; sleep 0.3; done; }
k_count() { k_cmd get-offsets --topic "$1" | awk -F: '{n+=$3} END {print n+0}'; }           # 토픽에 쌓인 건수
k_put() { k_cmd console-producer --topic "$1" --reader-property parse.key=true --reader-property key.separator='|' > /dev/null; }
