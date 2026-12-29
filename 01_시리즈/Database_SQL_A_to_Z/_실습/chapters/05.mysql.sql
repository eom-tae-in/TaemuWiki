-- 05장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql 05   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

-- [05-01] 공통
SELECT COUNT(*) AS all_rows,
       SUM(CASE WHEN fee_krw =  500  THEN 1 ELSE 0 END) AS is_500,
       SUM(CASE WHEN fee_krw <> 500  THEN 1 ELSE 0 END) AS not_500,
       SUM(CASE WHEN fee_krw IS NULL THEN 1 ELSE 0 END) AS unknown_fee
FROM rental
WHERE tenant_id = 'A';

-- [05-02] MySQL
SELECT (NULL AND FALSE) AS null_and_false,
       (NULL AND TRUE)  AS null_and_true,
       (NULL OR TRUE)   AS null_or_true,
       (NULL OR FALSE)  AS null_or_false,
       (NOT NULL)       AS not_null_v,
       (NULL = NULL)    AS null_eq_null;

-- [05-03] 공통
SELECT 'fee_krw = NULL' AS condition_text, COUNT(*) AS found
FROM rental WHERE tenant_id = 'A' AND fee_krw = NULL
UNION ALL
SELECT 'fee_krw IS NULL', COUNT(*)
FROM rental WHERE tenant_id = 'A' AND fee_krw IS NULL;

-- [05-04] 공통
SELECT rental_id, fee_krw,
       fee_krw + 100              AS plus_100,
       COALESCE(fee_krw, 0) + 100 AS as_zero_plus_100
FROM rental
WHERE tenant_id = 'A' AND rental_id IN ('R05', 'R06')
ORDER BY rental_id;

-- [05-05] 공통
SELECT COUNT(*)       AS all_rows,
       COUNT(fee_krw) AS known_fees,
       SUM(fee_krw)   AS total_fee,
       ROUND(AVG(fee_krw), 2)              AS avg_known,
       ROUND(AVG(COALESCE(fee_krw, 0)), 2) AS avg_as_zero
FROM rental
WHERE tenant_id = 'A';

-- [05-06] 공통
SELECT COUNT(*) AS rental_count,
       SUM(fee_krw) AS total_fee,
       MAX(fee_krw) AS max_fee
FROM rental
WHERE tenant_id = 'C';

-- [05-07] 공통
CREATE TABLE inquiry (
    inquiry_id INTEGER NOT NULL PRIMARY KEY,
    tenant_id  VARCHAR(8) NOT NULL,
    rental_id  VARCHAR(24)
);
INSERT INTO inquiry (inquiry_id, tenant_id, rental_id) VALUES
    (1, 'A', 'R02'), (2, 'A', 'R04'), (3, 'A', NULL);

SELECT rental_id
FROM rental
WHERE tenant_id = 'A'
  AND rental_id NOT IN (SELECT rental_id FROM inquiry WHERE tenant_id = 'A')
ORDER BY rental_id;

-- [05-08] 공통
SELECT r.rental_id
FROM rental AS r
WHERE r.tenant_id = 'A'
  AND NOT EXISTS (
      SELECT 1 FROM inquiry AS q
      WHERE q.tenant_id = r.tenant_id AND q.rental_id = r.rental_id
  )
ORDER BY r.rental_id;

-- [05-09] 공통
SELECT 'NOT (fee >= 900)' AS condition_text, COUNT(*) AS found
FROM rental WHERE tenant_id = 'A' AND NOT (fee_krw >= 900)
UNION ALL
SELECT 'fee < 900 OR fee IS NULL', COUNT(*)
FROM rental WHERE tenant_id = 'A' AND (fee_krw < 900 OR fee_krw IS NULL);

-- [05-10] 공통
SELECT rental_id, fee_krw,
       ROUND(CASE rental_id WHEN 'R02' THEN 1000.0 ELSE 0.0 END / NULLIF(fee_krw, 0), 2) AS paid_ratio
FROM rental
WHERE tenant_id = 'A' AND rental_id IN ('R02', 'R05')
ORDER BY rental_id;
