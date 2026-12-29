-- 30장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 30   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

\c dbbike
-- [30-01] 공통 (승인 DB)
-- B17: 트랜잭션으로 묶지 않은 서버가 확보한 뒤 죽었어요
UPDATE bike SET bike_state = 'HELD', version_no = 8
WHERE tenant_id = 'A' AND bike_id = 'B17';
-- B18: 조건 없이 UPDATE해서 두 사람이 모두 승인받았어요
UPDATE bike SET bike_state = 'HELD', version_no = 9
WHERE tenant_id = 'A' AND bike_id = 'B18';
INSERT INTO approval VALUES ('A', 'AP01', 'U1', 'APPROVE', 'k1', 'B18', 8),
                            ('A', 'AP02', 'U2', 'APPROVE', 'k2', 'B18', 9);

-- [30-02] 공통 (승인 DB)
SELECT b.tenant_id, b.bike_id, b.version_no
FROM bike b
WHERE b.bike_state = 'HELD' AND NOT EXISTS (
    SELECT 1 FROM approval a
    WHERE a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id
      AND a.held_version = b.version_no);

-- [30-03] 공통 (승인 DB)
SELECT bike_id, moved, approvals, 2 * approvals - held AS should_be
FROM (
    SELECT b.bike_id, b.version_no - 7 AS moved,
           COUNT(a.approval_id) AS approvals,
           CASE WHEN b.bike_state = 'HELD' THEN 1 ELSE 0 END AS held
    FROM bike b
    LEFT JOIN approval a ON a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id
    GROUP BY b.tenant_id, b.bike_id, b.version_no, b.bike_state
) x
WHERE moved <> 2 * approvals - held
ORDER BY bike_id;

-- [30-04] 공통 (승인 DB)
CREATE TABLE rider_region (
    rider_id VARCHAR(24) NOT NULL, tenant_id VARCHAR(8) NOT NULL,
    PRIMARY KEY (rider_id, tenant_id));
INSERT INTO rider_region VALUES ('U1', 'A'), ('U2', 'A');
INSERT INTO approval VALUES ('B', 'AP03', 'U1', 'APPROVE', 'k3', 'B17', 8);

SELECT a.tenant_id, a.approval_id, a.rider_id
FROM approval a
WHERE NOT EXISTS (SELECT 1 FROM rider_region r
                  WHERE r.rider_id = a.rider_id AND r.tenant_id = a.tenant_id);

-- [30-05] 공통 (승인 DB)
DROP TABLE rider_region;
DELETE FROM approval;
UPDATE bike SET bike_state = 'AVAILABLE', version_no = 7;
