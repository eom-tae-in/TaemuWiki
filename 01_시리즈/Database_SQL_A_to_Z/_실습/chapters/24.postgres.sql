-- 24장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 24   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

\c dbperf
-- [24-05] PostgreSQL (성능 DB) (변동)
DROP TABLE IF EXISTS rental_mig;
CREATE TABLE rental_mig (LIKE rental INCLUDING ALL);
INSERT INTO rental_mig SELECT * FROM rental;
SELECT pg_relation_filenode('rental_mig') AS file_id;
ALTER TABLE rental_mig
  ADD COLUMN fee_amount BIGINT, ADD COLUMN currency_code CHAR(3);
SELECT pg_relation_filenode('rental_mig') AS file_id;

-- [24-07] PostgreSQL (성능 DB) (변동)
ALTER TABLE rental_mig ALTER COLUMN fee_krw TYPE BIGINT;
SELECT pg_relation_filenode('rental_mig') AS file_id;

\c dbbike
-- [24-08] PostgreSQL (승인 DB) (오류 예상)
BEGIN;
CREATE INDEX CONCURRENTLY bike_state_idx ON bike (bike_state);
ROLLBACK;

\c dbperf
-- [24-09] 공통 (성능 DB) (MySQL 오류 예상)
INSERT INTO rental_mig (tenant_id, rental_id, station_id, rider_id,
                        started_utc, ride_state, fee_krw)
VALUES ('A', 'R900001', 'S1', 'U1', '2026-05-01 00:00:00', 'CLOSED', 1000);

INSERT INTO rental_mig
VALUES ('A', 'R900002', 'S1', 'U1', '2026-05-01 00:10:00', 'CLOSED', 1000);

SELECT rental_id, fee_krw, fee_amount, currency_code
FROM rental_mig WHERE rental_id >= 'R900000' ORDER BY rental_id;

-- [24-11] PostgreSQL (성능 DB) (한 문장)
CREATE FUNCTION rental_mig_sync() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        NEW.fee_amount := COALESCE(NEW.fee_amount, NEW.fee_krw);
    ELSIF NEW.fee_krw IS DISTINCT FROM OLD.fee_krw THEN
        NEW.fee_amount := NEW.fee_krw;
    END IF;
    IF NEW.fee_amount IS NOT NULL AND NEW.currency_code IS NULL THEN
        NEW.currency_code := 'KRW';
    END IF;
    RETURN NEW;
END $$;

-- [24-12] PostgreSQL (성능 DB)
CREATE TRIGGER rental_mig_sync BEFORE INSERT OR UPDATE ON rental_mig
FOR EACH ROW EXECUTE FUNCTION rental_mig_sync();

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

-- [24-15] PostgreSQL (성능 DB)
ALTER TABLE rental_mig ADD CONSTRAINT rental_mig_fee_ck
CHECK ((ride_state = 'OPEN'
        AND fee_amount IS NULL AND currency_code IS NULL)
    OR (ride_state = 'CLOSED' AND fee_amount >= 0
        AND fee_amount IS NOT NULL AND currency_code IS NOT NULL)) NOT VALID;
SELECT conname, convalidated FROM pg_constraint
WHERE conrelid = 'rental_mig'::regclass AND contype = 'c' ORDER BY conname;
ALTER TABLE rental_mig VALIDATE CONSTRAINT rental_mig_fee_ck;
SELECT conname, convalidated FROM pg_constraint
WHERE conrelid = 'rental_mig'::regclass AND contype = 'c' ORDER BY conname;

-- [24-18] PostgreSQL (성능 DB)
DROP TRIGGER rental_mig_sync ON rental_mig;
DROP FUNCTION rental_mig_sync();
SELECT conname FROM pg_constraint
WHERE conrelid = 'rental_mig'::regclass AND contype = 'c' ORDER BY conname;
ALTER TABLE rental_mig DROP COLUMN fee_krw;
SELECT conname FROM pg_constraint
WHERE conrelid = 'rental_mig'::regclass AND contype = 'c' ORDER BY conname;

-- [24-19] 공통 (성능 DB)
DROP TABLE rental_mig;

\c dblab
-- [24-21] PostgreSQL
CREATE TABLE daily_count (
    tenant_id VARCHAR(8), business_date DATE, rentals INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, business_date));
INSERT INTO daily_count VALUES ('A', '2026-05-18', 5)
ON CONFLICT (tenant_id, business_date) DO UPDATE SET rentals = excluded.rentals;
INSERT INTO daily_count VALUES ('A', '2026-05-18', 6)
ON CONFLICT (tenant_id, business_date) DO UPDATE SET rentals = excluded.rentals;
INSERT INTO daily_count VALUES ('A', '2026-05-18', 6)
ON CONFLICT (tenant_id, business_date) DO UPDATE SET rentals = excluded.rentals;
SELECT * FROM daily_count;
DROP TABLE daily_count;

-- [24-23] PostgreSQL (오류 예상)
INSERT INTO payment_attempt VALUES ('A', 'P98', 'R99', 'CAPTURED', 1000)
ON CONFLICT DO NOTHING;
INSERT INTO payment_attempt VALUES ('A', 'P99', 'R02', 'DONE', 1000)
ON CONFLICT DO NOTHING;
