-- 12장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql 12   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

-- [12-01] 공통 (오류 예상)
SELEC station_id FROM no_such_table;

-- [12-02] 공통 (오류 예상)
SELECT station_id FROM no_such_table;
SELECT no_such_column FROM station;

-- [12-03] 공통 (PostgreSQL 오류 예상)
SELECT SUM(name_ko) FROM station;

-- [12-05] MySQL
CREATE VIEW closed_a AS
SELECT * FROM rental WHERE tenant_id = 'A' AND ride_state = 'CLOSED';

EXPLAIN SELECT station_id, fee_krw FROM closed_a WHERE fee_krw > 800;
SHOW WARNINGS;

-- [12-07] 공통
WITH joined AS (
    SELECT r.tenant_id, r.fee_krw
    FROM rental AS r
    JOIN station AS s
      ON s.tenant_id = r.tenant_id AND s.station_id = r.station_id
)
SELECT 'join first' AS plan_name,
       (SELECT COUNT(*) FROM rental) AS rental_read,
       (SELECT COUNT(*) FROM joined) AS rows_joined,
       (SELECT COUNT(*) FROM joined
        WHERE tenant_id = 'A' AND fee_krw >= 900) AS rows_out
UNION ALL
SELECT 'filter first',
       (SELECT COUNT(*) FROM rental),
       (SELECT COUNT(*) FROM rental WHERE tenant_id = 'A' AND fee_krw >= 900),
       (SELECT COUNT(*) FROM joined WHERE tenant_id = 'A' AND fee_krw >= 900);

-- [12-08] MySQL
EXPLAIN FORMAT=TREE
SELECT r.rental_id, s.name_ko
FROM rental AS r
JOIN station AS s ON s.tenant_id = r.tenant_id AND s.station_id = r.station_id
WHERE r.tenant_id = 'A' AND r.fee_krw >= 900
ORDER BY r.rental_id;

EXPLAIN FORMAT=TREE
SELECT /*+ JOIN_ORDER(s, r) */ r.rental_id, s.name_ko
FROM rental AS r
JOIN station AS s ON s.tenant_id = r.tenant_id AND s.station_id = r.station_id
WHERE r.tenant_id = 'A' AND r.fee_krw >= 900
ORDER BY r.rental_id;

-- [12-10] MySQL
FLUSH STATUS;
SELECT rental_id, fee_krw FROM rental
WHERE tenant_id = 'A' AND rental_id = 'R03';
SHOW SESSION STATUS WHERE Variable_name IN
    ('Handler_read_key', 'Handler_read_next', 'Handler_read_rnd_next');

FLUSH STATUS;
SELECT COUNT(*) FROM rental WHERE fee_krw > 800;
SHOW SESSION STATUS WHERE Variable_name IN
    ('Handler_read_key', 'Handler_read_next', 'Handler_read_rnd_next');

-- [12-14] MySQL
CREATE TABLE code_book (kind VARCHAR(10), val VARCHAR(10));
INSERT INTO code_book VALUES ('num', '10'), ('txt', 'abc'), ('num', '3');

SELECT val
FROM (SELECT val FROM code_book
      WHERE REPLACE(UPPER(TRIM(kind)), '-', '') = 'NUM') AS only_num
WHERE CAST(val AS SIGNED) > 5;

-- [12-15] 공통
SELECT val
FROM code_book
WHERE CASE WHEN REPLACE(UPPER(TRIM(kind)), '-', '') = 'NUM'
           THEN CAST(val AS DECIMAL(10, 0)) END > 5;
