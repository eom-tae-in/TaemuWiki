-- W0장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres W0   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

\c dbdrill
-- [W0-01] 공통 (연습 DB)
BEGIN;
SELECT * FROM station ORDER BY tenant_id, station_id;
ROLLBACK;

-- [W0-02] 공통 (연습 DB)
BEGIN;
SELECT * FROM rental ORDER BY tenant_id, rental_id;
ROLLBACK;

-- [W0-03] 공통 (연습 DB)
BEGIN;
SELECT * FROM payment_attempt ORDER BY tenant_id, attempt_id;
ROLLBACK;

-- [W0-04] 공통 (연습 DB)
BEGIN;
SELECT * FROM rider ORDER BY tenant_id, rider_id;
ROLLBACK;

-- [W0-05] 공통 (연습 DB)
BEGIN;
SELECT * FROM station_check ORDER BY tenant_id, station_id, checked_utc;
ROLLBACK;

-- [W0-06] 공통 (연습 DB)
BEGIN;
SELECT * FROM settlement_line ORDER BY tenant_id, attempt_id;
ROLLBACK;

-- [W0-07] 공통 (연습 DB)
BEGIN;
SELECT * FROM daily_station_total ORDER BY tenant_id, station_id, kst_date;
ROLLBACK;

-- [W0-08] 공통 (연습 DB)
BEGIN;
SELECT * FROM wallet ORDER BY tenant_id, rider_id;
ROLLBACK;

-- [W0-09] 공통 (연습 DB)
BEGIN;
SELECT * FROM wallet_event ORDER BY event_id;
ROLLBACK;

-- [W0-10] 공통 (연습 DB)
BEGIN;
SELECT * FROM repair_job ORDER BY job_id;
ROLLBACK;
