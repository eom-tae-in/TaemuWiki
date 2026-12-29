-- 29장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 29   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

\c dbperf
-- [29-01] 공통 (성능 DB)
SELECT rental_id, started_utc, fee_krw
FROM rental
WHERE tenant_id = 'A'
  AND station_id = 'S1'
  AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01 00:00:00'
  AND started_utc <  '2026-02-08 00:00:00'
ORDER BY started_utc DESC, rental_id DESC
LIMIT 20;

-- [29-03] PostgreSQL (성능 DB)
SELECT indexname, substring(indexdef FROM '\(.*\)') AS cols
FROM pg_indexes WHERE tablename = 'rental';

SELECT n_live_tup AS estimated_rows, n_mod_since_analyze,
       last_analyze IS NOT NULL OR last_autoanalyze IS NOT NULL AS analyzed
FROM pg_stat_user_tables WHERE relname = 'rental';

-- [29-07] PostgreSQL (성능 DB)
CREATE INDEX CONCURRENTLY idx_a
    ON rental (tenant_id, station_id, ride_state, started_utc, rental_id);
SELECT indexrelid::regclass AS index_name, indisvalid
FROM pg_index WHERE indrelid = 'rental'::regclass;
DROP INDEX CONCURRENTLY idx_a;
