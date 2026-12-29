-- 14장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 14   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

\c dbperf
-- [14-01] PostgreSQL (성능 DB)
CREATE EXTENSION IF NOT EXISTS pgstattuple;
SELECT tree_level, internal_pages, leaf_pages, avg_leaf_density
FROM pgstatindex('rental_pkey');

\c dblab
-- [14-02] 공통
SELECT station_id, ride_state, started_utc, rental_id,
       CASE WHEN station_id = 'S1' AND ride_state = 'CLOSED'
             AND started_utc >= '2026-05-17 15:00:00'
             AND started_utc <  '2026-05-18 15:00:00'
            THEN 'hit' ELSE '' END AS wanted
FROM rental WHERE tenant_id = 'A'
ORDER BY station_id, ride_state, started_utc, rental_id;

SELECT started_utc, station_id, ride_state, rental_id,
       CASE WHEN station_id = 'S1' AND ride_state = 'CLOSED'
             AND started_utc >= '2026-05-17 15:00:00'
             AND started_utc <  '2026-05-18 15:00:00'
            THEN 'hit' ELSE '' END AS wanted
FROM rental WHERE tenant_id = 'A'
ORDER BY started_utc, station_id, ride_state, rental_id;

\c dbperf
-- [14-04] PostgreSQL (성능 DB) (변동)
CREATE INDEX idx_a ON rental
    (tenant_id, station_id, ride_state, started_utc, rental_id);
VACUUM (ANALYZE) rental;

EXPLAIN (ANALYZE, BUFFERS, COSTS OFF, TIMING OFF, SUMMARY OFF)
SELECT rental_id FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';

EXPLAIN (ANALYZE, BUFFERS, COSTS OFF, TIMING OFF, SUMMARY OFF)
SELECT rental_id FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';

EXPLAIN (ANALYZE, BUFFERS, COSTS OFF, TIMING OFF, SUMMARY OFF)
SELECT rental_id FROM rental
WHERE station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';

-- [14-05] 공통 (성능 DB)
SELECT ROUND(AVG(CASE WHEN tenant_id = 'A'
                      THEN 1.0 ELSE 0 END), 4) AS tenant_a,
       ROUND(AVG(CASE WHEN station_id = 'S1'
                      THEN 1.0 ELSE 0 END), 4) AS station_s1,
       ROUND(AVG(CASE WHEN ride_state = 'CLOSED'
                      THEN 1.0 ELSE 0 END), 4) AS state_closed,
       ROUND(AVG(CASE WHEN ride_state = 'OPEN'
                      THEN 1.0 ELSE 0 END), 4) AS state_open,
       ROUND(AVG(CASE WHEN rider_id = 'U258'
                      THEN 1.0 ELSE 0 END), 4) AS rider_u258,
       COUNT(DISTINCT rider_id) AS riders
FROM rental;

-- [14-07] PostgreSQL (성능 DB) (변동)
CREATE INDEX idx_a_fee ON rental
    (tenant_id, station_id, ride_state, started_utc, rental_id)
    INCLUDE (fee_krw);
VACUUM (ANALYZE) rental;
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF, TIMING OFF, SUMMARY OFF)
SELECT SUM(fee_krw) FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';
DROP INDEX idx_a_fee;

-- [14-08] PostgreSQL (성능 DB) (변동)
CREATE TABLE ride_0 (LIKE rental);
CREATE TABLE ride_5 (LIKE rental);
CREATE INDEX ON ride_5 (tenant_id, rental_id);
CREATE INDEX ON ride_5 (rider_id);
CREATE INDEX ON ride_5 (station_id, started_utc);
CREATE INDEX ON ride_5 (started_utc);
CREATE INDEX ON ride_5
    (tenant_id, station_id, ride_state, started_utc, rental_id);

EXPLAIN (ANALYZE, WAL, COSTS OFF, TIMING OFF)
INSERT INTO ride_0 SELECT * FROM rental;
EXPLAIN (ANALYZE, WAL, COSTS OFF, TIMING OFF)
INSERT INTO ride_5 SELECT * FROM rental;

SELECT pg_size_pretty(pg_table_size('ride_5'))   AS table_size,
       pg_size_pretty(pg_indexes_size('ride_5')) AS index_size;

-- [14-10] PostgreSQL (성능 DB)
CREATE TABLE key_seq (id CHAR(32) PRIMARY KEY, pad VARCHAR(20) NOT NULL);
CREATE TABLE key_rnd (id CHAR(32) PRIMARY KEY, pad VARCHAR(20) NOT NULL);
INSERT INTO key_seq SELECT LPAD(i::text, 32, '0'), REPEAT('a', 20)
FROM generate_series(1, 100000) AS g(i);
INSERT INTO key_rnd SELECT MD5(i::text), REPEAT('a', 20)
FROM generate_series(1, 100000) AS g(i);

SELECT 'key_seq' AS table_name,
       pg_relation_size('key_seq') / 8192 AS table_pages,
       leaf_pages, avg_leaf_density
FROM pgstatindex('key_seq_pkey')
UNION ALL
SELECT 'key_rnd', pg_relation_size('key_rnd') / 8192,
       leaf_pages, avg_leaf_density
FROM pgstatindex('key_rnd_pkey');

-- [14-13] PostgreSQL (성능 DB)
CREATE INDEX rental_all_time  ON rental (tenant_id, started_utc);
CREATE INDEX rental_open_time ON rental (tenant_id, started_utc)
WHERE ride_state = 'OPEN';

SELECT indexrelid::regclass AS index_name,
       pg_relation_size(indexrelid) / 8192 AS pages
FROM pg_index
WHERE indexrelid IN
    ('rental_all_time'::regclass, 'rental_open_time'::regclass)
ORDER BY 1;

EXPLAIN (COSTS OFF) SELECT rental_id FROM rental
WHERE tenant_id = 'A' AND ride_state = 'OPEN' AND started_utc < '2026-01-02';

-- [14-14] PostgreSQL (성능 DB)
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE TABLE place (id INTEGER PRIMARY KEY, name_ko VARCHAR(40) NOT NULL);
INSERT INTO place SELECT i, '대여소 ' || i || '번'
FROM generate_series(1, 20000) AS g(i);
INSERT INTO place
VALUES (100001, '가람역 1번 출구'), (100002, '중앙도서관 정문');
CREATE INDEX place_trgm ON place USING gin (name_ko gin_trgm_ops);
ANALYZE place;

EXPLAIN (COSTS OFF) SELECT * FROM place WHERE name_ko LIKE '%도서관%';
EXPLAIN (COSTS OFF) SELECT * FROM place WHERE name_ko LIKE '%서관%';

-- [14-18] PostgreSQL (성능 DB)
DROP INDEX rental_all_time;
DROP INDEX rental_open_time;
EXPLAIN (COSTS OFF)
SELECT rental_id FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1'
ORDER BY started_utc DESC LIMIT 20;
