-- 24장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql 24   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

USE dbperf;
-- [24-04] MySQL (성능 DB)
DROP TABLE IF EXISTS rental_mig;
CREATE TABLE rental_mig LIKE rental;
INSERT INTO rental_mig SELECT * FROM rental;
SELECT space AS file_id, total_row_versions
FROM information_schema.innodb_tables WHERE name = 'dbperf/rental_mig';
ALTER TABLE rental_mig
  ADD COLUMN fee_amount BIGINT, ADD COLUMN currency_code CHAR(3),
  ALGORITHM = INSTANT;
SELECT space AS file_id, total_row_versions
FROM information_schema.innodb_tables WHERE name = 'dbperf/rental_mig';

-- [24-06] MySQL (성능 DB) (오류 예상)
ALTER TABLE rental_mig MODIFY COLUMN fee_krw BIGINT, ALGORITHM = INSTANT;
ALTER TABLE rental_mig MODIFY COLUMN fee_krw BIGINT, ALGORITHM = INPLACE;
ALTER TABLE rental_mig MODIFY COLUMN fee_krw BIGINT;
SELECT space AS file_id, total_row_versions
FROM information_schema.innodb_tables WHERE name = 'dbperf/rental_mig';

-- [24-09] 공통 (성능 DB) (MySQL 오류 예상)
INSERT INTO rental_mig (tenant_id, rental_id, station_id, rider_id,
                        started_utc, ride_state, fee_krw)
VALUES ('A', 'R900001', 'S1', 'U1', '2026-05-01 00:00:00', 'CLOSED', 1000);

INSERT INTO rental_mig
VALUES ('A', 'R900002', 'S1', 'U1', '2026-05-01 00:10:00', 'CLOSED', 1000);

SELECT rental_id, fee_krw, fee_amount, currency_code
FROM rental_mig WHERE rental_id >= 'R900000' ORDER BY rental_id;

-- [24-10] MySQL (성능 DB)
CREATE TRIGGER rental_mig_ins BEFORE INSERT ON rental_mig FOR EACH ROW
SET NEW.fee_amount = COALESCE(NEW.fee_amount, NEW.fee_krw),
    NEW.currency_code = COALESCE(NEW.currency_code,
                                 IF(NEW.fee_krw IS NULL, NULL, 'KRW'));

CREATE TRIGGER rental_mig_upd BEFORE UPDATE ON rental_mig FOR EACH ROW
SET NEW.fee_amount = IF(NEW.fee_krw <=> OLD.fee_krw,
                        NEW.fee_amount, NEW.fee_krw),
    NEW.currency_code = IF(NEW.fee_krw <=> OLD.fee_krw, NEW.currency_code,
                           IF(NEW.fee_krw IS NULL, NULL, 'KRW'));

-- [24-13] 공통 (성능 DB)
INSERT INTO rental_mig (tenant_id, rental_id, station_id, rider_id,
                        started_utc, ride_state, fee_krw)
VALUES ('A', 'R900003', 'S1', 'U1', '2026-05-01 00:20:00', 'OPEN', NULL);
SELECT rental_id, ride_state, fee_krw, fee_amount, currency_code
FROM rental_mig WHERE rental_id = 'R900003';

UPDATE rental_mig SET ride_state = 'CLOSED', fee_krw = 1500
WHERE tenant_id = 'A' AND rental_id = 'R900003';
SELECT rental_id, ride_state, fee_krw, fee_amount, currency_code
FROM rental_mig WHERE rental_id = 'R900003';

-- [24-14] 공통 (성능 DB)
UPDATE rental_mig SET fee_amount = fee_krw, currency_code = 'KRW'
WHERE fee_krw IS NOT NULL AND fee_amount IS NULL;

SELECT COUNT(*) AS all_rows,
       SUM(CASE WHEN fee_krw IS NULL AND fee_amount IS NULL
                 AND currency_code IS NULL THEN 1 ELSE 0 END) AS both_empty,
       SUM(CASE WHEN fee_krw = fee_amount
                 AND currency_code = 'KRW' THEN 1 ELSE 0 END) AS both_same
FROM rental_mig;

SELECT COUNT(*) AS mismatches FROM rental_mig
WHERE NOT (fee_krw IS NULL AND fee_amount IS NULL AND currency_code IS NULL)
  AND NOT (fee_krw IS NOT NULL AND fee_amount IS NOT NULL
           AND fee_krw = fee_amount AND currency_code = 'KRW');

-- [24-16] MySQL (성능 DB) (오류 예상)
ALTER TABLE rental_mig ADD CONSTRAINT rental_mig_fee_ck
CHECK ((ride_state = 'OPEN'
        AND fee_amount IS NULL AND currency_code IS NULL)
    OR (ride_state = 'CLOSED' AND fee_amount >= 0
        AND fee_amount IS NOT NULL AND currency_code IS NOT NULL)),
ALGORITHM = INPLACE;
ALTER TABLE rental_mig ADD CONSTRAINT rental_mig_fee_ck
CHECK ((ride_state = 'OPEN'
        AND fee_amount IS NULL AND currency_code IS NULL)
    OR (ride_state = 'CLOSED' AND fee_amount >= 0
        AND fee_amount IS NOT NULL AND currency_code IS NOT NULL));

-- [24-17] MySQL (성능 DB) (오류 예상)
DROP TRIGGER rental_mig_ins;
DROP TRIGGER rental_mig_upd;
ALTER TABLE rental_mig DROP COLUMN fee_krw;
SELECT constraint_name FROM information_schema.table_constraints
WHERE table_schema = 'dbperf' AND table_name = 'rental_mig'
  AND constraint_type = 'CHECK'
ORDER BY constraint_name;

-- [24-19] 공통 (성능 DB)
DROP TABLE rental_mig;

USE dblab;
-- [24-20] MySQL
CREATE TABLE daily_count (
    tenant_id VARCHAR(8), business_date DATE, rentals INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, business_date));
INSERT INTO daily_count VALUES ('A', '2026-05-18', 5) AS new
ON DUPLICATE KEY UPDATE rentals = new.rentals;
INSERT INTO daily_count VALUES ('A', '2026-05-18', 6) AS new
ON DUPLICATE KEY UPDATE rentals = new.rentals;
INSERT INTO daily_count VALUES ('A', '2026-05-18', 6) AS new
ON DUPLICATE KEY UPDATE rentals = new.rentals;
SELECT * FROM daily_count;
DROP TABLE daily_count;

-- [24-22] MySQL
INSERT IGNORE INTO payment_attempt VALUES ('A', 'P98', 'R99', 'CAPTURED', 1000);
INSERT IGNORE INTO payment_attempt VALUES ('A', 'P99', 'R02', 'DONE', 1000);
SELECT COUNT(*) AS saved FROM payment_attempt WHERE attempt_id IN ('P98', 'P99');
