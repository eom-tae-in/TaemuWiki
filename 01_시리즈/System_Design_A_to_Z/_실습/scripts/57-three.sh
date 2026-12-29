# 같은 일을 V1, V2, V3로 하고 드는 것을 견줘요. 먼저 ./box up pg redis kafka
. ./capstone.sh; trap cap_down EXIT; cap_build
box_mb() { docker stats --no-stream --format '{{.MemUsage}}' "$1" | python3 -c 'import re,sys; n,u=re.match(r"([\d.]+)(\w+)", sys.stdin.read()).groups(); print(round(float(n)*{"MiB":1.05,"GiB":1074,"KiB":0.001}[u]))'; }
cell() { python3 -c 'import sys,unicodedata as u; print("  "+"".join(s+" "*(int(n)-sum(2 if u.east_asian_width(c) in "WF" else 1 for c in s)) for s,n in zip(sys.argv[1::2],sys.argv[2::2])).rstrip())' "$@"; }
try() { # try 이름 부품 앱설정…
  local name=$1 parts=$2; shift 2; cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A; k_fresh; docker exec "$REDIS_BOX" redis-cli flushall > /dev/null
  local t; t=$(date +%s.%N); env "$@" MAP=true MAP_PG_URL="${PG_URL%%\?*}" REDIS_PORT=$REDIS_PORT KAFKA=$KAFKA PORT=$A DEVICE_URL=http://127.0.0.1:$L java -Xmx384m -jar "$CAP/build/libs/modutta.jar" > "$RUNS/app-$A.log" 2>&1 & APP_PID=$!; CAP_PIDS="$CAP_PIDS $APP_PID"
  t=$(date +%s.%N); cap_wait "http://127.0.0.1:$A/actuator/health/readiness"; local up; up=$(echo "$(date +%s.%N) - $t" | bc | xargs printf '%.0f초')
  cap_sql "INSERT INTO bikes(tenant_id, bike_id, station_id) SELECT 'A', 'P' || n, 'S1' FROM generate_series(1, 40) n"
  ride_once lab-a-u1 K0 P40 > /dev/null; until_sql 1 "SELECT count(*) FROM grants"                         # 첫 건은 몸풀기예요
  for n in $(seq 30); do ride_once lab-a-u1 K$n P$n > /dev/null; done; until_sql 31 "SELECT count(*) FROM grants"; until_sql 31 "SELECT count(*) FROM notices"
  curl -s -o /dev/null "http://127.0.0.1:$A/v1/stations/nearby?lon=127.0&lat=37.5" -H "Authorization: Bearer lab-a-u1"
  local lag bad mb=0 b; lag=$(cap_sql "SELECT to_char(1000 * percentile_cont(0.5) WITHIN GROUP (ORDER BY e), 'FM9990') || '/' || to_char(1000 * max(e), 'FM9990') || 'ms' FROM (SELECT extract(epoch FROM granted_at - returned_at) e FROM grants JOIN rides ON id = ride_id WHERE ride_id > 1) t")
  bad=$(docker exec -i "$PG_BOX" psql -X -q -U postgres -d modutta -At < sql/56-check.sql | grep -c 어긋남)
  for b in $parts; do mb=$((mb + $(box_mb "$b"))); done
  cell "$name" 6 "$(($(echo $parts | wc -w) + 1))개" 8 "$(($(awk '/VmRSS/{print $2}' /proc/$APP_PID/status) / 1000))MB" 10 "${mb}MB" 12 "$up" 10 "$lag" 18 "${bad}개" 6; cap_down; }
cell "" 6 "부품" 8 "앱" 10 "나머지" 12 "켜는 시간" 10 "반납에서 지급까지" 18 "어긋난 규칙" 6
try V1 "$PG_BOX"                         MAP_CACHE=false EVENTS=table
try V2 "$PG_BOX $REDIS_BOX"              MAP_CACHE=true  EVENTS=table
try V3 "$PG_BOX $REDIS_BOX $KAFKA_BOX"   MAP_CACHE=true  EVENTS=kafka
