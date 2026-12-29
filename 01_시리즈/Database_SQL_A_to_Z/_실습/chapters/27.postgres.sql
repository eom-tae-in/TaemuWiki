-- 27장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 27   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

-- [27-01] 공통
SELECT tenant_id, rental_id, rider_id, fee_krw
FROM rental WHERE rental_id = 'R02' ORDER BY tenant_id;

SELECT tenant_id, rental_id, rider_id, fee_krw
FROM rental WHERE tenant_id = 'A' AND rental_id = 'R02';

-- [27-02] 공통
SELECT r.rental_id, SUM(p.amount_krw) AS paid_krw
FROM rental r
JOIN payment_attempt p
  ON p.rental_id = r.rental_id            -- 지역이 빠졌어요
WHERE r.tenant_id = 'A' AND p.pay_state = 'CAPTURED'
GROUP BY r.rental_id ORDER BY r.rental_id;

SELECT r.rental_id, SUM(p.amount_krw) AS paid_krw
FROM rental r
JOIN payment_attempt p
  ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
WHERE r.tenant_id = 'A' AND p.pay_state = 'CAPTURED'
GROUP BY r.rental_id ORDER BY r.rental_id;

-- [27-03] 공통 (오류 예상)
INSERT INTO rental
    (tenant_id, rental_id, station_id, rider_id,
     started_utc, ride_state, fee_krw)
VALUES ('B', 'R90', 'S3', 'U1', '2026-05-18 01:00:00', 'OPEN', NULL);

-- [27-04] 공통
CREATE TABLE station_g (
    station_no INTEGER PRIMARY KEY,       -- 모든 지역에서 하나뿐인 번호
    tenant_id  VARCHAR(8) NOT NULL
);
CREATE TABLE ride_g (
    ride_no    INTEGER PRIMARY KEY,
    tenant_id  VARCHAR(8) NOT NULL,
    station_no INTEGER NOT NULL,
    FOREIGN KEY (station_no) REFERENCES station_g (station_no)
);
INSERT INTO station_g VALUES (1, 'A'), (5, 'B');
INSERT INTO ride_g VALUES (101, 'B', 1);  -- B의 대여가 A의 대여소를 가리켜요

SELECT r.ride_no, r.tenant_id AS ride_tenant, s.tenant_id AS station_tenant
FROM ride_g r JOIN station_g s ON s.station_no = r.station_no;

-- [27-05] 공통 (오류 예상)
ALTER TABLE station_g ADD UNIQUE (tenant_id, station_no);
ALTER TABLE ride_g ADD FOREIGN KEY (tenant_id, station_no)
    REFERENCES station_g (tenant_id, station_no);

DELETE FROM ride_g WHERE ride_no = 101;
ALTER TABLE ride_g ADD FOREIGN KEY (tenant_id, station_no)
    REFERENCES station_g (tenant_id, station_no);
DROP TABLE ride_g;
DROP TABLE station_g;

-- [27-07] PostgreSQL
CREATE USER bike_app      PASSWORD 'lab';
CREATE USER bike_migrator PASSWORD 'lab';

GRANT SELECT                 ON station         TO bike_app;
GRANT SELECT, INSERT, UPDATE ON rental          TO bike_app;
GRANT SELECT, INSERT         ON payment_attempt TO bike_app;

-- 표를 바꾸거나 지울 권리는 소유자에게만 있어요
ALTER TABLE station         OWNER TO bike_migrator;
ALTER TABLE rental          OWNER TO bike_migrator;
ALTER TABLE payment_attempt OWNER TO bike_migrator;

SELECT table_name,
       string_agg(privilege_type, ', ' ORDER BY privilege_type) AS privileges
FROM information_schema.role_table_grants
WHERE grantee = 'bike_app' GROUP BY table_name ORDER BY table_name;

-- [27-08] 공통 (계정 bike_app) (오류 예상)
\connect dblab bike_app
SELECT COUNT(*) AS rentals FROM rental;
DELETE FROM rental WHERE tenant_id = 'B';
DROP TABLE payment_attempt;
\connect dblab postgres

-- [27-09] PostgreSQL
ALTER TABLE rental ENABLE ROW LEVEL SECURITY;
CREATE POLICY only_my_tenant ON rental
    USING (tenant_id = current_setting('app.tenant_id', true));

-- [27-10] PostgreSQL (계정 bike_app) (오류 예상)
\connect dblab bike_app
SELECT COUNT(*) AS before_setting FROM rental;

SELECT set_config('app.tenant_id', 'A', false);
SELECT tenant_id, rental_id, fee_krw FROM rental WHERE rental_id = 'R02';
EXPLAIN (COSTS OFF) SELECT * FROM rental WHERE rental_id = 'R02';

INSERT INTO rental
VALUES ('B', 'R91', 'S1', 'U1', '2026-05-18 01:00:00', 'OPEN', NULL);
\connect dblab postgres

