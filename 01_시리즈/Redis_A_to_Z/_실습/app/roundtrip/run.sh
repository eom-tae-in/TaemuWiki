#!/usr/bin/env bash
# E01: 자바에서 넣은 값을 CLI로 확인해요. 일회용 Redis를 켜고, 끝나면 지워요.
cd "$(dirname "$0")" || exit 2
APP_LAB=$(docker run -d --rm -p 127.0.0.1::6379 redis:8.2.13 redis-server --save "" --appendonly no)
trap 'docker stop -t 1 "$APP_LAB" > /dev/null' EXIT
until docker exec "$APP_LAB" redis-cli PING 2> /dev/null | grep -q PONG; do sleep 0.1; done
APP_PORT=$(docker port "$APP_LAB" 6379/tcp | awk -F: 'NR==1 {print $NF}')
echo "# 실제로 고른 버전"
../../gradlew -q dependencies --configuration runtimeClasspath 2> /dev/null | grep -oE '(spring-data-redis|spring-core|lettuce-core|netty-transport):[^ ]*( -> [^ ]*)?' | sort -u
echo "# 자바로 넣고 읽기"
../../gradlew -q run --args="$APP_PORT" 2>&1 | grep -v -E 'Picked up|slf4j|SLF4J'
echo "# CLI로 확인. B 지역의 값만 남아 있어요"
docker exec "$APP_LAB" redis-cli GET 'lab05:{B:B17}:spring'
docker exec "$APP_LAB" redis-cli GET 'lab05:{A:B17}:spring'
docker exec "$APP_LAB" redis-cli PTTL 'lab05:{B:B17}:spring' | awk '{print ($1 > 0 && $1 <= 30000) ? "남은 시간은 0보다 크고 30,000 이하" : "이상해요 " $1}'
