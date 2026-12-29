-- 06장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 06   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

-- [06-02] PostgreSQL
CREATE TABLE workshop_bike (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    bike_no     VARCHAR(24) NOT NULL UNIQUE,
    condition_v VARCHAR(10) NOT NULL DEFAULT 'WAITING',
    battery_pct INTEGER,
    CHECK (condition_v IN ('WAITING', 'FIXING', 'DONE'))
);

-- [06-03] 공통
INSERT INTO workshop_bike (bike_no, battery_pct) VALUES ('B17', 80);
INSERT INTO workshop_bike (bike_no, condition_v, battery_pct) VALUES
    ('B18', 'FIXING', 35),
    ('B19', 'WAITING', NULL),
    ('B20', 'DONE', 100);
SELECT id, bike_no, condition_v, battery_pct FROM workshop_bike ORDER BY id;

-- [06-04] 공통 (오류 예상)
INSERT INTO workshop_bike (bike_no, battery_pct)
VALUES ('B21', 50), ('B17', 60), ('B22', 70);
SELECT COUNT(*) AS row_count FROM workshop_bike;

-- [06-06] PostgreSQL
INSERT INTO workshop_bike (bike_no) VALUES ('B23') RETURNING id AS new_id;

-- [06-07] 공통
UPDATE workshop_bike SET condition_v = 'FIXING' WHERE bike_no = 'B17';
UPDATE workshop_bike SET condition_v = 'FIXING' WHERE bike_no = 'B99';

-- [06-08] 공통
UPDATE workshop_bike SET condition_v = 'DONE'
WHERE bike_no = 'B18' AND condition_v = 'FIXING';

UPDATE workshop_bike SET condition_v = 'DONE'
WHERE bike_no = 'B18' AND condition_v = 'FIXING';

-- [06-09] 공통
UPDATE workshop_bike SET condition_v = 'DONE' WHERE bike_no = 'B18';

-- [06-10] 공통
CREATE TABLE swap_test (id INTEGER NOT NULL PRIMARY KEY, a INTEGER, b INTEGER);
INSERT INTO swap_test VALUES (1, 10, 20);
UPDATE swap_test SET a = b, b = a;
SELECT a, b FROM swap_test;

-- [06-14] 공통
CREATE TABLE battery_check (
    bike_no      VARCHAR(24) NOT NULL PRIMARY KEY,
    measured_pct INTEGER NOT NULL
);
INSERT INTO battery_check (bike_no, measured_pct) VALUES
    ('B19', 45), ('B23', 90), ('B99', 10);

-- [06-16] PostgreSQL
BEGIN;
UPDATE workshop_bike AS w
SET battery_pct = c.measured_pct
FROM battery_check AS c
WHERE c.bike_no = w.bike_no;
SELECT bike_no, battery_pct FROM workshop_bike ORDER BY bike_no;
ROLLBACK;

-- [06-11] 공통
SELECT bike_no, condition_v, battery_pct
FROM workshop_bike
WHERE battery_pct < 50 OR battery_pct IS NULL
ORDER BY bike_no;

-- [06-12] 공통
BEGIN;

UPDATE workshop_bike
SET condition_v = 'FIXING'
WHERE (battery_pct < 50 OR battery_pct IS NULL)
  AND condition_v = 'WAITING';

SELECT bike_no, condition_v, battery_pct FROM workshop_bike ORDER BY bike_no;

ROLLBACK;

SELECT bike_no, condition_v FROM workshop_bike
WHERE bike_no IN ('B19', 'B23') ORDER BY bike_no;

-- [06-13] 공통
BEGIN;
DELETE FROM workshop_bike WHERE bike_no = 'B20' AND condition_v = 'DONE' AND battery_pct >= 90;
DELETE FROM workshop_bike WHERE bike_no = 'B18' AND condition_v = 'DONE' AND battery_pct >= 90;
ROLLBACK;
SELECT COUNT(*) AS row_count FROM workshop_bike;
