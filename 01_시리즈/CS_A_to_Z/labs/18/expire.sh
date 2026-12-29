#!/bin/bash
# 반례: 코드는 그대로 두고 멱등 기록의 보관 기간만 줄이면, 같은 재전송이 다른 답을 받아요.
cd "$(dirname "$0")"; LIB=${LIB:-lib}
P="psql -h localhost -U postgres -d lab -q"; export PGPASSWORD=lab
java -cp "$LIB/*" Pebble.java 8181 서버1 > /tmp/expire.log & S=$!; trap 'kill $S' EXIT
$P -f schema.sql 2>/dev/null; until grep -q 준비됨 /tmp/expire.log; do sleep 0.2; done
send() { curl -s -w '  (%{http_code})\n' -H 'Authorization: Bearer demo-u1' -H 'Idempotency-Key: k1' -H "X-Request-Id: $1" -d '{"bike_id":"B17"}' http://localhost:8181/v1/tenants/A/rental-approvals; }
echo -n "req-1 처음               "; send req-1
echo -n "req-2 기록이 남아 있을 때 "; send req-2
$P -c "delete from pebble18.idempotency_record"; echo "      (보관 기간이 지나 멱등 기록을 지웠어요)"
echo -n "req-3 기록이 지워진 뒤    "; send req-3
echo "DB의 승인: $($P -At -c "select 'R'||approval_id||' '||user_id||' '||bike_id from pebble18.rental_approval")"
