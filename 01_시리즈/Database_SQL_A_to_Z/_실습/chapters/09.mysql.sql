-- 09장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql 09   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

-- [09-01] 공통
SELECT rental_id, fee_krw
FROM rental
WHERE tenant_id = 'A'
  AND fee_krw > (SELECT AVG(fee_krw) FROM rental WHERE tenant_id = 'A')
ORDER BY rental_id;

-- [09-02] 공통 (오류 예상)
SELECT (SELECT station_id FROM station WHERE tenant_id = 'A') AS one_station;

-- [09-03] 공통
SELECT s.station_id, s.name_ko,
       (SELECT MAX(r.started_utc)
        FROM rental AS r
        WHERE r.tenant_id = s.tenant_id
          AND r.station_id = s.station_id) AS last_started_utc
FROM station AS s
WHERE s.tenant_id = 'A'
ORDER BY s.station_id;

-- [09-04] 공통
SELECT r.rental_id, r.fee_krw
FROM rental AS r
WHERE r.tenant_id = 'A'
  AND EXISTS (
      SELECT 1
      FROM payment_attempt AS p
      WHERE p.tenant_id = r.tenant_id
        AND p.rental_id = r.rental_id
        AND p.pay_state = 'CAPTURED'
  )
ORDER BY r.rental_id;

-- [09-05] 공통
SELECT s.station_id, s.name_ko,
       CASE WHEN NOT EXISTS (
                SELECT 1 FROM rental AS r
                WHERE r.tenant_id = s.tenant_id AND r.station_id = s.station_id
            ) THEN '이력 없음'
            WHEN EXISTS (
                SELECT 1 FROM rental AS r
                WHERE r.tenant_id = s.tenant_id AND r.station_id = s.station_id
                  AND r.ride_state = 'OPEN'
            ) THEN '이용 중 있음'
            ELSE '그날 반납 실적만 없음'
       END AS reason
FROM station AS s
WHERE s.tenant_id = 'A'
  AND NOT EXISTS (
      SELECT 1 FROM rental AS r
      WHERE r.tenant_id = s.tenant_id AND r.station_id = s.station_id
        AND r.ride_state = 'CLOSED'
        AND r.started_utc >= '2026-05-17 15:00:00'
        AND r.started_utc <  '2026-05-18 15:00:00'
  )
ORDER BY s.station_id;

-- [09-06] 공통
SELECT 'UNION ALL' AS op, COUNT(*) AS row_count FROM (
    SELECT rider_id FROM rental WHERE tenant_id = 'A' AND station_id = 'S1'
    UNION ALL
    SELECT rider_id FROM rental WHERE tenant_id = 'A' AND station_id = 'S2') AS x
UNION ALL
SELECT 'UNION', COUNT(*) FROM (
    SELECT rider_id FROM rental WHERE tenant_id = 'A' AND station_id = 'S1'
    UNION
    SELECT rider_id FROM rental WHERE tenant_id = 'A' AND station_id = 'S2') AS x
UNION ALL
SELECT 'INTERSECT', COUNT(*) FROM (
    SELECT rider_id FROM rental WHERE tenant_id = 'A' AND station_id = 'S1'
    INTERSECT
    SELECT rider_id FROM rental WHERE tenant_id = 'A' AND station_id = 'S2') AS x
UNION ALL
SELECT 'EXCEPT', COUNT(*) FROM (
    SELECT rider_id FROM rental WHERE tenant_id = 'A' AND station_id = 'S1'
    EXCEPT
    SELECT rider_id FROM rental WHERE tenant_id = 'A' AND station_id = 'S2') AS x;

-- [09-07] 공통
WITH target AS (              -- 한 줄 = 대상 대여 한 건
    SELECT tenant_id, rental_id, station_id, rider_id, fee_krw
    FROM rental
    WHERE tenant_id = 'A'
      AND ride_state = 'CLOSED'
      AND started_utc >= '2026-05-17 15:00:00'
      AND started_utc <  '2026-05-18 15:00:00'
),
paid AS (                     -- 한 줄 = 결제가 성공한 대상 대여 한 건
    SELECT p.tenant_id, p.rental_id, SUM(p.amount_krw) AS paid_krw
    FROM payment_attempt AS p
    JOIN target AS t
      ON t.tenant_id = p.tenant_id AND t.rental_id = p.rental_id
    WHERE p.pay_state = 'CAPTURED'
    GROUP BY p.tenant_id, p.rental_id
)
SELECT s.station_id, s.name_ko,
       COUNT(t.rental_id) AS ride_count,
       COUNT(DISTINCT t.rider_id) AS rider_count,
       COALESCE(SUM(t.fee_krw), 0) AS billed_krw,
       COALESCE(SUM(p.paid_krw), 0) AS paid_krw,
       COALESCE(SUM(t.fee_krw), 0)
         - COALESCE(SUM(p.paid_krw), 0) AS due_krw
