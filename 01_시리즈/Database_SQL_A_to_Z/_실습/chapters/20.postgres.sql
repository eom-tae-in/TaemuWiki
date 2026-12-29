-- 20장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 20   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

\c dbbike
-- [20-01] 공통 (승인 DB) (오류 예상)
UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
WHERE tenant_id = 'A' AND bike_id = 'B17' AND bike_state = 'AVAILABLE';

INSERT INTO approval
    (tenant_id, approval_id, rider_id, operation_name, idem_key,
     bike_id, held_version)
VALUES ('A', 'AP001', 'U1', 'APPROVE', 'k1', 'B99', 8);

SELECT bike_id, bike_state, version_no,
       (SELECT COUNT(*) FROM approval AS a
        WHERE a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id
       ) AS approval_count
FROM bike AS b
WHERE tenant_id = 'A' ORDER BY bike_id;

-- [20-02] 공통 (승인 DB) (오류 예상)
-- 먼저 자전거를 원래대로 돌려놓아요
UPDATE bike SET bike_state = 'AVAILABLE', version_no = 7
WHERE tenant_id = 'A' AND bike_id = 'B17';

BEGIN;
UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
WHERE tenant_id = 'A' AND bike_id = 'B17' AND bike_state = 'AVAILABLE';
INSERT INTO approval
    (tenant_id, approval_id, rider_id, operation_name, idem_key,
     bike_id, held_version)
VALUES ('A', 'AP001', 'U1', 'APPROVE', 'k1', 'B99', 8);
ROLLBACK;

SELECT bike_id, bike_state, version_no
FROM bike WHERE tenant_id = 'A' ORDER BY bike_id;
SELECT COUNT(*) AS approval_count FROM approval;

-- [20-03] 공통 (승인 DB)
BEGIN;
UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
WHERE tenant_id = 'A' AND bike_id = 'B17' AND bike_state = 'AVAILABLE';
INSERT INTO approval
    (tenant_id, approval_id, rider_id, operation_name, idem_key,
     bike_id, held_version)
VALUES ('A', 'AP001', 'U1', 'APPROVE', 'k1', 'B17', 8);
COMMIT;

SELECT b.bike_id, b.bike_state, b.version_no, a.approval_id, a.rider_id
FROM bike AS b
LEFT JOIN approval AS a
  ON a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id
WHERE b.tenant_id = 'A' ORDER BY b.bike_id;

-- [20-04] 공통 (승인 DB) (오류 예상)
CREATE TABLE notice (notice_id INTEGER PRIMARY KEY, memo VARCHAR(40) NOT NULL);

BEGIN;
INSERT INTO notice VALUES (1, '첫 번째');
INSERT INTO notice VALUES (1, '번호가 겹쳐요');
INSERT INTO notice VALUES (2, '두 번째');
COMMIT;

SELECT notice_id, memo FROM notice ORDER BY notice_id;

-- [20-05] 공통 (승인 DB) (오류 예상)
DELETE FROM notice;
BEGIN;
INSERT INTO notice VALUES (1, '첫 번째');
SAVEPOINT before_second;
INSERT INTO notice VALUES (1, '번호가 겹쳐요');
ROLLBACK TO SAVEPOINT before_second;
INSERT INTO notice VALUES (3, '세 번째');
COMMIT;

SELECT notice_id, memo FROM notice ORDER BY notice_id;

-- [20-07] PostgreSQL (승인 DB)
DELETE FROM notice;
BEGIN;
INSERT INTO notice VALUES (10, '되돌릴 거예요');
CREATE TABLE ddl_test (id INTEGER PRIMARY KEY);
ROLLBACK;

SELECT notice_id, memo FROM notice;
SELECT COUNT(*) AS table_exists FROM information_schema.tables
WHERE table_schema = 'public' AND table_name = 'ddl_test';

-- [20-08] 공통 (승인 DB) (오류 예상)
BEGIN;
UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
WHERE tenant_id = 'A' AND bike_id = 'B18' AND bike_state = 'AVAILABLE';
INSERT INTO approval
    (tenant_id, approval_id, rider_id, operation_name, idem_key,
     bike_id, held_version)
VALUES ('A', 'AP001', 'U2', 'APPROVE', 'k9', 'B18', 8);
COMMIT;

SELECT bike_state, version_no,
       (SELECT COUNT(*) FROM approval
        WHERE tenant_id = 'A' AND bike_id = 'B18') AS approval_count
FROM bike WHERE tenant_id = 'A' AND bike_id = 'B18';

-- [20-09] 공통 (승인 DB)
DELETE FROM notice;
BEGIN; INSERT INTO notice VALUES (1, 'a');
BEGIN; INSERT INTO notice VALUES (2, 'b'); ROLLBACK;
SELECT COUNT(*) AS double_begin_rows, MIN(notice_id) AS left_id FROM notice;
DELETE FROM notice;
BEGIN; INSERT INTO notice VALUES (1, 'a');
SAVEPOINT s; INSERT INTO notice VALUES (2, 'b');
ROLLBACK TO SAVEPOINT s; ROLLBACK;
SELECT COUNT(*) AS savepoint_rows FROM notice;

-- [20-10] 공통 (승인 DB)
SELECT b.tenant_id, b.bike_id, b.version_no
FROM bike AS b
WHERE b.bike_state = 'HELD'
  AND NOT EXISTS (
      SELECT 1 FROM approval AS a
      WHERE a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id
        AND a.held_version = b.version_no
  );
