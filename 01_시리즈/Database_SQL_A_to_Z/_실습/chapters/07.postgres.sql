-- 07장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 07   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

-- [07-01] 공통
CREATE VIEW may18_a AS
SELECT tenant_id, rental_id, station_id, rider_id, started_utc, fee_krw
FROM rental
WHERE tenant_id = 'A'
  AND ride_state = 'CLOSED'
  AND started_utc >= '2026-05-17 15:00:00'
  AND started_utc <  '2026-05-18 15:00:00';

SELECT COUNT(*)                 AS ride_count,
       COUNT(DISTINCT rider_id) AS rider_count,
       SUM(fee_krw)             AS billed_krw,
       MIN(fee_krw)             AS min_fee,
       MAX(fee_krw)             AS max_fee
FROM may18_a;

-- [07-02] 공통
SELECT station_id,
       COUNT(*)                 AS ride_count,
       COUNT(DISTINCT rider_id) AS rider_count,
       SUM(fee_krw)             AS billed_krw
FROM may18_a
GROUP BY station_id
ORDER BY station_id;

-- [07-03] 공통 (오류 예상)
SELECT station_id, rider_id, COUNT(*) AS ride_count
FROM may18_a
GROUP BY station_id;

-- [07-04] 공통
SELECT station_id, COUNT(*) AS paid_ride_count, SUM(fee_krw) AS billed_krw
FROM may18_a
WHERE fee_krw > 0
GROUP BY station_id
HAVING SUM(fee_krw) >= 1000
ORDER BY station_id;

-- [07-05] 공통
SELECT station_id,
       COUNT(*) AS ride_count,
       COUNT(CASE WHEN fee_krw > 0 THEN 1 END) AS paid_count,
       COUNT(CASE WHEN fee_krw = 0 THEN 1 END) AS free_count,
       SUM(CASE WHEN fee_krw > 0 THEN fee_krw ELSE 0 END) AS paid_fee
FROM may18_a
GROUP BY station_id
ORDER BY station_id;

-- [07-06] 공통
SELECT ROUND(100.0 * COUNT(CASE WHEN fee_krw > 0 THEN 1 END)
             / NULLIF(COUNT(*), 0), 1) AS paid_ride_pct,
       ROUND(100.0 * COUNT(DISTINCT CASE WHEN fee_krw > 0 THEN rider_id END)
             / NULLIF(COUNT(DISTINCT rider_id), 0), 1) AS paid_rider_pct
FROM may18_a;

-- [07-07] 공통
SELECT CASE WHEN GROUPING(station_id) = 1 THEN '지역 전체'
            ELSE station_id END AS scope,
       COUNT(*)                 AS ride_count,
       COUNT(DISTINCT rider_id) AS rider_count,
       SUM(fee_krw)             AS billed_krw
FROM may18_a
GROUP BY ROLLUP (station_id)
ORDER BY GROUPING(station_id), station_id;

-- [07-08] 공통
SELECT m.station_id,
       COUNT(*)                    AS line_count,
       COUNT(DISTINCT m.rental_id) AS ride_count,
       SUM(m.fee_krw)              AS wrong_billed
FROM may18_a AS m
LEFT JOIN payment_attempt AS p
  ON p.tenant_id = m.tenant_id
 AND p.rental_id = m.rental_id
 AND p.pay_state = 'CAPTURED'
GROUP BY m.station_id
ORDER BY m.station_id;

-- [07-09] 공통
SELECT rider_id, COUNT(*) AS ride_count, SUM(fee_krw) AS billed_krw
FROM rental
WHERE tenant_id = 'A'
GROUP BY rider_id
HAVING COUNT(*) >= 2
ORDER BY rider_id;

-- [07-10] 공통
SELECT ROUND(100.0 * COUNT(CASE WHEN pay_state = 'CAPTURED' THEN 1 END) / NULLIF(COUNT(*), 0), 1) AS attempt_pct,
       ROUND(100.0 * COUNT(DISTINCT CASE WHEN pay_state = 'CAPTURED' THEN rental_id END)
             / NULLIF(COUNT(DISTINCT rental_id), 0), 1) AS rental_pct
FROM payment_attempt
WHERE tenant_id = 'A';
