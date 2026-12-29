# 통계를 새 판으로 다시 만들어요. 지급과 알림은 그대로여야 해요. 먼저 ./box up pg kafka
. ./capstone.sh; trap cap_down EXIT; cap_build; cap_db; A=$(free_port); L=$(free_port); B=$(free_port); lock_up $L http://127.0.0.1:$A
export EVENTS=kafka KAFKA; k_fresh; app_up $A $L
now() { echo "  지급 $(cap_sql "SELECT count(*) FROM grants")건, $(curl -s "http://127.0.0.1:$L/notices"), 통계 v1 합 $(cap_sql "SELECT coalesce(sum(returns),0) FROM daily_returns WHERE version='v1'"), v2 합 $(cap_sql "SELECT coalesce(sum(returns),0) FROM daily_returns WHERE version='v2'")"; }
made() { cap_sql "WITH r AS (INSERT INTO rides(tenant_id, bike_id, user_id, state, held_version, returned_at)
    SELECT CASE WHEN g % 3 = 0 THEN 'B' ELSE 'A' END, 'B17', 'U1', 'RETURNED', 8, timestamptz '2026-12-20 23:30+09' + g * interval '20 minutes' FROM generate_series($1, $2) g RETURNING *)
  INSERT INTO outbox(tenant_id, type, ride_id, payload) SELECT tenant_id, 'ride.returned', id, jsonb_build_object('schema', 1, 'ride_id', 'R' || id, 'user_id', user_id, 'bike_id', bike_id, 'held_version', held_version, 'returned_at', returned_at) FROM r"; }
echo "[사흘 치 반납 200건]"; made 1 200; until_sql 200 "SELECT count(*) FROM notices"; until_sql 200 "SELECT count(*) FROM grants"; until_sql 200 "SELECT sum(returns) FROM daily_returns WHERE version='v1'"; now
echo "[서버 한 대를 통계 v2만 맡게 켜고, 그 사이에도 반납 40건]"
made 201 240; ROLES=stats STATS_VERSION=v2 app_up $B $L; until_sql 240 "SELECT sum(returns) FROM daily_returns WHERE version='v2'"; until_sql 240 "SELECT count(*) FROM notices"; now
echo "[날마다 견주기: 지역 | 날짜 | v1 | v2 | 원본]"
cap_sql "SELECT '  ' || tenant_id, day, v1.returns, v2.returns, o.n FROM (SELECT * FROM daily_returns WHERE version='v1') v1 FULL JOIN (SELECT * FROM daily_returns WHERE version='v2') v2 USING (tenant_id, day)
  FULL JOIN (SELECT tenant_id, (returned_at AT TIME ZONE 'Asia/Seoul')::date AS day, count(*) n FROM rides WHERE state='RETURNED' GROUP BY 1, 2) o USING (tenant_id, day) ORDER BY 1, 2 LIMIT 4"
bad=$(cap_sql "SELECT count(*) FROM (SELECT tenant_id, day, returns FROM daily_returns WHERE version='v2') v FULL JOIN (SELECT tenant_id, (returned_at AT TIME ZONE 'Asia/Seoul')::date AS day, count(*) n FROM rides WHERE state='RETURNED' GROUP BY 1, 2) o USING (tenant_id, day) WHERE returns IS DISTINCT FROM n")
echo "  원본과 다른 날 ${bad}개"; cap_sql "UPDATE read_model SET version='v2' WHERE name='daily_returns'"; echo "  화면이 보는 판: $(cap_sql "SELECT version FROM read_model")"
echo "[잘못된 방법: 알림까지 처음부터 다시]"
kill $APP_PID; for p in $CAP_PIDS; do ps -o args= -p $p | grep -q modutta.jar && kill $p; done; sleep 1.5
cap_sql "DELETE FROM notices"; k_cmd consumer-groups --group notice --topic ride-events --reset-offsets --to-earliest --execute > /dev/null
ROLES=notice app_up $A $L; until_sql 240 "SELECT count(*) FROM notices"; now
