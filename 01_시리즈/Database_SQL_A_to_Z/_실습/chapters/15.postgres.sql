-- 15장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 15   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

\c dbperf
-- [15-01] PostgreSQL (성능 DB) (변동)
SELECT attname, n_distinct,
       LEFT(most_common_vals::text, 24)  AS common_values,
       LEFT(most_common_freqs::text, 36) AS common_freqs,
       ROUND(correlation::numeric, 3)    AS correlation
FROM pg_stats
WHERE tablename = 'rental'
  AND attname IN
      ('tenant_id', 'station_id', 'ride_state', 'rider_id', 'started_utc')
ORDER BY attname;

-- [15-03] PostgreSQL (성능 DB) (변동)
EXPLAIN ANALYZE
SELECT * FROM rental WHERE ride_state = 'OPEN' AND fee_krw IS NULL;

CREATE STATISTICS rental_state_fee (mcv) ON ride_state, fee_krw FROM rental;
ANALYZE rental;
EXPLAIN ANALYZE
SELECT * FROM rental WHERE ride_state = 'OPEN' AND fee_krw IS NULL;

-- [15-05] PostgreSQL (성능 DB) (변동)
CREATE INDEX rental_started ON rental (started_utc);
CREATE INDEX rental_rider   ON rental (rider_id);
VACUUM (ANALYZE) rental;

EXPLAIN SELECT SUM(fee_krw) FROM rental
WHERE started_utc < '2026-01-02 00:00:00';
EXPLAIN SELECT SUM(fee_krw) FROM rental
WHERE started_utc < '2026-02-01 00:00:00';
EXPLAIN SELECT SUM(fee_krw) FROM rental
WHERE started_utc < '2026-03-01 00:00:00';

-- [15-06] PostgreSQL (성능 DB) (변동)
CREATE TABLE rider (
    rider_id VARCHAR(24) PRIMARY KEY,
    grade    VARCHAR(10) NOT NULL
);
INSERT INTO rider
SELECT DISTINCT rider_id,
       CASE WHEN CAST(SUBSTR(rider_id, 2) AS INTEGER) % 50 = 0
            THEN 'GOLD' ELSE 'BASIC' END
FROM rental;
VACUUM (ANALYZE) rider;
SET max_parallel_workers_per_gather = 0;

EXPLAIN ANALYZE SELECT COUNT(*)
FROM rental AS r JOIN rider AS d ON d.rider_id = r.rider_id;

SET enable_hashjoin = off;
EXPLAIN ANALYZE SELECT COUNT(*)
FROM rental AS r JOIN rider AS d ON d.rider_id = r.rider_id;

SET enable_mergejoin = off;
EXPLAIN ANALYZE SELECT COUNT(*)
FROM rental AS r JOIN rider AS d ON d.rider_id = r.rider_id;

RESET enable_hashjoin;
RESET enable_mergejoin;

-- [15-08] PostgreSQL (성능 DB) (변동)
SHOW work_mem;
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT rental_id, fee_krw FROM rental ORDER BY fee_krw, station_id, rental_id;

SET work_mem = '64MB';
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT rental_id, fee_krw FROM rental ORDER BY fee_krw, station_id, rental_id;
RESET work_mem;

-- [15-10] PostgreSQL (성능 DB) (변동)
CREATE TABLE job (
    job_id   INTEGER,
    state    VARCHAR(10) NOT NULL,
    rider_id VARCHAR(24) NOT NULL
) WITH (autovacuum_enabled = false);
INSERT INTO job SELECT i, 'DONE', 'U' || (i % 997)
FROM generate_series(1, 20000) AS g(i);
CREATE INDEX job_state ON job (state);
ANALYZE job;

-- 통계를 만든 뒤에 대기 중인 일감 5,000개가 몰려왔어요
INSERT INTO job SELECT i, 'WAIT', 'U' || (i % 997)
FROM generate_series(20001, 25000) AS g(i);

EXPLAIN (ANALYZE, BUFFERS)
SELECT SUM(r.fee_krw)
FROM job AS j JOIN rental AS r ON r.rider_id = j.rider_id
WHERE j.state = 'WAIT';

ANALYZE job;
EXPLAIN (ANALYZE, BUFFERS)
SELECT SUM(r.fee_krw)
FROM job AS j JOIN rental AS r ON r.rider_id = j.rider_id
WHERE j.state = 'WAIT';

-- [15-11] PostgreSQL (성능 DB) (변동)
EXPLAIN ANALYZE
SELECT SUM(r.fee_krw)
FROM rider AS d JOIN rental AS r ON r.rider_id = d.rider_id
WHERE d.grade = 'GOLD';

SET random_page_cost = 1.1;
EXPLAIN ANALYZE
SELECT SUM(r.fee_krw)
FROM rider AS d JOIN rental AS r ON r.rider_id = d.rider_id
WHERE d.grade = 'GOLD';
RESET random_page_cost;

-- [15-13] PostgreSQL (성능 DB) (변동)
EXPLAIN ANALYZE
SELECT rental_id FROM rental
WHERE tenant_id = 'B' AND station_id = 'S2' AND ride_state = 'OPEN';

-- [15-14] PostgreSQL (성능 DB) (변동)
INSERT INTO job SELECT i, 'HOLD', 'U' || (i % 997)
FROM generate_series(25001, 30000) AS g(i);

EXPLAIN (ANALYZE, BUFFERS)
SELECT SUM(r.fee_krw * j.job_count)
FROM (SELECT rider_id, COUNT(*) AS job_count
      FROM job WHERE state = 'HOLD' GROUP BY rider_id) AS j
JOIN rental AS r ON r.rider_id = j.rider_id;
