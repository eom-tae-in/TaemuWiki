-- 26장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 26   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

\c dbperf
-- [26-03] PostgreSQL (성능 DB)
CREATE TABLE ride_p (
    LIKE rental, PRIMARY KEY (tenant_id, rental_id, started_utc)
) PARTITION BY RANGE (started_utc);
CREATE TABLE ride_p01 PARTITION OF ride_p
    FOR VALUES FROM ('2026-01-01') TO ('2026-02-01');
CREATE TABLE ride_p02 PARTITION OF ride_p
    FOR VALUES FROM ('2026-02-01') TO ('2026-03-01');
CREATE TABLE ride_p03 PARTITION OF ride_p
    FOR VALUES FROM ('2026-03-01') TO ('2026-04-01');
CREATE TABLE ride_p04 PARTITION OF ride_p
    FOR VALUES FROM ('2026-04-01') TO ('2026-05-01');
INSERT INTO ride_p SELECT * FROM rental;
ANALYZE ride_p;

-- 열을 그대로 비교
EXPLAIN (COSTS OFF) SELECT COUNT(*) FROM ride_p
WHERE started_utc >= '2026-03-01' AND started_utc < '2026-03-08';
-- 열을 함수로 감쌈
EXPLAIN (COSTS OFF) SELECT COUNT(*) FROM ride_p
WHERE to_char(started_utc, 'YYYY-MM') = '2026-03';

-- [26-06] PostgreSQL (성능 DB)
ALTER TABLE ride_p DETACH PARTITION ride_p01;
DROP TABLE ride_p01;
SELECT COUNT(*) AS left_rows FROM ride_p;
ALTER TABLE ride_p ADD FOREIGN KEY (tenant_id, station_id)
    REFERENCES station (tenant_id, station_id);
DROP TABLE ride_p;
