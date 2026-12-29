-- 23장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 23   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

\c dbbike
-- [23-05] 공통 (승인 DB) (오류 예상)
CREATE TABLE approval_once (
    tenant_id   VARCHAR(8) NOT NULL,
    approval_id VARCHAR(24) NOT NULL,
    rider_id    VARCHAR(24) NOT NULL,
    bike_id     VARCHAR(24) NOT NULL,
    PRIMARY KEY (tenant_id, approval_id),
    UNIQUE (tenant_id, bike_id)
);
INSERT INTO approval_once VALUES ('A', 'AP001', 'U1', 'B17');
-- U1이 반납했고, 이제 U2가 빌려요
INSERT INTO approval_once VALUES ('A', 'AP002', 'U2', 'B17');
DROP TABLE approval_once;

-- [23-06] 공통 (승인 DB)
DELETE FROM approval;
UPDATE bike SET bike_state = 'AVAILABLE', version_no = 7;

BEGIN;
UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
WHERE tenant_id = 'A' AND bike_id = 'B17'
  AND bike_state = 'AVAILABLE' AND version_no = 7;
INSERT INTO approval VALUES ('A', 'AP001', 'U1', 'APPROVE', 'k1', 'B17', 8);
COMMIT;

-- 반납: AP001로 확보한 버전 8일 때만
UPDATE bike SET bike_state = 'AVAILABLE', version_no = version_no + 1
WHERE tenant_id = 'A' AND bike_id = 'B17'
  AND bike_state = 'HELD' AND version_no = 8;

BEGIN;
UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
WHERE tenant_id = 'A' AND bike_id = 'B17'
  AND bike_state = 'AVAILABLE' AND version_no = 9;
INSERT INTO approval VALUES ('A', 'AP002', 'U2', 'APPROVE', 'k5', 'B17', 10);
COMMIT;

SELECT a.approval_id, a.rider_id, a.held_version, b.bike_state, b.version_no,
       CASE WHEN b.bike_state = 'HELD' AND b.version_no = a.held_version
            THEN '유효' ELSE '지난 승인' END AS now_valid
FROM approval AS a
JOIN bike AS b ON b.tenant_id = a.tenant_id AND b.bike_id = a.bike_id
ORDER BY a.approval_id;

-- [23-07] 공통 (승인 DB)
-- 근거 승인이 없는데 확보된 자전거: 0행이어야 해요
SELECT b.tenant_id, b.bike_id FROM bike AS b
WHERE b.bike_state = 'HELD'
  AND NOT EXISTS (SELECT 1 FROM approval AS a
                  WHERE a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id
                    AND a.held_version = b.version_no);

-- 상태가 바뀐 횟수와 승인 횟수: 모두 '일치'여야 해요
SELECT b.tenant_id, b.bike_id, b.version_no - 7 AS transitions,
       COUNT(a.approval_id) AS approvals,
       CASE WHEN b.version_no - 7 = 2 * COUNT(a.approval_id)
                 - CASE WHEN b.bike_state = 'HELD' THEN 1 ELSE 0 END
            THEN '일치' ELSE '불일치' END AS verdict
FROM bike AS b
LEFT JOIN approval AS a
  ON a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id
GROUP BY b.tenant_id, b.bike_id, b.version_no, b.bike_state
ORDER BY b.tenant_id, b.bike_id;

-- [23-08] 공통 (승인 DB) (오류 예상)
CREATE TABLE idempotency_request (
    tenant_id       VARCHAR(8)   NOT NULL,
    rider_id        VARCHAR(24)  NOT NULL,
    operation_name  VARCHAR(16)  NOT NULL,
    idem_key        VARCHAR(64)  NOT NULL,
    input_text      VARCHAR(200) NOT NULL,
    work_state      VARCHAR(12)  NOT NULL,
    attempt_no      INTEGER      NOT NULL,
    lease_until_utc TIMESTAMP(0) NOT NULL,
    result_text     VARCHAR(500),
    PRIMARY KEY (tenant_id, rider_id, operation_name, idem_key),
    CHECK (work_state IN ('PROCESSING', 'DONE')),
    CHECK ((work_state = 'DONE' AND result_text IS NOT NULL)
        OR (work_state = 'PROCESSING' AND result_text IS NULL))
);
-- 첫 요청: 10:00:30까지 내가 처리해요
INSERT INTO idempotency_request
VALUES ('A', 'U1', 'PAY', 'k9', 'rental=R02,amount=1000',
        'PROCESSING', 1, '2026-05-18 10:00:30', NULL);
