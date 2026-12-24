#!/usr/bin/env bash
# 내가 켠 PostgreSQL 컨테이너만 멈춰요. --rm으로 켜서 컨테이너도 함께 지워져요.
cd "$(dirname "$0")/.."; STATE=.runtime/${KF_NAME:-single}-pg.env
[ -r "$STATE" ] || { echo "켜진 실습 DB가 없어요"; exit 0; }
. "$STATE"; docker stop -t 2 "$PG_NAME" > /dev/null; rm -f "$STATE"; echo "멈췄어요: $PG_NAME"
