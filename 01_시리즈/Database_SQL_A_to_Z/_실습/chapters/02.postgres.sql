-- 02장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 02   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

-- [02-01] 공통
SELECT CASE WHEN 9 < 10     THEN '9가 작다' ELSE '10이 작다' END AS as_number,
       CASE WHEN '9' < '10' THEN '9가 작다' ELSE '10이 작다' END AS as_text;

-- [02-02] 공통 (오류 예상)
CREATE TABLE fee_int (fee_krw INTEGER);
INSERT INTO fee_int (fee_krw) VALUES (2147483647);
INSERT INTO fee_int (fee_krw) VALUES (2147483648);

-- [02-03] 공통
CREATE TABLE money_test (exact_v DECIMAL(10,2), approx_v DOUBLE PRECISION);
INSERT INTO money_test (exact_v, approx_v) VALUES (0.10, 0.10), (0.20, 0.20);
SELECT SUM(exact_v) AS exact_sum, SUM(approx_v) AS approx_sum,
       CASE WHEN SUM(exact_v)  = 0.30 THEN '같다' ELSE '다르다' END
         AS exact_is_030,
       CASE WHEN SUM(approx_v) = 0.30 THEN '같다' ELSE '다르다' END
         AS approx_is_030
FROM money_test;

-- [02-04] 공통
SELECT 7 / 2 AS seven_over_two, 7 / 2.0 AS with_decimal;

-- [02-05] 공통
SELECT CHAR_LENGTH('자전거') AS chars_ko, OCTET_LENGTH('자전거') AS bytes_ko,
       CHAR_LENGTH('🚲') AS chars_emoji, OCTET_LENGTH('🚲') AS bytes_emoji;

-- [02-06] 공통
SELECT CASE WHEN 'Bike' = 'bike' THEN '같다' ELSE '다르다' END AS upper_lower,
       CASE WHEN 'café' = 'cafe' THEN '같다' ELSE '다르다' END AS accent,
       CASE WHEN 'bike' = 'bike ' THEN '같다' ELSE '다르다' END AS trailing_space;

-- [02-07] 공통 (MySQL 오류 예상)
CREATE TABLE coupon (coupon_code VARCHAR(20) NOT NULL UNIQUE);
INSERT INTO coupon (coupon_code) VALUES ('SPRING');
INSERT INTO coupon (coupon_code) VALUES ('spring');

-- [02-08] 공통
SELECT rental_id, ride_state, fee_krw,
       CASE WHEN fee_krw IS NULL THEN '아직 모름'
            WHEN fee_krw = 0     THEN '공짜로 확정'
            ELSE '유료로 확정' END AS meaning
FROM rental
WHERE tenant_id = 'A' AND rental_id IN ('R04', 'R05', 'R06')
ORDER BY rental_id;

-- [02-09] 공통 (오류 예상)
CREATE TABLE ride_memo (
    memo_id  INTEGER NOT NULL PRIMARY KEY,
    rider_id VARCHAR(24) NOT NULL,
    priority INTEGER NOT NULL DEFAULT 0,
    note     VARCHAR(100)
);
INSERT INTO ride_memo (memo_id, rider_id) VALUES (1, 'U1');
INSERT INTO ride_memo (memo_id, rider_id, priority) VALUES (2, 'U1', NULL);
INSERT INTO ride_memo (memo_id) VALUES (3);
SELECT memo_id, rider_id, priority, note FROM ride_memo ORDER BY memo_id;

-- [02-10] 공통
CREATE TABLE round_test (
    label VARCHAR(10), at_utc TIMESTAMP(0), at_utc_ms TIMESTAMP(3)
);
INSERT INTO round_test (label, at_utc, at_utc_ms) VALUES
    ('59.4초', '2026-05-18 14:59:59.4', '2026-05-18 14:59:59.4'),
    ('59.6초', '2026-05-18 14:59:59.6', '2026-05-18 14:59:59.6');
SELECT label, at_utc, at_utc_ms FROM round_test ORDER BY label;

-- [02-12] PostgreSQL
CREATE TABLE clock_test (wall_v TIMESTAMP(0), instant_v TIMESTAMPTZ(0));
SET timezone = 'UTC';
INSERT INTO clock_test VALUES ('2026-05-18 00:00:00', '2026-05-18 00:00:00');
SELECT 'UTC 세션' AS reader, wall_v, instant_v FROM clock_test;
SET timezone = 'Asia/Seoul';
SELECT '서울 세션' AS reader, wall_v, instant_v FROM clock_test;
SET timezone = 'UTC';

-- [02-14] PostgreSQL
SELECT '{"bell": true, "gear": 3, "bell": false}'::json  AS as_json,
       '{"bell": true, "gear": 3, "bell": false}'::jsonb AS as_jsonb;

-- [02-15] 공통 (PostgreSQL 오류 예상)
CREATE TABLE locker (locker_no VARCHAR(10) NOT NULL PRIMARY KEY);
INSERT INTO locker (locker_no) VALUES ('7'), ('07'), ('7번');
SELECT locker_no FROM locker WHERE locker_no = 7 ORDER BY locker_no;

-- [02-16] 공통 (오류 예상)
CREATE TABLE bike_signal (
    tenant_id    VARCHAR(8)   NOT NULL,
    bike_id      VARCHAR(24)  NOT NULL,
    measured_utc TIMESTAMP(3) NOT NULL,
    battery_pct  DECIMAL(4,1) NOT NULL CHECK (battery_pct BETWEEN 0 AND 100),
    lat          DECIMAL(9,6) NOT NULL CHECK (lat BETWEEN -90 AND 90),
    lng          DECIMAL(9,6) NOT NULL CHECK (lng BETWEEN -180 AND 180),
    odometer_m   BIGINT       NOT NULL CHECK (odometer_m >= 0),
    diagnostics  JSON,
    PRIMARY KEY (tenant_id, bike_id, measured_utc)
);
INSERT INTO bike_signal VALUES ('A', 'B17', '2026-12-31 14:59:59.9996', 100.0, 37.566535, 126.977969, 1200, '{"fw": "1.2"}');
INSERT INTO bike_signal VALUES ('A', 'B18', '2026-12-31 14:00:00.000', 100.1, 37.566535, 126.977969, 1200, NULL);
INSERT INTO bike_signal VALUES ('A', 'B19', '2026-12-31 14:00:00.000', 50.0, 91.000000, 126.977969, 1200, NULL);
SELECT bike_id, measured_utc, battery_pct, lat FROM bike_signal;
