-- 반납 한 건이 지나간 자리를 시간 순서로 모아요.   psql -v tenant=A -v ride=R1 -f trace.sql
-- #region trace
-- #region steps
WITH r AS (
  SELECT * FROM rental.ride WHERE tenant_id = :'tenant' AND ride_id = :'ride'
), steps(at, who, did) AS (
  SELECT rented_at, '대여', '승인 ' || ride_id || ', ' || bike_id FROM r
  UNION ALL SELECT returned_at, '대여',
      '반납 ' || event_id || ', 버전 ' || bike_version FROM r
  UNION ALL SELECT o.sent_at, '릴레이', o.event_id || ' → ' || o.sent_to
    FROM rental.outbox o, r WHERE o.event_id = r.event_id
      OR o.record_key = r.tenant_id || ':' || r.bike_id
         AND o.event_id = r.bike_id || '-v' || r.bike_version
  UNION ALL SELECT p.paid_at, '보상',
      p.points || '점, 규칙 ' || p.rule_version || '판'
    FROM rewards.payout p JOIN r USING (tenant_id, ride_id)
  -- 통계, 알림, 지도, 충돌, 격리 장부도 같은 모양으로 이어져요
-- #endregion
  UNION ALL SELECT c.at, '통계', c.day || ' 반납으로 셈'
    FROM stats.counted c JOIN r USING (tenant_id, ride_id)
  UNION ALL SELECT m.at, '알림', CASE m.state WHEN 'SENT' THEN '문자 보냄' ELSE m.state END
    FROM notify.message m JOIN r USING (tenant_id, ride_id)
  UNION ALL SELECT a.at, '지도', '버전 ' || a.version || CASE WHEN a.taken THEN '로 바꿈' ELSE '은 옛것이라 버림' END
    FROM maps.arrival a, r WHERE a.tenant_id = r.tenant_id AND a.bike_id = r.bike_id AND a.version = r.bike_version
  UNION ALL SELECT x.at, '보상', x.event_id || ' 보관: ' || x.reason
    FROM rewards.conflict x JOIN r USING (tenant_id, ride_id)
  UNION ALL SELECT q.at, '격리 창구', '장부 ' || q.ticket || '번: ' || q.reason
    FROM rewards.quarantine q, r WHERE q.record_key = r.tenant_id || ':' || r.ride_id
  UNION ALL SELECT l.at, '격리 창구', l.who || ': ' || l.did
    FROM rewards.quarantine_log l JOIN rewards.quarantine q USING (ticket), r
    WHERE q.record_key = r.tenant_id || ':' || r.ride_id
)
SELECT to_char(extract(epoch FROM at - (SELECT returned_at FROM r)), 'FM999990.000'), who, did
FROM steps WHERE at IS NOT NULL ORDER BY at;
-- #endregion
