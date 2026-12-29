# 서버 두 대에 U1과 U2가 같은 자전거를 동시에 눌러요. 자전거 40대로 40판을 해요. 먼저 ./box up pg
. ./capstone.sh; trap cap_down EXIT; cap_build; cap_db; A=$(free_port); B=$(free_port); L=$(free_port); lock_up "$L" "http://127.0.0.1:$A"; app_up "$A" "$L"; app_up "$B" "$L"
cap_sql "INSERT INTO bikes(tenant_id, bike_id) SELECT 'A', 'L' || g FROM generate_series(1, 40) g"
ask() { curl -s -o /dev/null -w "$3 %{http_code}\n" -X POST "http://127.0.0.1:$1/v1/ride-intents" -H "Authorization: Bearer lab-a-$2" -H "Idempotency-Key: $2-$3" -H 'Content-Type: application/json' -d "{\"bike_id\":\"$3\"}"; }
for i in $(seq 40); do ask "$A" u1 "L$i" & ask "$B" u2 "L$i" & wait $(jobs -p | tail -2); done | sort > .runtime/b03.txt
echo "202 $(grep -c 202 .runtime/b03.txt)건, 409 $(grep -c 409 .runtime/b03.txt)건"
echo "202와 409가 하나씩인 판: $(awk '{r[$1] = r[$1] $2} END {for (k in r) if (r[k] == "202409" || r[k] == "409202") n++; print n}' .runtime/b03.txt) / 40"
echo "이긴 사람: $(cap_sql "SELECT string_agg(user_id || ' ' || n || '판', ', ' ORDER BY user_id) FROM (SELECT user_id, count(*) n FROM rides GROUP BY user_id) t")"
echo "자전거마다 끝나지 않은 대여가 둘 이상: $(cap_sql "SELECT count(*) FROM (SELECT 1 FROM rides WHERE state NOT IN ('RETURNED','CANCELLED') GROUP BY tenant_id, bike_id HAVING count(*) > 1) t")대"
