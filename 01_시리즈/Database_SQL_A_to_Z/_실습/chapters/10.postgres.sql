-- 10장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 10   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

-- [10-01] 공통
CREATE VIEW may18_a AS
SELECT tenant_id, rental_id, station_id, rider_id, started_utc, fee_krw
FROM rental
WHERE tenant_id = 'A'
  AND ride_state = 'CLOSED'
  AND started_utc >= '2026-05-17 15:00:00'
  AND started_utc <  '2026-05-18 15:00:00';

SELECT rental_id, station_id, fee_krw,
       SUM(fee_krw) OVER (PARTITION BY station_id) AS station_fee,
       SUM(fee_krw) OVER ()                        AS all_fee,
       ROUND(100.0 * fee_krw / NULLIF(
           SUM(fee_krw) OVER (PARTITION BY station_id), 0), 1) AS pct_in_station
FROM may18_a
ORDER BY station_id, rental_id;

-- [10-02] 공통
SELECT rental_id, fee_krw,
       ROW_NUMBER() OVER (ORDER BY fee_krw DESC, rental_id) AS row_no,
       RANK()       OVER (ORDER BY fee_krw DESC)            AS rank_no,
       DENSE_RANK() OVER (ORDER BY fee_krw DESC)            AS dense_no
FROM may18_a
ORDER BY fee_krw DESC, rental_id;

-- [10-03] 공통
WITH ranked AS (
    SELECT station_id, rental_id, rider_id, started_utc, ride_state,
           ROW_NUMBER() OVER (
               PARTITION BY station_id
               ORDER BY started_utc DESC, rental_id DESC) AS row_no
    FROM rental
    WHERE tenant_id = 'A'
)
SELECT station_id, rental_id, rider_id, started_utc, ride_state
FROM ranked
WHERE row_no = 1
ORDER BY station_id;

-- [10-04] 공통
SELECT rental_id, started_utc, fee_krw,
       SUM(fee_krw) OVER (ORDER BY started_utc) AS running_default,
       SUM(fee_krw) OVER (
           ORDER BY started_utc, rental_id
           ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW) AS running_rows
FROM may18_a
ORDER BY started_utc, rental_id;

-- [10-05] 공통
SELECT rider_id, rental_id, started_utc,
       LAG(rental_id)   OVER w AS prev_rental,
       LAG(started_utc) OVER w AS prev_started
FROM rental
WHERE tenant_id = 'A' AND rider_id IN ('U1', 'U2')
WINDOW w AS (PARTITION BY rider_id ORDER BY started_utc, rental_id)
ORDER BY rider_id, started_utc, rental_id;

-- [10-07] PostgreSQL
SELECT rental_id,
       FLOOR(EXTRACT(EPOCH FROM started_utc - LAG(started_utc) OVER w)
             / 60) AS gap_minutes
FROM rental
WHERE tenant_id = 'A' AND rider_id = 'U1'
WINDOW w AS (PARTITION BY rider_id ORDER BY started_utc, rental_id)
ORDER BY started_utc, rental_id;

-- [10-08] 공통
SELECT station_id, rental_id, fee_krw,
       FIRST_VALUE(fee_krw) OVER w AS highest,
       LAST_VALUE(fee_krw)  OVER w AS lowest_wrong,
       LAST_VALUE(fee_krw)  OVER (
           PARTITION BY station_id ORDER BY fee_krw DESC, rental_id
           ROWS BETWEEN UNBOUNDED PRECEDING AND UNBOUNDED FOLLOWING
       ) AS lowest_right
FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
WINDOW w AS (PARTITION BY station_id ORDER BY fee_krw DESC, rental_id)
ORDER BY station_id, fee_krw DESC, rental_id;

-- [10-09] 공통
SELECT rider_id, rental_id, fee_krw,
       ROW_NUMBER() OVER w AS nth,
       SUM(fee_krw) OVER (
           PARTITION BY rider_id ORDER BY started_utc, rental_id
           ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW) AS running_fee
FROM rental
WHERE tenant_id = 'A'
WINDOW w AS (PARTITION BY rider_id ORDER BY started_utc, rental_id)
ORDER BY rider_id, nth;

-- [10-10] 공통
WITH ranked AS (
    SELECT rental_id, fee_krw,
           ROW_NUMBER() OVER (ORDER BY fee_krw DESC, rental_id) AS row_no,
           DENSE_RANK() OVER (ORDER BY fee_krw DESC)            AS dense_no
    FROM rental
    WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
)
SELECT rental_id, fee_krw,
       CASE WHEN row_no   <= 2 THEN 'O' ELSE '-' END AS top2_rows,
       CASE WHEN dense_no <= 2 THEN 'O' ELSE '-' END AS top2_fees
FROM ranked
WHERE row_no <= 2 OR dense_no <= 2
ORDER BY fee_krw DESC, rental_id;