FROM station AS s
LEFT JOIN target AS t
  ON t.tenant_id = s.tenant_id AND t.station_id = s.station_id
LEFT JOIN paid AS p
  ON p.tenant_id = t.tenant_id AND p.rental_id = t.rental_id
WHERE s.tenant_id = 'A'
GROUP BY s.tenant_id, s.station_id, s.name_ko
ORDER BY s.station_id;

-- [09-08] 공통
WITH by_join AS (
    SELECT s.station_id, COALESCE(SUM(r.fee_krw), 0) AS billed_krw
    FROM station AS s
    LEFT JOIN rental AS r
      ON r.tenant_id = s.tenant_id AND r.station_id = s.station_id
     AND r.ride_state = 'CLOSED'
     AND r.started_utc >= '2026-05-17 15:00:00' AND r.started_utc < '2026-05-18 15:00:00'
    WHERE s.tenant_id = 'A'
    GROUP BY s.station_id
),
by_subquery AS (
    SELECT s.station_id,
           COALESCE((SELECT SUM(r.fee_krw) FROM rental AS r
                     WHERE r.tenant_id = s.tenant_id AND r.station_id = s.station_id
                       AND r.ride_state = 'CLOSED'
                       AND r.started_utc >= '2026-05-17 15:00:00'
                       AND r.started_utc <  '2026-05-18 15:00:00'), 0) AS billed_krw
    FROM station AS s
    WHERE s.tenant_id = 'A'
),
only_join AS (SELECT * FROM by_join EXCEPT SELECT * FROM by_subquery),
only_sub  AS (SELECT * FROM by_subquery EXCEPT SELECT * FROM by_join)
SELECT (SELECT COUNT(*) FROM only_join) AS only_in_join,
       (SELECT COUNT(*) FROM only_sub)  AS only_in_subquery;

-- [09-09] 공통
WITH RECURSIVE day_list (day_no) AS (
    SELECT 1                           -- 시작 줄
    UNION ALL
    SELECT day_no + 1 FROM day_list    -- 앞의 결과로 다음 줄을 만듦
    WHERE day_no < 5                   -- 멈추는 조건
)
SELECT day_no FROM day_list ORDER BY day_no;

-- [09-10] 공통
CREATE TABLE zone (
    zone_id   VARCHAR(8) NOT NULL PRIMARY KEY,
    parent_id VARCHAR(8),
    name_ko   VARCHAR(20) NOT NULL
);
INSERT INTO zone (zone_id, parent_id, name_ko) VALUES
    ('Z0', NULL, '가람시'), ('Z1', 'Z0', '동부'),
    ('Z2', 'Z0', '서부'),   ('Z3', 'Z1', '역 앞');

WITH RECURSIVE tree (zone_id, name_ko, depth) AS (
    SELECT zone_id, name_ko, 1 FROM zone WHERE zone_id = 'Z0'
    UNION ALL
    SELECT z.zone_id, z.name_ko, t.depth + 1
    FROM zone AS z JOIN tree AS t ON z.parent_id = t.zone_id
)
SELECT zone_id, name_ko, depth FROM tree ORDER BY depth, zone_id;

-- [09-11] MySQL (오류 예상)
WITH RECURSIVE no_end (n) AS (
    SELECT 1 UNION ALL SELECT n + 1 FROM no_end
)
SELECT COUNT(*) FROM no_end;

-- [09-12] 공통
SELECT COUNT(*) AS found
FROM rental
WHERE tenant_id = 'A'
  AND rental_id IN (SELECT rental_id FROM station);

-- [09-13] 공통 (오류 예상)
SELECT COUNT(*) AS found
FROM rental AS r
WHERE r.tenant_id = 'A'
  AND r.rental_id IN (SELECT s.rental_id FROM station AS s);

-- [09-14] 공통
BEGIN;
INSERT INTO payment_attempt
    (tenant_id, attempt_id, rental_id, pay_state, amount_krw)
VALUES ('A', 'P06', 'R03', 'FAILED', 1000), ('A', 'P07', 'R05', 'FAILED', 100);
SELECT r.rental_id
FROM rental AS r
WHERE r.tenant_id = 'A'
  AND EXISTS (
      SELECT 1 FROM payment_attempt AS p
      WHERE p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
        AND p.pay_state = 'FAILED')
  AND NOT EXISTS (
      SELECT 1 FROM payment_attempt AS p
      WHERE p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
        AND p.pay_state = 'CAPTURED')
ORDER BY r.rental_id;
ROLLBACK;

-- [09-15] 공통
WITH RECURSIVE up (zone_id, name_ko, parent_id, step) AS (
    SELECT zone_id, name_ko, parent_id, 1 FROM zone WHERE zone_id = 'Z3'
    UNION ALL
    SELECT z.zone_id, z.name_ko, z.parent_id, u.step + 1
    FROM zone AS z JOIN up AS u ON z.zone_id = u.parent_id
    WHERE u.step < 20
)
SELECT step, zone_id, name_ko FROM up ORDER BY step;
