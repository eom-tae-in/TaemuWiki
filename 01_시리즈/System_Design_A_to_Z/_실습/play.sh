#!/usr/bin/env bash
# 통합 프로젝트를 켜 두고 손으로 눌러 봐요. 끝낼 때는 Ctrl+C. 켠 것을 모두 끄고 자료도 지워요.
#   ./play.sh        V1. 앱 하나와 DB 하나
#   ./play.sh 2      V2. 지도를 Redis에
#   ./play.sh 3      V3. 반납 사건을 Kafka로
cd "$(dirname "$0")" || exit 2
V=${1:-1}; case $V in 1) need="pg";; 2) need="pg redis";; 3) need="pg redis kafka";; *) echo "1, 2, 3 가운데 하나를 적어 주세요"; exit 2;; esac
export BOX=play; ./box up $need > /dev/null || exit 1
. ./capstone.sh
trap 'echo; cap_down; ./box down; exit 0' INT TERM
cap_build && cap_db; A=${PORT:-$(free_port)}; L=$(free_port); lock_up $L http://127.0.0.1:$A
export MAP=true MAP_PG_URL="${PG_URL%%\?*}" MAP_CACHE=false
[ "$V" = 1 ] || export MAP_CACHE=true REDIS_PORT
[ "$V" != 3 ] || export EVENTS=kafka KAFKA
app_up $A $L
cat <<T
켜졌어요: V$V. 다른 터미널을 열고 하나씩 쳐 보세요.

  지도 보기      curl -s "http://127.0.0.1:$A/v1/stations/nearby?lon=127.0&lat=37.5&radius=500" -H "Authorization: Bearer lab-a-u1"
  빌리기         curl -i -X POST http://127.0.0.1:$A/v1/ride-intents -H "Authorization: Bearer lab-a-u1" -H "Idempotency-Key: K1" -H "Content-Type: application/json" -d '{"bike_id":"B17"}'
  어떻게 됐나    curl -s http://127.0.0.1:$A/v1/ride-intents/R1 -H "Authorization: Bearer lab-a-u1"
  반납하기       curl -i -X POST http://127.0.0.1:$A/v1/rides/R1/return -H "Authorization: Bearer lab-a-u1"
  자물쇠 잠그기  curl -s "http://127.0.0.1:$L/lock?command=C1&bike=B17&gen=8&result=LOCKED"
  표 들여다보기  docker exec -it $(echo "$PG_BOX" | cut -c1-12) psql -U postgres -d modutta
  장치 끊기      curl -X POST -d 'confirm=off' http://127.0.0.1:$L/mode     (다시 켜기는 confirm=on)

끝낼 때는 여기서 Ctrl+C
T
while kill -0 $APP_PID 2> /dev/null; do sleep 1; done; echo "앱이 꺼졌어요. 기록은 .runtime/app-$A.log"; cap_down; ./box down
