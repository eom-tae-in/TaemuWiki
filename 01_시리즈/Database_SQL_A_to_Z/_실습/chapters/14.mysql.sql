-- 14장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql 14   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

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

USE dbperf;
-- [14-03] MySQL (성능 DB)
CREATE INDEX idx_a ON rental
    (tenant_id, station_id, ride_state, started_utc, rental_id);
CREATE INDEX idx_b ON rental
    (tenant_id, started_utc, station_id, ride_state, rental_id);

FLUSH STATUS;
SELECT COUNT(rental_id) AS cnt FROM rental FORCE INDEX (idx_a)
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';
SHOW SESSION STATUS LIKE 'Handler_read_next';

FLUSH STATUS;
SELECT COUNT(rental_id) AS cnt FROM rental FORCE INDEX (idx_b)
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';
SHOW SESSION STATUS LIKE 'Handler_read_next';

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

-- [14-06] MySQL (성능 DB)
EXPLAIN SELECT rental_id, started_utc FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';

EXPLAIN SELECT rental_id, started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';

-- [14-09] MySQL (성능 DB)
SET SESSION cte_max_recursion_depth = 200000;
CREATE TABLE key_seq (id CHAR(32) PRIMARY KEY, pad VARCHAR(20) NOT NULL);
CREATE TABLE key_rnd (id CHAR(32) PRIMARY KEY, pad VARCHAR(20) NOT NULL);
INSERT INTO key_seq
WITH RECURSIVE n(i) AS (
    SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 100000)
SELECT LPAD(i, 32, '0'), REPEAT('a', 20) FROM n;
INSERT INTO key_rnd
WITH RECURSIVE n(i) AS (
    SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 100000)
SELECT MD5(i), REPEAT('a', 20) FROM n;
ANALYZE TABLE key_seq, key_rnd;

SELECT table_name, stat_value AS leaf_pages
FROM mysql.innodb_index_stats
WHERE database_name = DATABASE()
  AND table_name IN ('key_seq', 'key_rnd') AND stat_name = 'n_leaf_pages'
ORDER BY table_name DESC;

-- [14-12] MySQL (성능 DB)
CREATE INDEX idx_dup ON rental (tenant_id, station_id);
SELECT redundant_index_name, redundant_index_columns, dominant_index_name
FROM sys.schema_redundant_indexes WHERE table_schema = DATABASE();
DROP INDEX idx_dup ON rental;

-- [14-11] MySQL (성능 DB) (오류 예상)
CREATE TABLE ride_fk LIKE rental;
ALTER TABLE ride_fk DROP INDEX idx_a, DROP INDEX idx_b;
ALTER TABLE ride_fk ADD CONSTRAINT ride_fk_station
    FOREIGN KEY (tenant_id, station_id)
    REFERENCES station (tenant_id, station_id);
SELECT DISTINCT index_name FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'ride_fk'
ORDER BY index_name;

CREATE INDEX idx_wide ON ride_fk
    (tenant_id, station_id, ride_state, started_utc);
SELECT DISTINCT index_name FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'ride_fk'
ORDER BY index_name;

DROP INDEX idx_wide ON ride_fk;

-- [14-15] MySQL (성능 DB)
CREATE TABLE place (
    id      INTEGER PRIMARY KEY,
    name_ko VARCHAR(40) NOT NULL,
    FULLTEXT INDEX ft_name (name_ko) WITH PARSER ngram
);
INSERT INTO place VALUES
    (1, '가람역 1번 출구'), (2, '가람역 4번 출구'),
    (3, '중앙도서관 정문'), (4, '시청 앞'), (5, '공원 북문');
SELECT id, name_ko FROM place
WHERE MATCH(name_ko) AGAINST('도서관' IN BOOLEAN MODE);
SELECT id, name_ko FROM place
WHERE MATCH(name_ko) AGAINST('서관' IN BOOLEAN MODE);

-- [14-16] MySQL (성능 DB)
CREATE TABLE spot (
    id  INTEGER PRIMARY KEY,
    pos POINT NOT NULL SRID 4326,
    SPATIAL INDEX sp_pos (pos)
);
INSERT INTO spot VALUES
  (1, ST_SRID(POINT(127.0276, 37.4979), 4326)),
  (2, ST_SRID(POINT(127.0286, 37.4985), 4326)),
  (3, ST_SRID(POINT(127.1000, 37.5133), 4326));

SET @here = ST_SRID(POINT(127.0276, 37.4979), 4326);
SELECT id, ROUND(ST_Distance_Sphere(pos, @here)) AS meters
FROM spot
WHERE ST_Within(pos, ST_Buffer(@here, 500))
ORDER BY meters;
EXPLAIN SELECT id FROM spot WHERE ST_Within(pos, ST_Buffer(@here, 500));

-- [14-17] MySQL (성능 DB) (변동)
CREATE TABLE ride_single LIKE rental;
ALTER TABLE ride_single DROP INDEX idx_a, DROP INDEX idx_b;
INSERT INTO ride_single SELECT * FROM rental;
CREATE INDEX ix_station ON ride_single (station_id);
CREATE INDEX ix_state   ON ride_single (ride_state);
CREATE INDEX ix_started ON ride_single (started_utc);
ANALYZE TABLE ride_single;

EXPLAIN ANALYZE SELECT SUM(fee_krw) FROM ride_single
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';

EXPLAIN ANALYZE SELECT SUM(fee_krw) FROM rental FORCE INDEX (idx_a)
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';
