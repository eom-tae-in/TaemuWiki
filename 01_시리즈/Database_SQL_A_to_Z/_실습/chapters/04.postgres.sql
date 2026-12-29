-- 04장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 04   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

-- [04-01] 공통 (오류 예상)
SELECT rental_id, fee_krw * 2 AS double_fee
FROM rental
WHERE double_fee > 1500;

-- [04-02] 공통
SELECT rental_id,
       fee_krw,
       fee_krw / 10 * 10 AS fee_floor10,
       CASE
           WHEN fee_krw = 0    THEN '무료'
           WHEN fee_krw < 1000 THEN '1,000원 미만'
           ELSE '1,000원 이상'
       END AS fee_band
FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
ORDER BY rental_id;

-- [04-03] 공통
SELECT tenant_id, rental_id, station_id, ride_state
FROM rental
WHERE tenant_id = 'A'
  AND ride_state = 'CLOSED'
  AND station_id = 'S2'
   OR station_id = 'S1'
ORDER BY tenant_id, rental_id;

-- [04-04] 공통
SELECT tenant_id, rental_id, station_id, ride_state
FROM rental
WHERE tenant_id = 'A'
  AND ride_state = 'CLOSED'
  AND station_id IN ('S1', 'S2')
ORDER BY tenant_id, rental_id;

-- [04-05] 공통
SELECT rental_id, started_utc
FROM rental
WHERE tenant_id = 'A'
  AND started_utc BETWEEN '2026-05-17 15:00:00' AND '2026-05-18 15:00:00'
ORDER BY started_utc, rental_id;

-- [04-06] 공통
SELECT rental_id FROM rental
WHERE tenant_id = 'A' AND rental_id LIKE 'r0_'
ORDER BY rental_id;

-- [04-07] 공통
SELECT DISTINCT rider_id FROM rental WHERE tenant_id = 'A' ORDER BY rider_id;

SELECT DISTINCT rider_id, station_id FROM rental WHERE tenant_id = 'A' ORDER BY rider_id, station_id;

-- [04-08] 공통
SELECT rental_id, started_utc
FROM rental
WHERE tenant_id = 'A'
  AND ride_state = 'CLOSED'
  AND started_utc >= '2026-05-17 15:00:00'
  AND started_utc <  '2026-05-18 15:00:00'
ORDER BY started_utc DESC, rental_id DESC;

-- [04-09] 공통
SELECT rental_id, fee_krw
FROM rental
WHERE tenant_id = 'A' AND station_id IN ('S2', 'S3')
ORDER BY fee_krw, rental_id;

-- [04-10] 공통
SELECT rental_id,
       started_utc,
       CAST(started_utc AS DATE) AS date_in_utc
FROM rental
WHERE tenant_id = 'A' AND rental_id IN ('R02', 'R03')
ORDER BY rental_id;

-- [04-11] 공통
SELECT tenant_id, rental_id, station_id, ride_state, fee_krw
FROM rental
WHERE (fee_krw >= 500 AND station_id <> 'S1')
   OR ride_state = 'OPEN'
ORDER BY tenant_id, rental_id;

-- [04-12] 공통
SELECT rental_id, ride_state, fee_krw
FROM rental
WHERE tenant_id = 'A'
ORDER BY CASE WHEN ride_state = 'OPEN' THEN 0 ELSE 1 END,
         fee_krw DESC,
         rental_id;
