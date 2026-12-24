#!/usr/bin/env bash
# 서비스를 통째로 켜고, 손님처럼 묻고, Redis에 무엇이 남았는지 redis-cli로 봐요. 끝나면 모두 내려요.
#   쓰는 것: docker compose, curl. 포트는 비어 있는 것을 골라요. 이미 켜 둔 서버에는 붙지 않아요.
cd "$(dirname "$0")" || exit 2; export LC_ALL=C.UTF-8
free() { python3 -c 'import socket; s = socket.socket(); s.bind(("127.0.0.1", 0)); print(s.getsockname()[1])'; }
BIKE_DB_PASSWORD=$(head -c 18 /dev/urandom | base64 | tr -d '/+='); BIKE_DB_PORT=$(free); BIKE_REDIS_PORT=$(free); BIKE_PORT=$(free)
export BIKE_DB_PASSWORD BIKE_DB_PORT BIKE_REDIS_PORT BIKE_PORT
UP="docker compose -p rd-demo-$$"
trap '[ -n "$APP" ] && kill "$APP" 2> /dev/null; wait 2> /dev/null; $UP down -v > /dev/null 2>&1' EXIT
$UP up -d --wait > /dev/null 2>&1 || { echo "컨테이너를 못 켰어요"; exit 1; }
java -Dfile.encoding=UTF-8 -cp "$(cat build/run.path)" bike.BikeApplication --bike.sample=true > build/demo.log 2>&1 & APP=$!
for _ in $(seq 150); do [ "$(curl -s -o /dev/null -w '%{http_code}' "http://127.0.0.1:$BIKE_PORT/A/bikes/B17")" = 200 ] && break; sleep 0.2; done

HOST=http://127.0.0.1:$BIKE_PORT
ask() { echo "$ curl $(echo "${1//$HOST/}" | sed 's/1,2,3.*,30$/1,2,3,…,30/')"; curl -s "$1"; echo; }
cli() { echo "> $*"; docker exec "$($UP ps -q redis)" redis-cli "$@"; }
approve() { echo "$ $1 승인 요청, 번호 $2, 자전거 $3"; curl -s -X POST "$HOST/A/approvals" -H "X-Rider: $1" -H "Idempotency-Key: $2" -H 'Content-Type: application/json' -d "{\"bike\":\"$3\"}" | sed -E 's/"id":"[0-9a-f]+"/"id":"…"/'; echo; }

echo "# 지도 조각 하나의 수량"
ask "$HOST/A/map/counts?tiles=1883-6352" | cut -c1-76
cli TTL lab05:A:map:count:v1:1883-6352
cli GET lab05:A:map:count:v1:1883-6352 | cut -c1-76
echo "# 자전거 한 대를 보고, 빌리고, 같은 번호로 다시"
ask "$HOST/A/bikes/B17"
approve U1 k1 B17; approve U1 k1 B17; approve U2 k2 B17
sleep 0.6; echo "# 0.2초마다 도는 알림이 Redis를 바꾼 뒤"
cli MGET 'lab05:{A:B17}:rev' 'lab05:{A:B17}:snap'
ask "$HOST/A/bikes/B17"
echo "# 화면이 너무 넓으면"
ask "$HOST/A/map/counts?tiles=$(seq -s, 1 30)"
echo "# Redis를 끄고 다시"
$UP stop -t 1 redis > /dev/null 2>&1
ask "$HOST/A/bikes/B18"
approve U2 k9 B18
