-- 17장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql 17   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

USE dbperf;
-- [17-01] 공통 (성능 DB)
WITH before_fix AS (
    SELECT rental_id, fee_krw FROM rental
    WHERE CAST(started_utc AS DATE) = '2026-02-01'
), after_fix AS (
    SELECT rental_id, fee_krw FROM rental
    WHERE started_utc >= '2026-02-01 00:00:00'
      AND started_utc <  '2026-02-02 00:00:00'
)
SELECT
    (SELECT COUNT(*) FROM before_fix) AS before_rows,
    (SELECT COUNT(*) FROM after_fix)  AS after_rows,
    (SELECT COUNT(*) FROM (SELECT * FROM before_fix
        EXCEPT ALL SELECT * FROM after_fix) AS d1)  AS only_before,
    (SELECT COUNT(*) FROM (SELECT * FROM after_fix
        EXCEPT ALL SELECT * FROM before_fix) AS d2) AS only_after;

-- [17-02] 공통 (성능 DB) (변동)
CREATE INDEX rental_started ON rental (started_utc);
EXPLAIN ANALYZE SELECT COUNT(*) FROM rental
WHERE CAST(started_utc AS DATE) = '2026-02-01';
EXPLAIN ANALYZE SELECT COUNT(*) FROM rental
WHERE started_utc >= '2026-02-01 00:00:00'
  AND started_utc <  '2026-02-02 00:00:00';

-- [17-03] 공통 (성능 DB) (변동)
CREATE INDEX rental_day ON rental ((CAST(started_utc AS DATE)));
EXPLAIN ANALYZE SELECT COUNT(*) FROM rental
WHERE CAST(started_utc AS DATE) = '2026-02-01';

-- [17-04] MySQL (성능 DB) (변동)
DROP INDEX rental_day ON rental;  -- 앞 절의 연습용 인덱스를 지워요

CREATE TABLE locker_log (
    log_id    INTEGER PRIMARY KEY,
    locker_no VARCHAR(10) NOT NULL,
    KEY (locker_no)
);
INSERT INTO locker_log
SELECT ROW_NUMBER() OVER (ORDER BY tenant_id, rental_id),
       CAST(MOD(CAST(SUBSTR(rental_id, 2) AS UNSIGNED), 5000) AS CHAR)
FROM rental;
ANALYZE TABLE locker_log;

EXPLAIN ANALYZE SELECT COUNT(*) FROM locker_log WHERE locker_no = 7;
EXPLAIN ANALYZE SELECT COUNT(*) FROM locker_log WHERE locker_no = '7';

-- [17-05] MySQL (성능 DB)
INSERT INTO locker_log VALUES (200001, '07'), (200002, '7호'), (200003, ' 7');
SELECT locker_no, COUNT(*) AS row_count
FROM locker_log WHERE locker_no = 7
GROUP BY locker_no ORDER BY row_count DESC, locker_no;
SELECT locker_no, COUNT(*) AS row_count
FROM locker_log WHERE locker_no = '7' GROUP BY locker_no;

-- [17-07] MySQL (성능 DB) (변동)
CREATE INDEX rental_rider ON rental (rider_id);
EXPLAIN ANALYZE SELECT COUNT(*) FROM rental WHERE rider_id LIKE 'U25%';
EXPLAIN ANALYZE SELECT COUNT(*) FROM rental WHERE rider_id LIKE '%25';

-- [17-09] MySQL (성능 DB) (변동)
CREATE TABLE calendar (day_utc DATE PRIMARY KEY);
INSERT INTO calendar VALUES
    ('2026-02-01'), ('2026-02-02'), ('2026-02-03'), ('2026-02-04'), ('2026-02-05'), ('2026-02-06'), ('2026-02-07');

-- 대여의 시작 시각에 함수를 씌워요
EXPLAIN ANALYZE
SELECT c.day_utc, COUNT(r.rental_id) AS rental_count
FROM calendar AS c
LEFT JOIN rental AS r ON CAST(r.started_utc AS DATE) = c.day_utc
GROUP BY c.day_utc;

-- 달력 쪽에서 하루의 시작과 끝을 계산해요
EXPLAIN ANALYZE
SELECT c.day_utc, COUNT(r.rental_id) AS rental_count
FROM calendar AS c
LEFT JOIN rental AS r
       ON r.started_utc >= c.day_utc
      AND r.started_utc <  c.day_utc + INTERVAL '1' DAY
GROUP BY c.day_utc;

-- [17-11] 공통 (성능 DB) (변동)
EXPLAIN ANALYZE SELECT rental_id, fee_krw FROM rental
WHERE rider_id = 'U258' OR started_utc = '2026-02-01 00:00:00';
EXPLAIN ANALYZE SELECT rental_id, fee_krw FROM rental
WHERE rider_id = 'U258' OR fee_krw = 777;

