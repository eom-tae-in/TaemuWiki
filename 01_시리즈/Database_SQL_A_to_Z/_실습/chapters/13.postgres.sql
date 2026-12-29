-- 13장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 13   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

\c dbperf
-- [13-01] PostgreSQL (성능 DB)
CREATE EXTENSION IF NOT EXISTS pageinspect;

SELECT lower, upper, special, pagesize
FROM page_header(get_raw_page('rental', 0));

SELECT COUNT(*) AS rows_in_page, MIN(lp_len) AS min_len, MAX(lp_len) AS max_len
FROM heap_page_items(get_raw_page('rental', 0));

SELECT ctid, rental_id, station_id, fee_krw
FROM rental
WHERE ctid IN ('(0,1)', '(0,2)', '(0,109)', '(1,1)');

-- [13-02] PostgreSQL (성능 DB)
SELECT pg_relation_size('rental') / 8192        AS table_pages,
       pg_relation_size('rental_pkey') / 8192   AS pk_index_pages,
       pg_size_pretty(pg_relation_size('rental')) AS table_size;

-- [13-03] PostgreSQL (성능 DB) (변동)
CREATE EXTENSION IF NOT EXISTS pg_buffercache;

SELECT COUNT(*) FILTER (WHERE pg_buffercache_evict(bufferid)) AS evicted
FROM pg_buffercache
WHERE relfilenode = pg_relation_filenode('rental');

EXPLAIN (ANALYZE, BUFFERS) SELECT SUM(fee_krw) FROM rental;
EXPLAIN (ANALYZE, BUFFERS) SELECT SUM(fee_krw) FROM rental;

-- [13-04] PostgreSQL (성능 DB) (변동)
CREATE TABLE rental_copy AS SELECT * FROM rental;
VACUUM rental_copy;
CHECKPOINT;

UPDATE rental_copy SET fee_krw = 1100
WHERE tenant_id = 'A' AND rental_id < 'R005000' AND ride_state = 'CLOSED';
SELECT isdirty, COUNT(*) AS pages FROM pg_buffercache
WHERE relfilenode = pg_relation_filenode('rental_copy')
GROUP BY isdirty ORDER BY isdirty;

CHECKPOINT;
SELECT isdirty, COUNT(*) AS pages FROM pg_buffercache
WHERE relfilenode = pg_relation_filenode('rental_copy')
GROUP BY isdirty ORDER BY isdirty;

\c dblab
-- [13-06] PostgreSQL
CREATE TABLE pk_order (id INTEGER PRIMARY KEY, memo VARCHAR(10));
INSERT INTO pk_order
VALUES (5, 'first'), (2, 'second'), (9, 'third'), (1, 'fourth');
SELECT ctid, id, memo FROM pk_order;

UPDATE pk_order SET memo = 'changed' WHERE id = 2;
SELECT ctid, id, memo FROM pk_order;

\c dbperf
-- [13-08] PostgreSQL (성능 DB) (변동)
CREATE INDEX rental_rider ON rental (rider_id);
VACUUM (ANALYZE) rental;

EXPLAIN (ANALYZE, BUFFERS, TIMING OFF)
SELECT rental_id, fee_krw FROM rental
WHERE tenant_id = 'A' AND rental_id = 'R037759';

EXPLAIN (ANALYZE, BUFFERS, TIMING OFF)
SELECT COUNT(*) FROM rental WHERE rider_id = 'U258';

EXPLAIN (ANALYZE, BUFFERS, TIMING OFF)
SELECT SUM(fee_krw) FROM rental WHERE rider_id = 'U258';

-- [13-09] PostgreSQL (성능 DB) (변동)
EXPLAIN (ANALYZE, BUFFERS, TIMING OFF)
SELECT rental_id FROM rental WHERE fee_krw = 777;

EXPLAIN (ANALYZE, BUFFERS, TIMING OFF)
SELECT * FROM rental LIMIT 100;

-- [13-10] PostgreSQL (성능 DB) (변동)
CLUSTER rental USING rental_rider;
VACUUM (ANALYZE) rental;
EXPLAIN (ANALYZE, BUFFERS, TIMING OFF)
SELECT SUM(fee_krw) FROM rental WHERE rider_id = 'U258';
