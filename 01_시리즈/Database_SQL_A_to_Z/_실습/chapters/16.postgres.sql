-- 16장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 16   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

\c dbperf
-- [16-01] PostgreSQL (성능 DB) (변동)
EXPLAIN (ANALYZE, BUFFERS)
SELECT rental_id, started_utc, fee_krw
FROM rental
WHERE tenant_id = 'A'
  AND station_id = 'S1'
  AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01 00:00:00'
  AND started_utc <  '2026-02-08 00:00:00'
ORDER BY started_utc DESC, rental_id DESC
LIMIT 20;

-- [16-05] 공통 (성능 DB) (변동)
CREATE INDEX rental_started ON rental (started_utc);
EXPLAIN ANALYZE
SELECT rental_id, started_utc, fee_krw
FROM rental
WHERE tenant_id = 'A'
  AND station_id = 'S1'
  AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01 00:00:00'
  AND started_utc <  '2026-02-08 00:00:00'
ORDER BY started_utc DESC, rental_id DESC
LIMIT 20;

-- [16-07] PostgreSQL (성능 DB) (변동)
CREATE INDEX rental_rider ON rental (rider_id);
VACUUM ANALYZE rental;
SET jit = off;
EXPLAIN (ANALYZE, BUFFERS)
SELECT r.rental_id,
       (SELECT COUNT(*) FROM rental AS p
        WHERE p.rider_id = r.rider_id
          AND p.started_utc < r.started_utc) AS earlier_count
FROM rental AS r
WHERE r.started_utc >= '2026-04-10 00:00:00';

-- [16-08] PostgreSQL (성능 DB) (변동)
SET jit = on;
EXPLAIN ANALYZE
SELECT r.rental_id,
       (SELECT COUNT(*) FROM rental AS p
        WHERE p.rider_id = r.rider_id
          AND p.started_utc < r.started_utc) AS earlier_count
FROM rental AS r
WHERE r.started_utc >= '2026-04-10 00:00:00';

-- [16-09] PostgreSQL (성능 DB)
CREATE TABLE scratch AS SELECT * FROM rental ORDER BY rental_id LIMIT 1000;
SELECT COUNT(*) AS before_count FROM scratch;
EXPLAIN (ANALYZE, COSTS OFF, TIMING OFF, SUMMARY OFF)
DELETE FROM scratch WHERE tenant_id = 'A';
SELECT COUNT(*) AS after_count FROM scratch;

-- [16-10] PostgreSQL (성능 DB)
BEGIN;
EXPLAIN (ANALYZE, COSTS OFF, TIMING OFF, SUMMARY OFF)
DELETE FROM scratch;
ROLLBACK;
SELECT COUNT(*) AS after_rollback FROM scratch;

-- [16-12] 공통 (성능 DB) (변동)
EXPLAIN ANALYZE
SELECT started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND rental_id = 'R037759';