-- [27-11] PostgreSQL (계정 bike_migrator)
\connect dblab bike_migrator
SELECT COUNT(*) AS owner_sees FROM rental;
ALTER TABLE rental FORCE ROW LEVEL SECURITY;
SELECT COUNT(*) AS owner_sees_after_force FROM rental;
\connect dblab postgres

-- [27-12] PostgreSQL
CREATE VIEW daily_rides AS
    SELECT tenant_id, COUNT(*) AS rides FROM rental GROUP BY tenant_id;
GRANT SELECT ON daily_rides TO bike_app;

-- [27-13] PostgreSQL (계정 bike_app)
\connect dblab bike_app
SELECT set_config('app.tenant_id', 'A', false);
SELECT * FROM daily_rides ORDER BY tenant_id;
\connect dblab postgres

-- [27-14] PostgreSQL
ALTER VIEW daily_rides SET (security_invoker = true);

-- [27-15] PostgreSQL (계정 bike_app)
\connect dblab bike_app
SELECT set_config('app.tenant_id', 'A', false);
SELECT * FROM daily_rides ORDER BY tenant_id;
\connect dblab postgres

-- [27-18] 공통
CREATE TABLE rider (
    tenant_id VARCHAR(8) NOT NULL,
    rider_id  VARCHAR(24) NOT NULL,
    phone     VARCHAR(20),
    PRIMARY KEY (tenant_id, rider_id)
);
INSERT INTO rider VALUES                        -- 지어낸 번호예요
    ('A', 'U1', '010-0000-0001'), ('A', 'U2', '010-0000-0002'),
    ('B', 'U1', '010-0000-9001');

CREATE VIEW rider_masked AS
SELECT tenant_id, rider_id, CONCAT('010-****-', RIGHT(phone, 4)) AS phone_masked
FROM rider;

CREATE TABLE access_log (                       -- 다음 절에서 써요
    tenant_id  VARCHAR(8) NOT NULL,
    request_id VARCHAR(40) NOT NULL,
    login_id   VARCHAR(40) NOT NULL,
    action     VARCHAR(20) NOT NULL,
    target_id  VARCHAR(40) NOT NULL,
    at_utc     TIMESTAMP(0) NOT NULL,
    PRIMARY KEY (tenant_id, request_id)
);
GRANT INSERT, SELECT ON access_log TO bike_app; -- 고치거나 지울 권한은 없어요;

-- [27-20] PostgreSQL
ALTER TABLE rental NO FORCE ROW LEVEL SECURITY;  -- 뒤의 실습은 정책 없이 해요
ALTER TABLE rental DISABLE ROW LEVEL SECURITY;
CREATE USER bike_stats PASSWORD 'lab';
GRANT SELECT (tenant_id, station_id, started_utc, ride_state, fee_krw)
    ON rental TO bike_stats;
GRANT SELECT ON rider_masked TO bike_stats;

-- [27-21] 공통 (계정 bike_stats) (오류 예상)
\connect dblab bike_stats
SELECT tenant_id, COUNT(*) AS rides
FROM rental GROUP BY tenant_id ORDER BY tenant_id;
SELECT rider_id FROM rental WHERE rental_id = 'R02';
SELECT * FROM rider_masked ORDER BY tenant_id, rider_id;
\connect dblab postgres

-- [27-22] 공통 (계정 bike_app) (오류 예상)
\connect dblab bike_app
START TRANSACTION;
UPDATE rental SET ride_state = 'CLOSED', fee_krw = 1500
WHERE tenant_id = 'A' AND rental_id = 'R06' AND ride_state = 'OPEN';
INSERT INTO access_log
VALUES ('A', 'req-7001', 'kim@a', 'CLOSE_RENTAL', 'R06', '2026-05-18 07:10:00');
COMMIT;

SELECT login_id, action, target_id, at_utc FROM access_log;
DELETE FROM access_log WHERE request_id = 'req-7001';
\connect dblab postgres

-- [27-23] 공통 (계정 bike_migrator) (오류 예상)
\connect dblab bike_migrator
DELETE FROM rental WHERE tenant_id = 'B';       -- 결제가 남아 있어요

START TRANSACTION;
DELETE FROM payment_attempt WHERE tenant_id = 'B';
DELETE FROM rental          WHERE tenant_id = 'B';
DELETE FROM station         WHERE tenant_id = 'B';
COMMIT;

SELECT tenant_id, COUNT(*) AS rows_left FROM (
    SELECT tenant_id FROM station
    UNION ALL SELECT tenant_id FROM rental
    UNION ALL SELECT tenant_id FROM payment_attempt
) AS t GROUP BY tenant_id ORDER BY tenant_id;
\connect dblab postgres

-- [27-25] PostgreSQL
REASSIGN OWNED BY bike_migrator TO postgres;       -- 표는 남기고 소유자만 바꿔요
DROP OWNED BY bike_app, bike_stats, bike_migrator; -- 받은 권한을 거둬요
DROP USER bike_app, bike_stats, bike_migrator;
