-- W1장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres W1   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

\c dbdrill
-- [W1-01] 공통 (연습 DB)
BEGIN;
SELECT station_id, name_ko
FROM station
WHERE tenant_id = 'A'
ORDER BY station_id;
ROLLBACK;

-- [W1-01x] 공통 (연습 DB)
BEGIN;
SELECT station_id, name_ko FROM station ORDER BY station_id, tenant_id;
ROLLBACK;

-- [W1-01c] PostgreSQL (연습 DB)
BEGIN;
SELECT station_id, name_ko FROM station
WHERE tenant_id = 'A' ORDER BY name_ko COLLATE "ko-x-icu";
ROLLBACK;

-- [W1-02] 공통 (연습 DB)
BEGIN;
SELECT rental_id, station_id, fee_krw
FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
  AND fee_krw BETWEEN 500 AND 1000
ORDER BY fee_krw DESC, rental_id;
ROLLBACK;

-- [W1-02x] 공통 (연습 DB)
BEGIN;
SELECT rental_id, station_id, fee_krw
FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
  AND fee_krw > 500 AND fee_krw < 1000
ORDER BY fee_krw DESC, rental_id;
ROLLBACK;

-- [W1-03] 공통 (연습 DB)
BEGIN;
SELECT rental_id,
       CASE WHEN fee_krw IS NULL THEN '미정'
            WHEN fee_krw = 0     THEN '무료'
            ELSE '유료' END AS fee_kind
FROM rental
WHERE tenant_id = 'A'
ORDER BY rental_id;
ROLLBACK;

-- [W1-03x] 공통 (연습 DB)
BEGIN;
SELECT rental_id,
       CASE fee_krw WHEN NULL THEN '미정'
                    WHEN 0    THEN '무료'
                    ELSE '유료' END AS fee_kind
FROM rental
WHERE tenant_id = 'A'
ORDER BY rental_id;
ROLLBACK;

-- [W1-04] 공통 (연습 DB)
BEGIN;
SELECT rental_id, started_utc,
       started_utc + INTERVAL '9' HOUR AS started_kst
FROM rental
WHERE tenant_id = 'A'
  AND started_utc >= '2026-05-17 15:00:00'
  AND started_utc <  '2026-05-18 15:00:00'
ORDER BY started_utc, rental_id;
ROLLBACK;

-- [W1-04x] 공통 (연습 DB)
BEGIN;
SELECT rental_id, started_utc
FROM rental
WHERE tenant_id = 'A'
  AND started_utc BETWEEN '2026-05-17 15:00:00' AND '2026-05-18 15:00:00'
ORDER BY started_utc, rental_id;
ROLLBACK;

-- [W1-05] 공통 (연습 DB)
BEGIN;
SELECT DISTINCT tenant_id, rider_id
FROM rental
ORDER BY tenant_id, rider_id;
ROLLBACK;

-- [W1-05x] 공통 (연습 DB)
BEGIN;
SELECT DISTINCT rider_id FROM rental ORDER BY rider_id;
ROLLBACK;

-- [W1-06] 공통 (연습 DB)
BEGIN;
SELECT rental_id, started_utc
FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
  AND started_utc < '2026-05-18 09:00:00'
ORDER BY started_utc DESC, rental_id DESC
LIMIT 1;
ROLLBACK;

-- [W1-06x] 공통 (연습 DB)
BEGIN;
SELECT rental_id, started_utc
FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
  AND started_utc < '2026-05-18 09:00:00'
ORDER BY started_utc DESC
LIMIT 1;
ROLLBACK;

-- [W1-07] 공통 (연습 DB)
BEGIN;
SELECT station_id,
       COUNT(*)                   AS started_count,
       COUNT(fee_krw)             AS closed_count,
       COALESCE(SUM(fee_krw), 0)  AS billed_krw
FROM rental
WHERE tenant_id = 'A'
GROUP BY station_id
ORDER BY station_id;
ROLLBACK;

-- [W1-07x] 공통 (연습 DB)
BEGIN;
SELECT station_id, COUNT(*) AS started_count,
       COUNT(*) AS closed_count, SUM(fee_krw) AS billed_krw
FROM rental
WHERE tenant_id = 'A'
GROUP BY station_id
ORDER BY station_id;
ROLLBACK;

-- [W1-08] 공통 (연습 DB)
BEGIN;
SELECT rider_id, COUNT(*) AS ride_count, SUM(fee_krw) AS billed_krw
FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
GROUP BY rider_id
HAVING COUNT(*) >= 2
ORDER BY ride_count DESC, rider_id;
ROLLBACK;

