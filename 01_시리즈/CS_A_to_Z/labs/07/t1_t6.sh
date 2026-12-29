#!/bin/bash
# T1, T2, T4, T6을 차례로 재현해요. 필요한 것: cs-pg라는 이름의 PostgreSQL 컨테이너
cd "$(dirname "$0")"
sql() { docker exec -i cs-pg psql -X -q -U postgres -d lab "$@"; }
reset() { sql < schema.sql 2>/dev/null; }
approve() { sql -v tenant=A -v user="$1" -v key="$2" -v bike="$3" -v fail="${4:-false}" < approve.sql; }
check() { sql < verify.sql | sed '/^$/d; s/^/  /'; }

echo "== 정상 승인(T1)  U1이 A/B17을 k1로 요청"; reset; approve U1 k1 B17; check
echo; echo "== 응답 유실(T2)  응답이 사라졌다고 치고 같은 요청을 다시 보냄"; approve U1 k1 B17; check
echo; echo "== 다른 요청에 같은 키(T4)  같은 k1로 B18을 요청"; approve U1 k1 B18; check
echo; echo "== 저장 중 고장(T6)  자전거를 바꾼 직후 예외"; reset; approve U1 k1 B17 true; check
echo "  같은 요청을 다시 처리"; approve U1 k1 B17; check