-- 겹친 요청: 이미 누가 하고 있어요
INSERT INTO idempotency_request
VALUES ('A', 'U1', 'PAY', 'k9', 'rental=R02,amount=1000',
        'PROCESSING', 1, '2026-05-18 10:00:35', NULL);
-- 10:00:20의 재시도: 기한이 남아서 이어받지 못해요
UPDATE idempotency_request
SET attempt_no = 2, lease_until_utc = '2026-05-18 10:00:50'
WHERE tenant_id = 'A' AND rider_id = 'U1'
  AND operation_name = 'PAY' AND idem_key = 'k9'
  AND work_state = 'PROCESSING' AND attempt_no = 1
  AND lease_until_utc < '2026-05-18 10:00:20';
-- 10:00:40의 재시도: 기한이 지나서 이어받아요
UPDATE idempotency_request
SET attempt_no = 2, lease_until_utc = '2026-05-18 10:01:10'
WHERE tenant_id = 'A' AND rider_id = 'U1'
  AND operation_name = 'PAY' AND idem_key = 'k9'
  AND work_state = 'PROCESSING' AND attempt_no = 1
  AND lease_until_utc < '2026-05-18 10:00:40';
-- 죽은 줄 알았던 첫 서버가 뒤늦게 결과를 적으려 해요
UPDATE idempotency_request
SET work_state = 'DONE', result_text = '첫 서버의 결과'
WHERE tenant_id = 'A' AND rider_id = 'U1'
  AND operation_name = 'PAY' AND idem_key = 'k9'
  AND work_state = 'PROCESSING' AND attempt_no = 1;
-- 이어받은 서버가 결과를 적어요
UPDATE idempotency_request
SET work_state = 'DONE', result_text = 'PAID:PG-20260518-77'
WHERE tenant_id = 'A' AND rider_id = 'U1'
  AND operation_name = 'PAY' AND idem_key = 'k9'
  AND work_state = 'PROCESSING' AND attempt_no = 2;
SELECT work_state, attempt_no, result_text FROM idempotency_request;
DROP TABLE idempotency_request;

-- [23-09] 공통 (승인 DB) (오류 예상)
CREATE TABLE coupon_stock (
    coupon_code VARCHAR(10) PRIMARY KEY,
    remaining INTEGER NOT NULL, CHECK (remaining >= 0));
CREATE TABLE coupon_issue (
    coupon_code VARCHAR(10) NOT NULL, rider_id VARCHAR(24) NOT NULL,
    PRIMARY KEY (coupon_code, rider_id));
INSERT INTO coupon_stock VALUES ('SPRING', 1);

BEGIN;
UPDATE coupon_stock SET remaining = remaining - 1
WHERE coupon_code = 'SPRING' AND remaining >= 1;
INSERT INTO coupon_issue VALUES ('SPRING', 'U1');
COMMIT;

-- 같은 사람이 한 번 더 (재고를 하나 채워 두고)
UPDATE coupon_stock SET remaining = 1 WHERE coupon_code = 'SPRING';
BEGIN;
UPDATE coupon_stock SET remaining = remaining - 1
WHERE coupon_code = 'SPRING' AND remaining >= 1;
INSERT INTO coupon_issue VALUES ('SPRING', 'U1');
ROLLBACK;
SELECT remaining, (SELECT COUNT(*) FROM coupon_issue) AS issued
FROM coupon_stock;
DROP TABLE coupon_issue;
DROP TABLE coupon_stock;
