-- 끝난 대여마다 보상이 지나간 자리를 세요. 어디서 0이 되는지가 조사할 곳이에요
SELECT r.tenant_id, r.ride_id,
       COUNT(o.event_id) AS written,
       COALESCE(SUM(o.sent), 0) AS marked_sent,
       (SELECT COUNT(*) FROM reward_grant g
         WHERE g.tenant_id = r.tenant_id AND g.ride_id = r.ride_id) AS granted
FROM ride r
LEFT JOIN ride_outbox o
  ON o.tenant_id = r.tenant_id AND o.body->>'$.rideId' = r.ride_id
WHERE r.returned_at IS NOT NULL
GROUP BY r.tenant_id, r.ride_id
HAVING granted <> 1
ORDER BY r.tenant_id, r.ride_id
