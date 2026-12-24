-- 끝난 대여마다 원장을 다시 세요. 요금 코드를 부르지 않고 시각에서 바로 계산해요
SELECT r.tenant_id, r.ride_id,
       GREATEST(0, CEIL((r.returned_at - r.started_at - 3600) / 600)) AS due,
       COUNT(c.block_no) AS charges,
       COUNT(DISTINCT c.block_no) AS blocks_charged,
       (SELECT COUNT(*) FROM fee_correction k
         WHERE k.tenant_id = r.tenant_id
           AND k.ride_id = r.ride_id) AS corrections
FROM ride r
LEFT JOIN fee_charge c
  ON c.tenant_id = r.tenant_id AND c.ride_id = r.ride_id
WHERE r.returned_at IS NOT NULL
GROUP BY r.tenant_id, r.ride_id, r.started_at, r.returned_at
HAVING charges <> blocks_charged            -- 같은 구간을 두 번 적음
    OR charges - corrections <> due         -- 더 받았거나 덜 받음
ORDER BY r.tenant_id, r.ride_id
