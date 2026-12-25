#!/usr/bin/env bash
# 켜 둔 PostgreSQL에 SQL을 쳐요. 표준 입력으로 받아요
cd "$(dirname "$0")/.." || exit 2; . ".runtime/${BOX:-box}.env"
docker exec -i "$PG_BOX" psql -X -q -U postgres -v ON_ERROR_STOP=1 -d "${1:-postgres}"
