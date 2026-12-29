# 서버 한 대가 손님을 받기까지. 켜는 방법 셋과 몸풀기를 견줘요. 먼저 ./box up pg
. ./capstone.sh; trap cap_down EXIT; cap_build; cap_db; L=$(free_port); W=$(free_port); lock_up "$L" "http://127.0.0.1:$W"
now() { date +%s%3N; }
J=$RUNS/thin; rm -rf "$J"; java -Djarmode=tools -jar "$CAP/build/libs/modutta.jar" extract --destination "$J" 2> /dev/null
start() { # start 이름 자바설정…
  local n=$1 p t; shift; p=$(free_port); t=$(now)
  PORT=$p DEVICE_URL=http://127.0.0.1:$L java -Xmx384m "$@" > "$RUNS/start.log" 2>&1 & local pid=$!
  until curl -fs -o /dev/null "http://127.0.0.1:$p/actuator/health/readiness"; do sleep 0.05; kill -0 $pid || { tail -3 "$RUNS/start.log"; return 1; }; done
  printf '  %s  %4.1f초\n' "$n" "$(echo "($(now) - $t) / 1000" | bc -l)"; kill $pid; wait $pid 2> /dev/null; }
start "" -jar "$J/modutta.jar" > /dev/null        # 표를 만드는 첫 실행은 버려요
PORT=0 java -Xmx384m -XX:ArchiveClassesAtExit="$RUNS/app.jsa" -Dspring.context.exit=onRefresh -jar "$J/modutta.jar" > "$RUNS/cds.log" 2>&1
echo "[켜기 시작해서 준비 검사가 통과하기까지]"
for _ in 1 2; do
  start "파일 하나(jar) 그대로   " -jar "$CAP/build/libs/modutta.jar"
  start "풀어 둔 폴더            " -jar "$J/modutta.jar"
  start "풀어 둔 폴더와 CDS 파일 " -XX:SharedArchiveFile="$RUNS/app.jsa" -jar "$J/modutta.jar"
done
cap_sql "INSERT INTO bikes(tenant_id, bike_id) SELECT 'A', 'S' || g FROM generate_series(1, 4000) g"
first() { local t; A=$(free_port); t=$(now); WARM=$2 app_up "$A" "$L"; echo "  $1: 준비까지 $(echo "($(now) - $t) / 1000" | bc -l | xargs printf '%.1f')초"
  RUN_BUILT=1 ./run ch49.First "http://127.0.0.1:$A" "$3" 2>&1 | grep -v '^Picked up'; kill "$APP_PID"; wait "$APP_PID" 2> /dev/null; return 0; }
echo "[준비 검사가 통과하자마자 초당 60건]"
first "바로 받음" 0 0
first "없는 자전거로 500번 불러 본 뒤 받음" 500 1000
