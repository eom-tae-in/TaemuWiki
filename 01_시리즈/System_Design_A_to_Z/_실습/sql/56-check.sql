-- 업무 규칙마다 어긋난 건수를 세요. 읽기만 하고, 모두 0이어야 해요. 기다리는 일은 따로 보여 줘요
-- #region check
SELECT rule || '  ' || name || ': ' || n || CASE WHEN n > 0 THEN '   <- 어긋남' ELSE '' END FROM (
  -- I1. 자전거가 가리키는 주인과, 끝나지 않은 대여가 서로 맞나
  SELECT 'I1' AS rule, '주인과 대여가 다른 자전거' AS name, count(*) AS n FROM bikes b
    FULL JOIN (SELECT * FROM rides WHERE state NOT IN ('RETURNED', 'CANCELLED')) r
      ON r.id = b.held_by AND (r.tenant_id, r.bike_id) = (b.tenant_id, b.bike_id)
   WHERE b.held_by IS DISTINCT FROM r.id
  UNION ALL  -- I2. 키마다 결정이 있고, 대여마다 키가 하나인가
  SELECT 'I2', '결정이 없거나 둘인 요청', (SELECT count(*) FROM ride_intents WHERE outcome IS NULL)
       + (SELECT count(*) FROM (SELECT ride_id FROM ride_intents WHERE ride_id IS NOT NULL
                                 GROUP BY 1 HAVING count(*) > 1) d)
  UNION ALL  -- I3. 장치의 확인 없이 "이용 중"이 된 대여
  SELECT 'I3', '확인 없이 열렸다고 한 대여', count(*) FROM rides r
   WHERE state IN ('ACTIVE', 'RETURN_PENDING', 'RETURNED') AND NOT EXISTS
         (SELECT FROM lock_commands c WHERE c.ride_id = r.id AND c.status = 'CONFIRMED')
  UNION ALL  -- I4. 원본의 버전을 거치지 않은 확보
  SELECT 'I4', '배정 버전보다 앞선 대여', count(*) FROM rides r JOIN bikes b USING (tenant_id, bike_id)
   WHERE r.held_version > b.version
  UNION ALL  -- I5. 지급이 끝난 반납과 원장, 원장과 잔액이 맞나
  SELECT 'I5', '지급 원장과 다른 반납이나 잔액', (SELECT count(*) FROM grants g
       LEFT JOIN rides r ON r.id = g.ride_id AND r.user_id = g.user_id
                        AND r.state = 'RETURNED'
      WHERE r.id IS NULL OR (g.reason, g.points) <> ('RETURN', 200))
     + (SELECT count(*) FROM (SELECT tenant_id, ride_id FROM grants
                               GROUP BY 1, 2 HAVING count(*) > 1) d)
     + (SELECT count(*) FROM balances b WHERE points <> 1000 +       -- 시작 1,000점
          (SELECT coalesce(sum(points), 0) FROM grants g
            WHERE (g.tenant_id, g.user_id) = (b.tenant_id, b.user_id)))
  UNION ALL  -- I6. 지역이 다른 것끼리 이어졌나
  SELECT 'I6', '지역이 섞인 기록', (SELECT count(*) FROM grants g JOIN rides r ON r.id = g.ride_id
      WHERE r.tenant_id <> g.tenant_id) + (SELECT count(*) FROM outbox o JOIN rides r ON r.id = o.ride_id
      WHERE r.tenant_id <> o.tenant_id)
  UNION ALL  -- I7. 반납했는데 알릴 사건도, 지급도 없는 대여
  SELECT 'I7', '이어 줄 근거가 사라진 반납', count(*) FROM rides r WHERE state = 'RETURNED'
     AND NOT EXISTS (SELECT FROM outbox o WHERE o.ride_id = r.id)
     AND NOT EXISTS (SELECT FROM grants g WHERE g.ride_id = r.id)
) t ORDER BY rule;
-- #endregion
-- #region copies
SELECT '사본  원본과 다른 하루 반납 수: ' || count(*) FROM (
  SELECT tenant_id, day, returns
    FROM daily_returns JOIN read_model USING (version)) s            -- 통계가 센 것
  FULL JOIN (
  SELECT tenant_id, (returned_at AT TIME ZONE 'Asia/Seoul')::date AS day,
         count(*) AS n FROM rides WHERE state = 'RETURNED' GROUP BY 1, 2) o
  USING (tenant_id, day)                                             -- 원본에서 센 것
 WHERE returns IS DISTINCT FROM n
   AND EXISTS (SELECT FROM daily_returns);                           -- V3에서만 견줘요
-- #endregion
-- #region waiting
SELECT '기다리는 일  ' || string_agg(name || ' ' || n, ', ' ORDER BY ord) FROM (
  SELECT 1 AS ord, '확인 대기' AS name, count(*) AS n FROM rides WHERE state IN ('HELD', 'UNKNOWN')
  UNION ALL SELECT 2, '사람이 볼 것', count(*) FROM rides WHERE state = 'REVIEW'
  UNION ALL SELECT 3, '명령', count(*) FROM lock_commands WHERE status = 'PENDING'
  UNION ALL SELECT 4, '사건', count(*) FROM outbox WHERE done_at IS NULL
  UNION ALL SELECT 5, '지급', count(*) FROM rides r WHERE state = 'RETURNED'
              AND NOT EXISTS (SELECT FROM grants g WHERE g.ride_id = r.id)
  UNION ALL SELECT 6, '충돌', count(*) FROM conflicts) t;
-- #endregion
