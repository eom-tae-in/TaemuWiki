-- 26장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql 26   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

USE dbperf;
-- [26-01] MySQL (성능 DB) (오류 예상)
CREATE TABLE ride_p (
    tenant_id   VARCHAR(8)  NOT NULL,
    rental_id   VARCHAR(24) NOT NULL,
    started_utc DATETIME    NOT NULL,
    PRIMARY KEY (tenant_id, rental_id)
) PARTITION BY RANGE COLUMNS (started_utc) (
    PARTITION p01 VALUES LESS THAN ('2026-02-01')
);

-- [26-02] MySQL (성능 DB) (변동)
CREATE TABLE ride_p (
    tenant_id   VARCHAR(8)  NOT NULL,
    rental_id   VARCHAR(24) NOT NULL,
    station_id  VARCHAR(8)  NOT NULL,
    started_utc DATETIME    NOT NULL,
    ride_state  VARCHAR(10) NOT NULL,
    fee_krw     INTEGER,
    PRIMARY KEY (tenant_id, rental_id, started_utc)
) PARTITION BY RANGE COLUMNS (started_utc) (
    PARTITION p01 VALUES LESS THAN ('2026-02-01'),
    PARTITION p02 VALUES LESS THAN ('2026-03-01'),
    PARTITION p03 VALUES LESS THAN ('2026-04-01'),
    PARTITION p04 VALUES LESS THAN ('2026-05-01')
);
INSERT INTO ride_p
SELECT tenant_id, rental_id, station_id, started_utc, ride_state, fee_krw
FROM rental;
ANALYZE TABLE ride_p;

-- 열을 그대로 비교
EXPLAIN SELECT COUNT(*) FROM ride_p
WHERE started_utc >= '2026-03-01' AND started_utc < '2026-03-08';
-- 열을 함수로 감쌈
EXPLAIN SELECT COUNT(*) FROM ride_p
WHERE DATE_FORMAT(started_utc, '%Y-%m') = '2026-03';

-- [26-04] MySQL (성능 DB)
SELECT name, file_size FROM information_schema.innodb_tablespaces
WHERE name LIKE 'dbperf/ride\_p#%' ORDER BY name;
ALTER TABLE ride_p DROP PARTITION p01;
SELECT name, file_size FROM information_schema.innodb_tablespaces
WHERE name LIKE 'dbperf/ride\_p#%' ORDER BY name;
SELECT COUNT(*) AS left_rows FROM ride_p;

-- [26-05] MySQL (성능 DB) (오류 예상)
INSERT INTO ride_p
VALUES ('A', 'R999999', 'S1', '2026-05-02', 'OPEN', NULL);
ALTER TABLE ride_p ADD FOREIGN KEY (tenant_id, station_id)
    REFERENCES station (tenant_id, station_id);
EXPLAIN SELECT COUNT(*) FROM ride_p
WHERE tenant_id = 'A' AND rental_id = 'R037759';
DROP TABLE ride_p;

-- [26-07] MySQL (성능 DB)
SELECT MOD(CRC32(tenant_id), 4) AS server_no, COUNT(*) AS rentals
FROM rental GROUP BY server_no ORDER BY server_no;

SELECT MOD(CRC32(CONCAT(tenant_id, rider_id)), 4) AS server_no,
       COUNT(*) AS rentals
FROM rental GROUP BY server_no ORDER BY server_no;

-- [26-08] MySQL (성능 DB)
SELECT COUNT(*) AS total,
       SUM(MOD(CRC32(rental_id), 4) <> MOD(CRC32(rental_id), 5))
           AS moved_by_modulo
FROM rental WHERE tenant_id = 'A';

SELECT COUNT(*) AS total,
       SUM(MOD(FLOOR(slot / 4), 5) = 0) AS moved_by_slot
FROM (
    SELECT MOD(CRC32(rental_id), 1000) AS slot
    FROM rental WHERE tenant_id = 'A'
) AS s;
