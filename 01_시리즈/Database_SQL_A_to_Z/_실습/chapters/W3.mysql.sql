-- W3장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql W3   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

USE dbdrill;
-- [W3-25] 공통 (연습 DB)
BEGIN;
SELECT rental_id, started_utc
FROM rental
WHERE tenant_id = 'A'
  AND (started_utc, rental_id) < ('2026-05-18 00:00:00', 'R04')
ORDER BY started_utc DESC, rental_id DESC
LIMIT 4;
ROLLBACK;

-- [W3-25x] 공통 (연습 DB)
BEGIN;
SELECT rental_id, started_utc
FROM rental
WHERE tenant_id = 'A'
  AND started_utc < '2026-05-18 00:00:00'
ORDER BY started_utc DESC, rental_id DESC
LIMIT 4;
ROLLBACK;

-- [W3-26] 공통 (연습 DB)
BEGIN;
WITH per_ride AS (
    SELECT CAST(r.started_utc + INTERVAL '9' HOUR AS DATE) AS kst_date,
           r.rental_id, r.fee_krw,
           COUNT(p.attempt_id) AS tries,
           COALESCE(SUM(CASE WHEN p.pay_state = 'CAPTURED'
                             THEN p.amount_krw END), 0) AS paid_krw
    FROM rental r
    LEFT JOIN payment_attempt p
      ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
    WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED' AND r.fee_krw > 0
    GROUP BY r.tenant_id, r.rental_id, r.started_utc, r.fee_krw
)
SELECT kst_date,
       COUNT(*)                                      AS charged,
       COUNT(CASE WHEN tries > 0 THEN 1 END)         AS tried,
       COUNT(CASE WHEN paid_krw > 0 THEN 1 END)      AS paid_some,
       COUNT(CASE WHEN paid_krw >= fee_krw THEN 1 END) AS paid_all
FROM per_ride
GROUP BY kst_date
ORDER BY kst_date;
ROLLBACK;

-- [W3-26x] 공통 (연습 DB)
BEGIN;
SELECT CAST(r.started_utc + INTERVAL '9' HOUR AS DATE) AS kst_date,
       COUNT(*) AS charged, COUNT(p.attempt_id) AS tried,
       COUNT(CASE WHEN p.pay_state = 'CAPTURED' THEN 1 END) AS paid_some
FROM rental r
LEFT JOIN payment_attempt p
  ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED' AND r.fee_krw > 0
GROUP BY CAST(r.started_utc + INTERVAL '9' HOUR AS DATE)
ORDER BY kst_date;
ROLLBACK;

-- [W3-27] 공통 (연습 DB)
BEGIN;
SELECT station_id, kst_date,
       SUM(saved_n) AS saved_count, SUM(real_n) AS real_count,
       SUM(saved_won) AS saved_krw, SUM(real_won) AS real_krw
FROM (
    SELECT station_id, kst_date, ride_count AS saved_n, 0 AS real_n,
           billed_krw AS saved_won, 0 AS real_won
    FROM daily_station_total
    WHERE tenant_id = 'A' AND kst_date BETWEEN '2026-05-17' AND '2026-05-19'
    UNION ALL
    SELECT station_id, CAST(started_utc + INTERVAL '9' HOUR AS DATE),
           0, 1, 0, fee_krw
    FROM rental
    WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
      AND started_utc >= '2026-05-16 15:00:00'
      AND started_utc <  '2026-05-19 15:00:00'
) both_sides
GROUP BY station_id, kst_date
HAVING SUM(saved_n) <> SUM(real_n) OR SUM(saved_won) <> SUM(real_won)
ORDER BY kst_date, station_id;
ROLLBACK;

-- [W3-27x] 공통 (연습 DB)
BEGIN;
SELECT d.station_id, d.kst_date, d.billed_krw AS saved_krw,
       SUM(r.fee_krw) AS real_krw
FROM daily_station_total d
JOIN rental r
  ON r.tenant_id = d.tenant_id AND r.station_id = d.station_id
 AND r.ride_state = 'CLOSED'
 AND CAST(r.started_utc + INTERVAL '9' HOUR AS DATE) = d.kst_date
WHERE d.tenant_id = 'A' AND d.kst_date BETWEEN '2026-05-17' AND '2026-05-19'
GROUP BY d.station_id, d.kst_date, d.billed_krw
HAVING d.billed_krw <> SUM(r.fee_krw)
ORDER BY d.kst_date, d.station_id;
ROLLBACK;

-- [W3-28] 공통 (연습 DB)
BEGIN;
SELECT s.station_id, t.rental_id, t.started_utc
FROM station s
JOIN LATERAL (
    SELECT r.rental_id, r.started_utc
    FROM rental r
    WHERE r.tenant_id = s.tenant_id AND r.station_id = s.station_id
    ORDER BY r.started_utc DESC, r.rental_id DESC
    LIMIT 2
) t ON TRUE
WHERE s.tenant_id = 'A'
ORDER BY s.station_id, t.started_utc DESC, t.rental_id DESC;
ROLLBACK;

-- [W3-28b] 공통 (연습 DB)
BEGIN;
SELECT station_id, rental_id, started_utc
FROM (
    SELECT station_id, rental_id, started_utc,
           ROW_NUMBER() OVER (
               PARTITION BY station_id
               ORDER BY started_utc DESC, rental_id DESC) AS rn
    FROM rental WHERE tenant_id = 'A'
) x
WHERE rn <= 2
ORDER BY station_id, started_utc DESC, rental_id DESC;
ROLLBACK;

