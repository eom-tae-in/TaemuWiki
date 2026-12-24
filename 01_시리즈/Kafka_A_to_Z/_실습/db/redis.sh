#!/usr/bin/env bash
# 51장에서 견줄 Redis 한 대. 데이터는 버려도 되는 것이에요.   ./db/redis.sh start | stop
set -euo pipefail
cd "$(dirname "$0")/.."; NAME=kf-redis-${KF_NAME:-single}; STATE=.runtime/${KF_NAME:-single}-redis.env
case "${1:-}" in
  start) docker inspect "$NAME" > /dev/null 2>&1 && exit 0
         docker run -d --rm --name "$NAME" -p 127.0.0.1::6379 redis:8.2.13 redis-server --save "" --appendonly yes --appendfsync everysec > /dev/null
         mkdir -p .runtime; printf 'REDIS=redis://127.0.0.1:%s\nREDIS_NAME=%s\n' "$(docker port "$NAME" 6379/tcp | head -1 | sed 's/.*://')" "$NAME" > "$STATE"
         for _ in $(seq 40); do docker exec "$NAME" redis-cli ping 2> /dev/null | grep -q PONG && { echo "켜짐: $NAME"; exit 0; }; sleep 0.25; done; echo "켜지 못했어요"; exit 1;;
  stop)  docker rm -f "$NAME" > /dev/null 2>&1 || true; rm -f "$STATE"; echo "멈췄어요: $NAME";;
  *)     sed -n 2p "$0"; exit 2;;
esac
