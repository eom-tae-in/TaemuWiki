-- 31장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql 31   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

-- [31-01] 공통
SELECT r.station_id, SUM(r.fee_krw) AS billed_krw
FROM rental r
LEFT JOIN payment_attempt p
  ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
 AND p.pay_state = 'CAPTURED'
WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
  AND r.started_utc >= '2026-05-17 15:00:00'
  AND r.started_utc <  '2026-05-18 15:00:00'
GROUP BY r.station_id
ORDER BY r.station_id;

-- [31-02] 공통
SELECT r.rental_id, COUNT(*) AS lines_in_join, MAX(r.fee_krw) AS fee_krw
FROM rental r
LEFT JOIN payment_attempt p
  ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
 AND p.pay_state = 'CAPTURED'
WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
  AND r.started_utc >= '2026-05-17 15:00:00'
  AND r.started_utc <  '2026-05-18 15:00:00'
GROUP BY r.tenant_id, r.rental_id
HAVING COUNT(*) > 1;

-- [31-03] 공통
SELECT r.station_id, SUM(r.fee_krw) AS billed_krw,
       COALESCE(SUM(p.paid_krw), 0) AS paid_krw
FROM rental r
LEFT JOIN (
    SELECT tenant_id, rental_id, SUM(amount_krw) AS paid_krw
    FROM payment_attempt WHERE pay_state = 'CAPTURED'
    GROUP BY tenant_id, rental_id
) p ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
  AND r.started_utc >= '2026-05-17 15:00:00'
  AND r.started_utc <  '2026-05-18 15:00:00'
GROUP BY r.station_id
ORDER BY r.station_id;

USE dbperf;
-- [31-04] MySQL (성능 DB) (변동)
CREATE INDEX idx_a
    ON rental (tenant_id, station_id, ride_state, started_utc, rental_id);

EXPLAIN SELECT rental_id, started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND DATE(started_utc + INTERVAL 9 HOUR)
      BETWEEN '2026-02-01' AND '2026-02-07'
ORDER BY started_utc DESC, rental_id DESC LIMIT 20;

EXPLAIN SELECT rental_id, started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-01-31 15:00:00'
  AND started_utc < '2026-02-07 15:00:00'
ORDER BY started_utc DESC, rental_id DESC LIMIT 20;

USE dblab;
-- [31-06] 공통
CREATE TABLE daily_total (
    tenant_id VARCHAR(8) NOT NULL, kst_date DATE NOT NULL,
    as_of_kst TIMESTAMP(0) NOT NULL, billed_krw INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, kst_date, as_of_kst));
INSERT INTO daily_total VALUES
    ('A', '2026-05-18', '2026-05-19 09:00:00', 3500);  -- 배포한 배치
INSERT INTO daily_total VALUES
    ('A', '2026-05-18', '2026-05-19 10:00:00', 2500);  -- 다시 센 값

SELECT billed_krw, as_of_kst FROM daily_total            -- 화면이 읽는 줄
WHERE tenant_id = 'A' AND kst_date = '2026-05-18'
ORDER BY as_of_kst DESC LIMIT 1;

DROP TABLE daily_total;

-- [31-07] 공통
SELECT rental_id, fee_krw
FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-05-18 00:00:00'
  AND started_utc <  '2026-05-19 00:00:00'
ORDER BY rental_id;
