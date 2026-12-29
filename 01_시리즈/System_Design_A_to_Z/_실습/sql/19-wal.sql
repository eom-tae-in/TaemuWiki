-- 같은 양을 지우는데 변경 기록(WAL)의 크기가 왜 세 배까지 달라지는지 봐요.
\pset format unaligned
\pset tuples_only on
\set QUIET on
SET client_min_messages = warning;
DROP TABLE IF EXISTS wal_try;
CREATE TABLE wal_try(id bigint, station int, at timestamptz NOT NULL, note text);
INSERT INTO wal_try SELECT g, g % 300, timestamptz '2026-01-01' + g * interval '26 seconds', repeat('x', 60)
  FROM generate_series(1, 300000) g;
VACUUM ANALYZE wal_try;

CHECKPOINT;
SELECT pg_current_wal_lsn() AS here \gset
DELETE FROM wal_try WHERE id <= 100000 AND id % 2 = 0;
SELECT format('체크포인트 뒤 그 쪽을 처음 고칠 때   50,000줄  %8sKB', to_char(pg_wal_lsn_diff(pg_current_wal_lsn(), :'here') / 1000, 'FM999,999'));

SELECT pg_current_wal_lsn() AS here \gset
DELETE FROM wal_try WHERE id <= 100000 AND id % 2 = 1;
SELECT format('같은 쪽을 두 번째로 고칠 때          50,000줄  %8sKB', to_char(pg_wal_lsn_diff(pg_current_wal_lsn(), :'here') / 1000, 'FM999,999'));
DROP TABLE wal_try;
