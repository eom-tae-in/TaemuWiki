#!/usr/bin/env bash
# pg_lab.py를 돌리고 핵심 출력만 남겨요. PG_BIN(initdb가 있는 폴더)과 PG_JAR(postgresql-42.7.14.jar)를 먼저 알려 줘야 해요.
cd "$(dirname "$0")" || exit 2
: "${PG_BIN:?PostgreSQL 17의 실행 파일 폴더를 적어 주세요}" "${PG_JAR:?postgresql-42.7.14.jar의 위치를 적어 주세요}"
run=(env PG_BIN="$PG_BIN" PG_JAR="$PG_JAR" TMPDIR=/tmp python3 "$PWD/pg_lab.py")
[ "$(id -u)" != 0 ] || run=(runuser -u "${LAB_USER:-nobody}" -- "${run[@]}")     # PostgreSQL은 root로 켤 수 없어요
cd /tmp && "${run[@]}" 2>&1 | grep -E '^(lost|different|initial|later|restored|Traceback|.*Error)'