USE dbperf;
-- [W3-29a] 공통 (성능 DB)
SELECT COUNT(*) AS ride_count, SUM(fee_krw) AS billed_krw
FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-01-31 15:00:00'
  AND started_utc <  '2026-02-28 15:00:00';

-- [W3-29b] MySQL (성능 DB) (변동)
CREATE INDEX idx_month
    ON rental (tenant_id, station_id, ride_state, started_utc, fee_krw);
ANALYZE TABLE rental;

EXPLAIN SELECT COUNT(*), SUM(fee_krw) FROM rental       -- 한 달
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-01-31 15:00:00'
  AND started_utc <  '2026-02-28 15:00:00';

EXPLAIN SELECT COUNT(*), SUM(fee_krw) FROM rental       -- 한 주
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-07 15:00:00'
  AND started_utc <  '2026-02-14 15:00:00';

-- [W3-29c] MySQL (성능 DB) (변동)
EXPLAIN ANALYZE SELECT COUNT(*), SUM(fee_krw) FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-01-31 15:00:00'
  AND started_utc <  '2026-02-28 15:00:00';

EXPLAIN ANALYZE SELECT COUNT(*), SUM(fee_krw)
FROM rental FORCE INDEX (idx_month)
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-01-31 15:00:00'
  AND started_utc <  '2026-02-28 15:00:00';

USE dbdrill;
-- [W3-30] 공통 (연습 DB)
BEGIN;
UPDATE wallet SET balance_krw = balance_krw - 700
WHERE tenant_id = 'A' AND rider_id = 'U1' AND balance_krw >= 700;
UPDATE wallet SET balance_krw = balance_krw - 700
WHERE tenant_id = 'A' AND rider_id = 'U1' AND balance_krw >= 700;
SELECT tenant_id, rider_id, balance_krw FROM wallet
WHERE rider_id = 'U1' ORDER BY tenant_id;
ROLLBACK;

-- [W3-31a] MySQL (연습 DB)
BEGIN;
INSERT INTO wallet_event (event_id, tenant_id, rider_id, amount_krw)
VALUES ('E07', 'A', 'U2', 300)
ON DUPLICATE KEY UPDATE event_id = wallet_event.event_id;
SET @is_new = ROW_COUNT();
UPDATE wallet SET balance_krw = balance_krw + 300
WHERE tenant_id = 'A' AND rider_id = 'U2' AND @is_new = 1;
INSERT INTO wallet_event (event_id, tenant_id, rider_id, amount_krw)
VALUES ('E07', 'A', 'U2', 300)
ON DUPLICATE KEY UPDATE event_id = wallet_event.event_id;
SET @is_new = ROW_COUNT();
UPDATE wallet SET balance_krw = balance_krw + 300
WHERE tenant_id = 'A' AND rider_id = 'U2' AND @is_new = 1;
SELECT rider_id, balance_krw FROM wallet WHERE tenant_id = 'A' ORDER BY rider_id;
ROLLBACK;

USE dbperf;
-- [W3-33a] MySQL (성능 DB)
CREATE INDEX idx_old ON rental (tenant_id, started_utc, rental_id);

DELETE FROM rental
WHERE tenant_id = 'A' AND started_utc < '2026-01-03 15:00:00'
ORDER BY started_utc, rental_id LIMIT 1000;
DELETE FROM rental
WHERE tenant_id = 'A' AND started_utc < '2026-01-03 15:00:00'
ORDER BY started_utc, rental_id LIMIT 1000;
DELETE FROM rental
WHERE tenant_id = 'A' AND started_utc < '2026-01-03 15:00:00'
ORDER BY started_utc, rental_id LIMIT 1000;
DELETE FROM rental
WHERE tenant_id = 'A' AND started_utc < '2026-01-03 15:00:00'
ORDER BY started_utc, rental_id LIMIT 1000;

USE dbdrill;
-- [W3-34x] 공통 (연습 DB)
BEGIN;
SELECT s.station_id, COUNT(*) AS ride_count,
       COUNT(DISTINCT r.rider_id) AS rider_count, SUM(r.fee_krw) AS billed_krw
FROM station s
LEFT JOIN rental r          ON r.station_id = s.station_id
LEFT JOIN payment_attempt p ON p.rental_id = r.rental_id
WHERE s.tenant_id = 'A' AND r.ride_state = 'CLOSED'
  AND CAST(r.started_utc AS DATE) = '2026-05-18'
GROUP BY s.station_id
ORDER BY s.station_id;
ROLLBACK;

-- [W3-34] 공통 (연습 DB)
BEGIN;
SELECT s.station_id, COUNT(r.rental_id) AS ride_count,
       COUNT(DISTINCT r.rider_id) AS rider_count,
       COALESCE(SUM(r.fee_krw), 0) AS billed_krw
FROM station s
LEFT JOIN rental r
  ON r.tenant_id = s.tenant_id AND r.station_id = s.station_id
 AND r.ride_state = 'CLOSED'
 AND r.started_utc >= '2026-05-17 15:00:00'
 AND r.started_utc <  '2026-05-18 15:00:00'
WHERE s.tenant_id = 'A'
GROUP BY s.station_id
ORDER BY s.station_id;
ROLLBACK;
