-- 29장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql 29   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

USE dbperf;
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

-- [29-02] MySQL (성능 DB)
SELECT index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'rental'
GROUP BY index_name;

-- [29-04] MySQL (성능 DB) (오류 예상)
CREATE INDEX idx_a
    ON rental (tenant_id, station_id, ride_state, started_utc, rental_id);
SELECT index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'rental'
GROUP BY index_name;

DROP INDEX idx_a ON rental;

-- [29-05] MySQL (성능 DB) (오류 예상) (변동)
ALTER TABLE rental ALTER INDEX idx_a INVISIBLE;
EXPLAIN SELECT rental_id, started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08'
ORDER BY started_utc DESC, rental_id DESC LIMIT 20;

-- 외래키가 아직 지키는지 봐요
DELETE FROM station WHERE tenant_id = 'A' AND station_id = 'S1';

-- [29-06] MySQL (성능 DB)
CREATE INDEX fk_station ON rental (tenant_id, station_id);
DROP INDEX idx_a ON rental;
SELECT index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'rental'
GROUP BY index_name;
