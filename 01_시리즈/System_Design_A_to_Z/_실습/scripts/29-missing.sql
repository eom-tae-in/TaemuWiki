-- 반납은 끝났는데 한참 지나도 보상이 없는 대여
SELECT r.tenant_id, 'R' || r.id AS ride, r.user_id,
       CASE WHEN o.done_at IS NULL THEN '아직 안 보냄'
            ELSE '보냈는데 지급 없음' END AS stuck_at
  FROM rides r
  JOIN outbox o ON o.ride_id = r.id AND o.type = 'ride.returned'
  LEFT JOIN grants g ON g.tenant_id = r.tenant_id
                    AND g.reason = 'RETURN' AND g.ride_id = r.id
 WHERE r.state = 'RETURNED' AND g.ride_id IS NULL
   AND r.returned_at < now() - interval '1 second';   -- 운영에서는 5분쯤
