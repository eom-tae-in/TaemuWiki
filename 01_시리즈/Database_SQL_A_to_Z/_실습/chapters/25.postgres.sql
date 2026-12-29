-- 25장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 25   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

\c dbperf
-- [25-01] PostgreSQL (성능 DB)
CREATE TABLE ride_copy (LIKE rental INCLUDING ALL);
INSERT INTO ride_copy SELECT * FROM rental;
CHECKPOINT;
EXPLAIN (ANALYZE, WAL, COSTS OFF, TIMING OFF, SUMMARY OFF)
UPDATE ride_copy SET fee_krw = 1500
WHERE tenant_id = 'A' AND rental_id = 'R000001';
EXPLAIN (ANALYZE, WAL, COSTS OFF, TIMING OFF, SUMMARY OFF)
UPDATE ride_copy SET fee_krw = 1600
WHERE tenant_id = 'A' AND rental_id = 'R000001';
DROP TABLE ride_copy;

\c dblab
-- [25-03] PostgreSQL (변동)
SELECT pg_current_wal_insert_lsn() AS log_now,
       redo_lsn AS last_checkpoint,
       pg_wal_lsn_diff(pg_current_wal_insert_lsn(), redo_lsn) AS bytes_to_redo
FROM pg_control_checkpoint();

\c dbperf
-- [25-04] PostgreSQL (성능 DB)
CREATE TABLE ride_copy (LIKE rental INCLUDING ALL);
INSERT INTO ride_copy SELECT * FROM rental;
SELECT pg_relation_size('ride_copy') AS before_delete;
DELETE FROM ride_copy WHERE tenant_id = 'A' AND ride_state = 'CLOSED';
VACUUM ride_copy;
SELECT pg_relation_size('ride_copy') AS after_vacuum;
INSERT INTO ride_copy
SELECT * FROM rental WHERE tenant_id = 'A' AND ride_state = 'CLOSED';
SELECT pg_relation_size('ride_copy') AS after_refill;
DELETE FROM ride_copy WHERE tenant_id = 'A' AND ride_state = 'CLOSED';
VACUUM FULL ride_copy;
SELECT pg_relation_size('ride_copy') AS after_vacuum_full;
DROP TABLE ride_copy;
