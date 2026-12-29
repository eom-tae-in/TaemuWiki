-- 00장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 00   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

-- [00-01] 공통
SELECT tenant_id, rental_id, station_id, rider_id,
       started_utc, ride_state, fee_krw
FROM rental
ORDER BY tenant_id, rental_id;

-- [00-04] 공통
SELECT rental_id, station_id, rider_id, fee_krw
FROM rental
WHERE tenant_id = 'A'
  AND ride_state = 'CLOSED'
  AND started_utc >= '2026-05-17 15:00:00'
  AND started_utc <  '2026-05-18 15:00:00'
ORDER BY rental_id;

-- [00-02] 공통
SELECT rental_id, started_utc, ride_state, fee_krw
FROM rental
WHERE tenant_id = 'A'
ORDER BY rental_id;

-- [00-03] 공통
SELECT rental_id, started_utc, fee_krw
FROM rental
WHERE tenant_id = 'A'
  AND ride_state = 'CLOSED'
ORDER BY rental_id;

-- [00-05] 공통
SELECT COUNT(*) AS rental_count, SUM(fee_krw) AS total_fee
FROM rental
WHERE tenant_id = 'A'
  AND ride_state = 'CLOSED'
  AND started_utc >= '2026-05-17 15:00:00'
  AND started_utc <  '2026-05-18 15:00:00';

-- [00-06] 공통
SELECT r.rental_id, r.fee_krw, p.attempt_id, p.amount_krw
FROM rental AS r
LEFT JOIN payment_attempt AS p
  ON p.tenant_id = r.tenant_id
 AND p.rental_id = r.rental_id
 AND p.pay_state = 'CAPTURED'
WHERE r.tenant_id = 'A'
  AND r.ride_state = 'CLOSED'
  AND r.started_utc >= '2026-05-17 15:00:00'
  AND r.started_utc <  '2026-05-18 15:00:00'
ORDER BY r.rental_id, p.attempt_id;

-- [00-07] 공통
SELECT COUNT(*)                  AS line_count,
       COUNT(DISTINCT r.rental_id) AS rental_count,
       SUM(r.fee_krw)            AS sum_all_lines,
       SUM(DISTINCT r.fee_krw)   AS sum_distinct_values
FROM rental AS r
LEFT JOIN payment_attempt AS p
  ON p.tenant_id = r.tenant_id
 AND p.rental_id = r.rental_id
 AND p.pay_state = 'CAPTURED'
WHERE r.tenant_id = 'A'
  AND r.ride_state = 'CLOSED'
  AND r.started_utc >= '2026-05-17 15:00:00'
  AND r.started_utc <  '2026-05-18 15:00:00';

-- [00-09] PostgreSQL (변동)
SELECT pg_backend_pid() AS my_session,
       current_database() AS my_database,
       current_setting('server_version') AS my_version;

-- [00-10] 공통
SELECT attempt_id, rental_id, pay_state, amount_krw
FROM payment_attempt
WHERE tenant_id = 'A'
ORDER BY attempt_id;