-- [W1-08x] 공통 (연습 DB)
BEGIN;
SELECT rider_id, COUNT(*) AS ride_count, SUM(fee_krw) AS billed_krw
FROM rental
WHERE tenant_id = 'A'
GROUP BY rider_id
HAVING COUNT(*) >= 2
ORDER BY ride_count DESC, rider_id;
ROLLBACK;

-- [W1-09] 공통 (연습 DB)
BEGIN;
SELECT tenant_id,
       COUNT(*) AS try_count,
       SUM(CASE WHEN pay_state = 'CAPTURED' THEN 1 ELSE 0 END) AS ok_count,
       ROUND(100.0 * SUM(CASE WHEN pay_state = 'CAPTURED' THEN 1 ELSE 0 END)
             / COUNT(*), 1) AS ok_percent
FROM payment_attempt
GROUP BY tenant_id
ORDER BY tenant_id;
ROLLBACK;

-- [W1-09x] 공통 (연습 DB)
BEGIN;
SELECT tenant_id, COUNT(*) AS try_count,
       COUNT(pay_state = 'CAPTURED') AS ok_count
FROM payment_attempt
GROUP BY tenant_id
ORDER BY tenant_id;
ROLLBACK;

-- [W1-09y] PostgreSQL (연습 DB)
BEGIN;
SELECT tenant_id,
       SUM(CASE WHEN pay_state = 'CAPTURED' THEN 1 ELSE 0 END)
         / COUNT(*) * 100 AS ok_percent
FROM payment_attempt
GROUP BY tenant_id
ORDER BY tenant_id;
ROLLBACK;

-- [W1-10] 공통 (연습 DB)
BEGIN;
SELECT r.rental_id, s.name_ko
FROM rental r
JOIN station s
  ON s.tenant_id = r.tenant_id AND s.station_id = r.station_id
WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
ORDER BY r.rental_id;
ROLLBACK;

-- [W1-10x] 공통 (연습 DB)
BEGIN;
SELECT r.rental_id, s.tenant_id, s.name_ko
FROM rental r
JOIN station s ON s.station_id = r.station_id
WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
ORDER BY r.rental_id, s.tenant_id;
ROLLBACK;

-- [W1-11] 공통 (연습 DB)
BEGIN;
SELECT s.tenant_id, s.station_id, s.name_ko
FROM station s
LEFT JOIN rental r
  ON r.tenant_id = s.tenant_id AND r.station_id = s.station_id
WHERE r.rental_id IS NULL
ORDER BY s.tenant_id, s.station_id;
ROLLBACK;

-- [W1-11b] 공통 (연습 DB)
BEGIN;
SELECT s.tenant_id, s.station_id, s.name_ko
FROM station s
WHERE NOT EXISTS (
    SELECT 1 FROM rental r
    WHERE r.tenant_id = s.tenant_id AND r.station_id = s.station_id)
ORDER BY s.tenant_id, s.station_id;
ROLLBACK;

-- [W1-11x] 공통 (연습 DB)
BEGIN;
SELECT s.tenant_id, s.station_id, s.name_ko
FROM station s
WHERE s.station_id NOT IN (SELECT station_id FROM rental)
ORDER BY s.tenant_id, s.station_id;
ROLLBACK;

-- [W1-12] 공통 (연습 DB)
BEGIN;
UPDATE rental
SET ride_state = 'CLOSED', fee_krw = 1500
WHERE tenant_id = 'A' AND rental_id = 'R06' AND ride_state = 'OPEN';
UPDATE rental
SET ride_state = 'CLOSED', fee_krw = 9900
WHERE tenant_id = 'A' AND rental_id = 'R06' AND ride_state = 'OPEN';
SELECT rental_id, ride_state, fee_krw FROM rental
WHERE tenant_id = 'A' AND rental_id = 'R06';
ROLLBACK;

-- [W1-12x] 공통 (연습 DB)
BEGIN;
UPDATE rental SET ride_state = 'CLOSED', fee_krw = 1500
WHERE rental_id = 'R06';
UPDATE rental SET ride_state = 'CLOSED', fee_krw = 9900
WHERE rental_id = 'R06';
SELECT rental_id, ride_state, fee_krw FROM rental
WHERE tenant_id = 'A' AND rental_id = 'R06';
ROLLBACK;
