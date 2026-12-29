-- 공통 실습 C: 대여 100,000건 (MySQL)
-- 규칙적인 쏠림과 열 사이의 상관관계가 있는 가상 분포예요.
CREATE TABLE station (
    tenant_id  VARCHAR(8) NOT NULL,
    station_id VARCHAR(8) NOT NULL,
    name_ko    VARCHAR(40) NOT NULL,
    PRIMARY KEY (tenant_id, station_id)
);
CREATE TABLE rental (
    tenant_id   VARCHAR(8) NOT NULL,
    rental_id   VARCHAR(24) NOT NULL,
    station_id  VARCHAR(8) NOT NULL,
    rider_id    VARCHAR(24) NOT NULL,
    started_utc TIMESTAMP(0) NOT NULL,
    ride_state  VARCHAR(10) NOT NULL,
    fee_krw     INTEGER,
    PRIMARY KEY (tenant_id, rental_id),
    FOREIGN KEY (tenant_id, station_id)
        REFERENCES station (tenant_id, station_id),
    CHECK (
        (ride_state = 'OPEN' AND fee_krw IS NULL)
        OR
        (ride_state = 'CLOSED' AND fee_krw IS NOT NULL AND fee_krw >= 0)
    )
);
INSERT INTO station (tenant_id, station_id, name_ko) VALUES
    ('A','S1','가람역'), ('A','S2','도서관'), ('B','S1','강변'), ('B','S2','나루');

INSERT INTO rental (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state, fee_krw)
WITH digit AS (
    SELECT 0 AS n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
    UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9
),
num AS (
    SELECT a.n + b.n*10 + c.n*100 + d.n*1000 + e.n*10000 AS i
    FROM digit a CROSS JOIN digit b CROSS JOIN digit c CROSS JOIN digit d CROSS JOIN digit e
)
SELECT IF(i % 1000 < 800, 'A', 'B'),
       CONCAT('R', LPAD(i, 6, '0')),
       IF((i % 1000) % 100 < 60, 'S1', 'S2'),
       CONCAT('U', i % 997),
       TIMESTAMP '2026-01-01 00:00:00'
         + INTERVAL (i DIV 1000) DAY
         + INTERVAL ((i % 1000) DIV 2) * 120 SECOND,
       IF(i % 10 = 0, 'OPEN', 'CLOSED'),
       IF(i % 10 = 0, NULL, 1000)
FROM num
ORDER BY i;

ANALYZE TABLE station, rental;
