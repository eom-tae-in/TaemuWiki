#!/usr/bin/env bash
# 테스트의 시계를 멈춰도 DB의 시계는 따로 가는지 확인해요. 임시 MySQL을 띄우고 끝나면 지워요.
cd "$(dirname "$0")" || exit 2
docker run -d --rm --name te-db-clock -e MYSQL_ALLOW_EMPTY_PASSWORD=yes -e MYSQL_DATABASE=lab mysql:8.4 > /dev/null || exit 2
trap 'docker stop te-db-clock > /dev/null' EXIT
for _ in $(seq 60); do docker exec te-db-clock mysql -h127.0.0.1 -e 'SELECT 1' lab > /dev/null 2>&1 && break; sleep 1; done
docker exec -i te-db-clock mysql -h127.0.0.1 --table lab < db-clock.sql
