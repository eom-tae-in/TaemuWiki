-- 03장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 03   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

-- [03-01] 공통
CREATE TABLE rental_flat (
    tenant_id     VARCHAR(8)  NOT NULL,
    rental_id     VARCHAR(24) NOT NULL,
    rider_id      VARCHAR(24) NOT NULL,
    station_id    VARCHAR(8)  NOT NULL,
    station_name  VARCHAR(40) NOT NULL,
    district_code VARCHAR(8)  NOT NULL,
    district_name VARCHAR(40) NOT NULL,
    PRIMARY KEY (tenant_id, rental_id)
);
INSERT INTO rental_flat VALUES
    ('A', 'R02', 'U1', 'S1', '가람역', 'D1', '가람동'),
    ('A', 'R03', 'U2', 'S1', '가람역', 'D1', '가람동'),
    ('A', 'R04', 'U1', 'S2', '도서관', 'D1', '가람동'),
    ('A', 'R05', 'U3', 'S2', '도서관', 'D1', '가람동');

-- [03-02] 공통
UPDATE rental_flat SET station_name = '가람중앙역'
WHERE tenant_id = 'A' AND rental_id = 'R02';

SELECT station_id, station_name, COUNT(*) AS row_count
FROM rental_flat
WHERE tenant_id = 'A'
GROUP BY station_id, station_name
ORDER BY station_id, station_name;

-- [03-03] 공통
CREATE TABLE district_n AS
SELECT DISTINCT tenant_id, district_code, district_name
FROM rental_flat;

CREATE TABLE station_n AS
SELECT DISTINCT tenant_id, station_id, station_name, district_code
FROM rental_flat
WHERE station_name <> '가람중앙역';

CREATE TABLE rental_n AS
SELECT tenant_id, rental_id, rider_id, station_id FROM rental_flat;

SELECT 'district_n' AS table_name, COUNT(*) AS row_count FROM district_n
UNION ALL SELECT 'station_n', COUNT(*) FROM station_n
UNION ALL SELECT 'rental_n',  COUNT(*) FROM rental_n;

-- [03-04] 공통
SELECT r.rental_id, r.rider_id, s.station_id, s.station_name, d.district_name
FROM rental_n AS r
JOIN station_n  AS s ON s.tenant_id = r.tenant_id AND s.station_id = r.station_id
JOIN district_n AS d ON d.tenant_id = s.tenant_id AND d.district_code = s.district_code
ORDER BY r.rental_id;

-- [03-05] 공통
CREATE TABLE who_part AS SELECT tenant_id, rental_id, rider_id FROM rental_n;
CREATE TABLE where_part AS SELECT DISTINCT tenant_id, station_id FROM rental_n;

SELECT w.rental_id, w.rider_id, p.station_id
FROM who_part AS w
JOIN where_part AS p ON p.tenant_id = w.tenant_id
ORDER BY w.rental_id, p.station_id;

-- [03-06] 공통 (오류 예상)
BEGIN;
INSERT INTO rental (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state, fee_krw)
VALUES ('A', 'R02', 'S2', 'U9', '2026-05-18 01:00:00', 'CLOSED', 100);
ROLLBACK;

-- [03-07] 공통 (오류 예상)
BEGIN;
INSERT INTO payment_attempt (tenant_id, attempt_id, rental_id, pay_state, amount_krw)
VALUES ('A', 'P90', 'R99', 'CAPTURED', 100);
ROLLBACK;

-- [03-08] 공통 (오류 예상)
BEGIN;
INSERT INTO rental (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state, fee_krw)
VALUES ('A', 'R91', 'S1', 'U1', '2026-05-18 01:00:00', 'CLOSED', NULL);
ROLLBACK;
BEGIN;
INSERT INTO rental (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state, fee_krw)
VALUES ('A', 'R92', 'S1', 'U1', '2026-05-18 01:00:00', 'CLOSED', -100);
ROLLBACK;

-- [03-09] 공통 (PostgreSQL 오류 예상) (MySQL 오류 예상)
BEGIN;
INSERT INTO rental (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state, fee_krw)
VALUES ('A', 'R92', 'S1', 'U1', '2026-05-18 01:00:00', 'CLOSED', -100);
SELECT COUNT(*) AS rental_count FROM rental;
ROLLBACK;
SELECT COUNT(*) AS rental_count_after FROM rental;

-- [03-11] 공통
CREATE TABLE station_s (
    station_pk INTEGER NOT NULL PRIMARY KEY,
    tenant_id  VARCHAR(8) NOT NULL,
    station_id VARCHAR(8) NOT NULL,
    UNIQUE (tenant_id, station_id)
);
CREATE TABLE rental_s (
    tenant_id  VARCHAR(8)  NOT NULL,
    rental_id  VARCHAR(24) NOT NULL,
    station_pk INTEGER     NOT NULL,
    PRIMARY KEY (tenant_id, rental_id),
    FOREIGN KEY (station_pk) REFERENCES station_s (station_pk)
);
INSERT INTO station_s VALUES (1, 'A', 'S1'), (2, 'B', 'S1');
INSERT INTO rental_s VALUES ('A', 'R02', 2);

SELECT r.tenant_id AS rental_tenant, r.rental_id,
       s.tenant_id AS station_tenant, s.station_id
FROM rental_s AS r JOIN station_s AS s ON s.station_pk = r.station_pk;

-- [03-12] 공통 (오류 예상)
DELETE FROM rental_s;
ALTER TABLE station_s
    ADD CONSTRAINT uq_station_tenant UNIQUE (tenant_id, station_pk);
ALTER TABLE rental_s
    ADD CONSTRAINT fk_rental_station_tenant
    FOREIGN KEY (tenant_id, station_pk)
    REFERENCES station_s (tenant_id, station_pk);
INSERT INTO rental_s VALUES ('A', 'R02', 1);
INSERT INTO rental_s VALUES ('A', 'R03', 2);

-- [03-10] 공통 (오류 예상)
CREATE TABLE rental_loose (
    tenant_id  VARCHAR(8)  NOT NULL,
    rental_id  VARCHAR(24) NOT NULL,
    station_id VARCHAR(8)  NOT NULL,
    PRIMARY KEY (tenant_id, rental_id),
    FOREIGN KEY (station_id) REFERENCES station (station_id)
);
