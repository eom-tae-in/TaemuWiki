-- 15장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql 15   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

USE dbperf;
-- [15-02] MySQL (성능 DB) (변동)
EXPLAIN SELECT * FROM rental WHERE ride_state = 'CLOSED';

ANALYZE TABLE rental UPDATE HISTOGRAM ON ride_state WITH 8 BUCKETS;
EXPLAIN SELECT * FROM rental WHERE ride_state = 'CLOSED';
ANALYZE TABLE rental DROP HISTOGRAM ON ride_state;

-- [15-04] MySQL (성능 DB) (변동)
CREATE INDEX rental_started ON rental (started_utc);
EXPLAIN SELECT SUM(fee_krw) FROM rental
WHERE started_utc < '2026-01-02 00:00:00';
EXPLAIN SELECT SUM(fee_krw) FROM rental
WHERE started_utc < '2026-01-08 00:00:00';
EXPLAIN SELECT SUM(fee_krw) FROM rental
WHERE started_utc < '2026-02-01 00:00:00';
EXPLAIN SELECT SUM(fee_krw) FROM rental
WHERE started_utc < '2026-03-01 00:00:00';

-- [15-07] MySQL (성능 DB) (변동)
CREATE TABLE rider (
    rider_id VARCHAR(24) PRIMARY KEY,
    grade    VARCHAR(10) NOT NULL
);
INSERT INTO rider
SELECT DISTINCT rider_id,
       IF(CAST(SUBSTR(rider_id, 2) AS UNSIGNED) % 50 = 0, 'GOLD', 'BASIC')
FROM rental;
CREATE INDEX rental_rider ON rental (rider_id);
ANALYZE TABLE rider, rental;

EXPLAIN ANALYZE
SELECT SUM(r.fee_krw)
FROM rider AS d JOIN rental AS r ON r.rider_id = d.rider_id
WHERE d.grade = 'GOLD';

EXPLAIN ANALYZE
SELECT /*+ JOIN_ORDER(r, d) */ SUM(r.fee_krw)
FROM rider AS d JOIN rental AS r ON r.rider_id = d.rider_id
WHERE d.grade = 'GOLD';

-- [15-09] MySQL (성능 DB)
FLUSH STATUS;
SELECT rental_id FROM rental
ORDER BY fee_krw, station_id, rental_id LIMIT 50000, 1;
SHOW SESSION STATUS LIKE 'Sort_merge_passes';

SET SESSION sort_buffer_size = 33554432;
FLUSH STATUS;
SELECT rental_id FROM rental
ORDER BY fee_krw, station_id, rental_id LIMIT 50000, 1;
SHOW SESSION STATUS LIKE 'Sort_merge_passes';
SET SESSION sort_buffer_size = DEFAULT;

-- [15-12] MySQL (성능 DB) (변동)
EXPLAIN ANALYZE
SELECT SUM(r.fee_krw) FROM rider AS d JOIN rental AS r ON r.rider_id = d.rider_id;

EXPLAIN ANALYZE
SELECT /*+ NO_INDEX(r) NO_INDEX(d) */ SUM(r.fee_krw)
FROM rider AS d JOIN rental AS r ON r.rider_id = d.rider_id;
