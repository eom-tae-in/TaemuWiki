-- 공통 실습 C: 대여 100,000건 (PostgreSQL)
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
SELECT CASE WHEN i % 1000 < 800 THEN 'A' ELSE 'B' END,
       'R' || LPAD(i::text, 6, '0'),
       CASE WHEN (i % 1000) % 100 < 60 THEN 'S1' ELSE 'S2' END,
       'U' || (i % 997),
       TIMESTAMP '2026-01-01 00:00:00'
         + (i / 1000) * INTERVAL '1 day'
         + ((i % 1000) / 2) * INTERVAL '120 seconds',
       CASE WHEN i % 10 = 0 THEN 'OPEN' ELSE 'CLOSED' END,
       CASE WHEN i % 10 = 0 THEN NULL ELSE 1000 END
FROM generate_series(0, 99999) AS g(i)
ORDER BY i;

-- 넣은 줄 수를 통계에 먼저 반영해요. 안 하면 VACUUM 뒤에 한 번 더 더해져요
SELECT pg_stat_force_next_flush();
VACUUM (ANALYZE) station;
VACUUM (ANALYZE) rental;
