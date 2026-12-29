# 통계가 사건 번호로 중복을 가리면? 대여 번호로 가리는 지금 코드와 견줘요. 먼저 ./box up pg kafka
. ./capstone.sh; trap cap_down EXIT; cap_build
try() { # try 이름. 지금 켜진 CAP의 코드로 같은 반납을 세 번 알려요
  cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A; k_fresh; EVENTS=kafka KAFKA=$KAFKA app_up $A $L
  ride_once lab-a-u1 K1 B17 > /dev/null; until_sql 1 "SELECT sum(returns) FROM daily_returns"; until_sql 1 "SELECT count(*) FROM grants"
  local e1 old; e1=$(k_cmd console-consumer --topic ride-events --from-beginning --max-messages 1 --timeout-ms 8000); old=$(echo "$e1" | grep -o '"event_id": "[^"]*"')
  { echo "A:R1|$e1"; echo "A:R1|${e1/$old/\"event_id\": \"$(python3 -c 'import uuid; print(uuid.uuid4())')\"}"; } | k_put ride-events; until_sql 2 "SELECT count(*) FROM received_events WHERE consumer='reward'"; sleep 1.5
  echo "[$1]  반납 $(cap_sql "SELECT count(*) FROM rides WHERE state='RETURNED'")건, 사건 $(k_count ride-events)건 -> 지급 $(cap_sql "SELECT count(*) FROM grants")건, 통계 $(cap_sql "SELECT sum(returns) FROM daily_returns")건"; cap_down; }
W=$PWD/.runtime/unit; rm -rf "$W"; mkdir -p "$W/capstone"; cp -r "$CAP"/{gradle,gradlew,*.kts,gradle.properties,src} "$W/capstone/"
python3 - "$W/capstone/src/main/kotlin/modutta/stats/StatsListener.kt" <<'P'
import sys; p = sys.argv[1]; s = open(p).read()               # 복사본만 고쳐요. 원래 코드는 그대로예요
for a, b in (("INSERT INTO counted_returns(version, tenant_id, ride_id)", "INSERT INTO received_events(consumer, tenant_id, event_id, body_hash)"),
             ("VALUES (?, ?, ?) ON CONFLICT DO NOTHING", "VALUES (?, ?, ?, ?) ON CONFLICT DO NOTHING"), (".params(version, e.tenant, e.ride)", ".params(\"stats-$version\", e.tenant, e.eventId, e.bodyHash)")):
    assert s.count(a) == 1, a; s = s.replace(a, b)
open(p, "w").write(s)
P
now=$CAP; runs=$RUNS; CAP=$W/capstone; RUNS=$W; RUN_BUILT= cap_build; try "사건 번호로 가림"
CAP=$now; RUNS=$runs; try "대여 번호로 가림"
