#!/usr/bin/env bash
# 버려도 되는 PostgreSQL 17을 컨테이너로 켜요. 데이터는 메모리(tmpfs)에만 있어서 멈추면 사라져요.   ./db/start.sh
#   정전에서 살아남는지를 보는 실험에는 쓰지 마세요. 디스크가 아니에요.
set -euo pipefail
cd "$(dirname "$0")/.."; NAME=kf-pg-${KF_NAME:-single}; STATE=.runtime/${KF_NAME:-single}-pg.env
mkdir -p .runtime
docker inspect "$NAME" > /dev/null 2>&1 && { echo "이미 켜져 있어요: $NAME"; exit 0; }
# #region run
docker run -d --rm --name "$NAME" -p 127.0.0.1::5432 -e POSTGRES_PASSWORD=lab -e POSTGRES_DB=lab \
  --tmpfs /var/lib/postgresql/data postgres:17 -c wal_level=logical -c max_connections=200 > /dev/null
# #endregion
PORT=$(docker port "$NAME" 5432/tcp | head -1 | sed 's/.*://')
printf 'PG="jdbc:postgresql://127.0.0.1:%s/lab?user=postgres&password=lab"\nPG_PORT=%s\nPG_NAME=%s\n' "$PORT" "$PORT" "$NAME" > "$STATE"
for _ in $(seq 80); do                                     # 처음 만들 때 한 번 껐다 켜져서, 진짜 문이 열릴 때까지 기다려요
  docker logs "$NAME" 2>&1 | grep -q 'PostgreSQL init process complete' && docker exec "$NAME" pg_isready -q -h 127.0.0.1 -U postgres && { echo "켜짐: 127.0.0.1:$PORT"; exit 0; }
  sleep 0.25
done
echo "켜지 못했어요"; docker logs "$NAME" | tail -5; exit 1
