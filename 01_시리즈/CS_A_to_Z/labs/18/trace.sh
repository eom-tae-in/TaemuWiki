#!/bin/bash
# 요청 한 건을 앱에서 DB까지 따라가며 층마다 증거를 하나씩 모아요. 서버는 이 스크립트가 켜고 꺼요.
cd "$(dirname "$0")"; LIB=${LIB:-lib}
q() { PGPASSWORD=lab psql -h localhost -U postgres -d lab -qAt -F ' | ' -c "set search_path=pebble18; $1"; }
PGPASSWORD=lab psql -h localhost -U postgres -d lab -q -f schema.sql 2>/dev/null
RELAY=1500 MAP_TTL=60000 java -cp "$LIB/*" Pebble.java 8181 서버1 > /tmp/trace.log & S=$!; trap 'kill $S' EXIT
until grep -q 준비됨 /tmp/trace.log; do sleep 0.2; done
U=http://localhost:8181/v1/tenants/A
W='  이름 풀이 %{time_namelookup}초, 연결 %{time_connect}초, 첫 바이트 %{time_starttransfer}초, 새로 연 연결 %{num_connects}개\n'
AUTH='Authorization: Bearer demo-u1'

echo "[1] 지도 보기 두 번. 같은 연결을 다시 써요"
curl -s -w "\n$W" -H "$AUTH" $U/map $U/map
echo "[2] 대여 승인 한 건"
curl -s -w "\n$W" -H "$AUTH" -H 'Content-Type: application/json' -H 'Idempotency-Key: k1' -H 'X-Request-Id: req-1' -d '{"bike_id":"B17"}' $U/rental-approvals
echo "[3] 바로 다시 본 지도"; curl -s -H "$AUTH" $U/map; echo
echo "[4] DB의 줄마다 적힌 트랜잭션 번호(xmin)"
q "select '  자전거    ', tenant_id||'/'||bike_id||' '||status||' '||version, 'xmin '||xmin from bike where version = 8"
q "select '  승인      ', 'R'||approval_id||' '||user_id, 'xmin '||xmin from rental_approval"
q "select '  멱등 기록 ', idem_key||' → R'||approval_id, 'xmin '||xmin from idempotency_record"
q "select '  알릴 일   ', kind||' '||request_id, 'xmin '||xmin from outbox"
sleep 1.8
echo "[5] 1.8초 뒤. 알림이 나간 다음의 통계와 지도"
q "select '  통계      ', tenant_id||' 지역 확보 '||held||'건', 'xmin '||xmin from rental_stats"
curl -s -H "$AUTH" $U/map; echo
echo "[6] 결과 조회"; curl -s -H "$AUTH" "$U/rental-approvals?key=k1"; echo
echo "[7] 서버가 남긴 기록"; grep -v 준비됨 /tmp/trace.log
