-- 16장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql 16   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

USE dbperf;
-- [16-02] MySQL (성능 DB) (변동)
EXPLAIN
SELECT rental_id, started_utc, fee_krw
FROM rental
WHERE tenant_id = 'A'
  AND station_id = 'S1'
  AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01 00:00:00'
  AND started_utc <  '2026-02-08 00:00:00'
ORDER BY started_utc DESC, rental_id DESC
LIMIT 20;

-- [16-03] MySQL (성능 DB) (변동)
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

-- [16-04] MySQL (성능 DB) (변동)
FLUSH STATUS;
SELECT rental_id, started_utc, fee_krw
FROM rental
WHERE tenant_id = 'A'
  AND station_id = 'S1'
  AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01 00:00:00'
  AND started_utc <  '2026-02-08 00:00:00'
ORDER BY started_utc DESC, rental_id DESC
LIMIT 20;
SHOW SESSION STATUS WHERE Variable_name IN
    ('Handler_read_key', 'Handler_read_next',
     'Sort_rows', 'Sort_merge_passes');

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

-- [16-06] MySQL (성능 DB) (변동)
CREATE INDEX rental_rider ON rental (rider_id);
EXPLAIN ANALYZE
SELECT r.rental_id,
       (SELECT COUNT(*) FROM rental AS p
        WHERE p.rider_id = r.rider_id
          AND p.started_utc < r.started_utc) AS earlier_count
FROM rental AS r
WHERE r.started_utc >= '2026-04-10 00:00:00';

-- [16-11] MySQL (성능 DB) (변동)
CREATE TABLE scratch AS SELECT * FROM rental ORDER BY rental_id LIMIT 1000;
EXPLAIN ANALYZE DELETE FROM scratch WHERE tenant_id = 'A';
EXPLAIN ANALYZE
DELETE s FROM scratch AS s
JOIN station AS t ON t.tenant_id = s.tenant_id AND t.station_id = s.station_id
WHERE t.station_id = 'S1';
SELECT COUNT(*) AS after_count FROM scratch;

-- [16-12] 공통 (성능 DB) (변동)
EXPLAIN ANALYZE
SELECT started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND rental_id = 'R037759';

-- [16-13] MySQL (성능 DB)
EXPLAIN SELECT started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND rental_id = 'R037759';
