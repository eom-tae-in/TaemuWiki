-- 27장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql 27   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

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

-- [27-06] MySQL
CREATE USER bike_app      IDENTIFIED BY 'lab';   -- 앱이 써요
CREATE USER bike_migrator IDENTIFIED BY 'lab';   -- 배포할 때만 써요

GRANT SELECT                 ON dblab.station         TO bike_app;
GRANT SELECT, INSERT, UPDATE ON dblab.rental          TO bike_app;
GRANT SELECT, INSERT         ON dblab.payment_attempt TO bike_app;
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, DROP, INDEX, REFERENCES
    ON dblab.* TO bike_migrator;

SHOW GRANTS FOR bike_app;

-- [27-08] 공통 (계정 bike_app) (오류 예상)
-- 이 블록은 다른 계정으로 접속해서 실행해요: ./lab.sh as bike_app mysql dblab
-- SELECT COUNT(*) AS rentals FROM rental;
-- DELETE FROM rental WHERE tenant_id = 'B';
-- DROP TABLE payment_attempt;

-- [27-16] MySQL
CREATE TABLE tenant_account (
    account   VARCHAR(32) PRIMARY KEY,
    tenant_id VARCHAR(8) NOT NULL
);
INSERT INTO tenant_account VALUES ('office_a', 'A'), ('office_b', 'B');

CREATE VIEW my_rental AS
SELECT * FROM rental
WHERE tenant_id = (SELECT tenant_id FROM tenant_account
                   WHERE account = SUBSTRING_INDEX(USER(), '@', 1))
WITH CHECK OPTION;

CREATE USER office_a IDENTIFIED BY 'lab';
GRANT SELECT, INSERT, UPDATE ON dblab.my_rental TO office_a;

-- [27-17] MySQL (계정 office_a) (오류 예상)
-- 이 블록은 다른 계정으로 접속해서 실행해요: ./lab.sh as office_a mysql dblab
-- SELECT tenant_id, COUNT(*) AS rides FROM my_rental GROUP BY tenant_id;
-- SELECT COUNT(*) FROM rental;
-- UPDATE my_rental SET tenant_id = 'B' WHERE rental_id = 'R06';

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

-- [27-19] MySQL
CREATE USER bike_stats IDENTIFIED BY 'lab';
GRANT SELECT (tenant_id, station_id, started_utc, ride_state, fee_krw)
    ON rental TO bike_stats;
GRANT SELECT ON rider_masked TO bike_stats;

-- [27-21] 공통 (계정 bike_stats) (오류 예상)
-- 이 블록은 다른 계정으로 접속해서 실행해요: ./lab.sh as bike_stats mysql dblab
-- SELECT tenant_id, COUNT(*) AS rides
-- FROM rental GROUP BY tenant_id ORDER BY tenant_id;
-- SELECT rider_id FROM rental WHERE rental_id = 'R02';
-- SELECT * FROM rider_masked ORDER BY tenant_id, rider_id;

-- [27-22] 공통 (계정 bike_app) (오류 예상)
-- 이 블록은 다른 계정으로 접속해서 실행해요: ./lab.sh as bike_app mysql dblab
-- START TRANSACTION;
-- UPDATE rental SET ride_state = 'CLOSED', fee_krw = 1500
-- WHERE tenant_id = 'A' AND rental_id = 'R06' AND ride_state = 'OPEN';
-- INSERT INTO access_log
-- VALUES ('A', 'req-7001', 'kim@a', 'CLOSE_RENTAL', 'R06', '2026-05-18 07:10:00');
-- COMMIT;
-- 
-- SELECT login_id, action, target_id, at_utc FROM access_log;
-- DELETE FROM access_log WHERE request_id = 'req-7001';

-- [27-23] 공통 (계정 bike_migrator) (오류 예상)
-- 이 블록은 다른 계정으로 접속해서 실행해요: ./lab.sh as bike_migrator mysql dblab
-- DELETE FROM rental WHERE tenant_id = 'B';       -- 결제가 남아 있어요
-- 
-- START TRANSACTION;
-- DELETE FROM payment_attempt WHERE tenant_id = 'B';
-- DELETE FROM rental          WHERE tenant_id = 'B';
-- DELETE FROM station         WHERE tenant_id = 'B';
-- COMMIT;
-- 
-- SELECT tenant_id, COUNT(*) AS rows_left FROM (
--     SELECT tenant_id FROM station
--     UNION ALL SELECT tenant_id FROM rental
--     UNION ALL SELECT tenant_id FROM payment_attempt
-- ) AS t GROUP BY tenant_id ORDER BY tenant_id;

-- [27-24] MySQL
DROP USER bike_app, bike_migrator, bike_stats, office_a;
