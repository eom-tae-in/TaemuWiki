-- 앱의 코드를 쓰지 않고, 세 기록이 서로 맞는지 물어요. 모두 0이어야 해요.
SELECT '한 버전에 승인이 둘 이상' AS what, COUNT(*) AS n FROM (
  SELECT 1 FROM approval GROUP BY tenant_id, bike_id, held_version HAVING COUNT(*) > 1) x
UNION ALL
SELECT '같은 요청에 승인이 둘 이상', COUNT(*) FROM (
  SELECT 1 FROM approval GROUP BY tenant_id, rider_id, idem_key HAVING COUNT(*) > 1) x
UNION ALL
-- #region both
SELECT '승인은 있는데 변경 기록이 없음', COUNT(*) FROM approval a
  LEFT JOIN outbox o ON o.tenant_id = a.tenant_id AND o.bike_id = a.bike_id
   AND o.version_no = a.held_version AND o.bike_state = 'HELD'
  WHERE o.id IS NULL
UNION ALL
SELECT '빌려 간 변경은 있는데 승인이 없음', COUNT(*) FROM outbox o
  LEFT JOIN approval a ON a.tenant_id = o.tenant_id AND a.bike_id = o.bike_id
   AND a.held_version = o.version_no
  WHERE o.bike_state = 'HELD' AND a.approval_id IS NULL
-- #endregion
UNION ALL
SELECT '지금 버전이 마지막 변경과 다름', COUNT(*) FROM bike b
  JOIN (SELECT tenant_id, bike_id, MAX(version_no) v, MIN(version_no) f, COUNT(*) c
        FROM outbox GROUP BY tenant_id, bike_id) o USING (tenant_id, bike_id)
  WHERE o.v <> b.version_no OR o.c <> o.v - o.f + 1
UNION ALL
SELECT '다른 지역 사람의 승인', COUNT(*) FROM approval a
  LEFT JOIN rider r ON r.tenant_id = a.tenant_id AND r.rider_id = a.rider_id
  WHERE r.rider_id IS NULL;