-- [17-12] 공통 (성능 DB)
CREATE TABLE memo (tag VARCHAR(10), owner VARCHAR(10));
INSERT INTO memo VALUES
    ('빨강', '민지'), ('빨강', '민지'), ('빨강', '준호'),
    ('파랑', '민지'), ('파랑', NULL), (NULL, '민지');

SELECT 'OR' AS how, COUNT(*) AS row_count
FROM memo WHERE tag = '빨강' OR owner = '민지'
UNION ALL
SELECT 'UNION ALL', COUNT(*) FROM (
    SELECT tag, owner FROM memo WHERE tag = '빨강'
    UNION ALL
    SELECT tag, owner FROM memo WHERE owner = '민지') AS a
UNION ALL
SELECT 'UNION', COUNT(*) FROM (
    SELECT tag, owner FROM memo WHERE tag = '빨강'
    UNION
    SELECT tag, owner FROM memo WHERE owner = '민지') AS b
UNION ALL
SELECT 'NOT으로 제외', COUNT(*) FROM (
    SELECT tag, owner FROM memo WHERE tag = '빨강'
    UNION ALL
    SELECT tag, owner FROM memo
    WHERE owner = '민지' AND tag <> '빨강') AS c
UNION ALL
SELECT 'NULL까지 처리', COUNT(*) FROM (
    SELECT tag, owner FROM memo WHERE tag = '빨강'
    UNION ALL
    SELECT tag, owner FROM memo
    WHERE owner = '민지' AND (tag <> '빨강' OR tag IS NULL)) AS d;

-- [17-13] 공통 (성능 DB) (변동)
EXPLAIN ANALYZE
SELECT s.name_ko, COUNT(*) AS rental_count, SUM(r.fee_krw) AS fee_sum
FROM rental AS r
JOIN station AS s
  ON s.tenant_id = r.tenant_id AND s.station_id = r.station_id
GROUP BY s.tenant_id, s.station_id, s.name_ko;

EXPLAIN ANALYZE
SELECT s.name_ko, g.rental_count, g.fee_sum
FROM (
    SELECT tenant_id, station_id,
           COUNT(*) AS rental_count, SUM(fee_krw) AS fee_sum
    FROM rental
    GROUP BY tenant_id, station_id
) AS g
JOIN station AS s
  ON s.tenant_id = g.tenant_id AND s.station_id = g.station_id;

-- [17-14] 공통 (성능 DB) (변동)
EXPLAIN ANALYZE
SELECT rider_id, COUNT(*) AS ride_count FROM rental
WHERE ride_state = 'CLOSED'
GROUP BY rider_id
HAVING rider_id = 'U258';

-- [17-16] 공통 (성능 DB) (변동)
CREATE INDEX rental_rider_started ON rental (rider_id, started_utc);
EXPLAIN ANALYZE SELECT * FROM rental
WHERE rider_id = 'U258' ORDER BY started_utc DESC;
EXPLAIN ANALYZE SELECT rider_id, started_utc FROM rental
WHERE rider_id = 'U258' ORDER BY started_utc DESC;

-- [17-17] 공통 (성능 DB)
SELECT COUNT(*) AS original  FROM rental WHERE COALESCE(fee_krw, 0) < 500;
SELECT COUNT(*) AS wrong_fix FROM rental WHERE fee_krw < 500;
SELECT COUNT(*) AS right_fix FROM rental
WHERE fee_krw < 500 OR fee_krw IS NULL;

-- [17-18] 공통 (성능 DB)
SELECT COUNT(*) AS kst_day_count FROM rental
WHERE started_utc >= '2026-01-31 15:00:00'
  AND started_utc <  '2026-02-01 15:00:00';

-- [17-19] MySQL (성능 DB) (변동)
SELECT COUNT(*) AS slow_count FROM rental
WHERE CAST(started_utc + INTERVAL 9 HOUR AS DATE) = '2026-02-01';
EXPLAIN ANALYZE SELECT COUNT(*) FROM rental
WHERE started_utc >= '2026-01-31 15:00:00'
  AND started_utc <  '2026-02-01 15:00:00';

-- [17-20] 공통 (성능 DB)
INSERT INTO station VALUES ('A', 'S9', '새 대여소');
SELECT s.name_ko, COUNT(r.rental_id) AS rental_count
FROM station AS s
LEFT JOIN rental AS r
       ON r.tenant_id = s.tenant_id AND r.station_id = s.station_id
      AND r.started_utc >= '2026-02-01' AND r.started_utc < '2026-02-08'
GROUP BY s.tenant_id, s.station_id, s.name_ko
ORDER BY s.tenant_id, s.station_id;
