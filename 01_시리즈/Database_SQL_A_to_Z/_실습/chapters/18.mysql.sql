-- 18장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql 18   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

USE dbperf;
-- [18-01] 공통 (성능 DB) (변동)
CREATE INDEX rental_list ON rental
    (tenant_id, station_id, ride_state, started_utc, rental_id);
EXPLAIN ANALYZE
SELECT rental_id, started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
ORDER BY started_utc DESC, rental_id DESC
LIMIT 20 OFFSET 0;

EXPLAIN ANALYZE
SELECT rental_id, started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
ORDER BY started_utc DESC, rental_id DESC
LIMIT 20 OFFSET 40000;

-- [18-02] 공통 (성능 DB)
CREATE TABLE feed (
    id          INTEGER PRIMARY KEY,
    started_utc TIMESTAMP NOT NULL,
    note        VARCHAR(200) NOT NULL
);
INSERT INTO feed
WITH RECURSIVE n AS (
    SELECT 1 AS i UNION ALL SELECT i + 1 FROM n WHERE i < 12)
SELECT i, TIMESTAMP '2026-02-01 09:00:00', RPAD('x', 100, 'x') FROM n;

SELECT id FROM feed ORDER BY started_utc DESC LIMIT 4 OFFSET 0;
SELECT id FROM feed ORDER BY started_utc DESC LIMIT 4 OFFSET 4;
SELECT id FROM feed ORDER BY started_utc DESC LIMIT 4 OFFSET 8;

-- [18-03] 공통 (성능 DB)
SELECT id FROM feed ORDER BY started_utc DESC, id DESC LIMIT 4 OFFSET 0;
SELECT id FROM feed ORDER BY started_utc DESC, id DESC LIMIT 4 OFFSET 4;
SELECT id FROM feed ORDER BY started_utc DESC, id DESC LIMIT 4 OFFSET 8;

-- [18-04] MySQL (성능 DB) (변동)
-- 묶음 비교: (a, b) < (?, ?)
EXPLAIN ANALYZE
SELECT rental_id, started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND (started_utc, rental_id) < ('2026-01-08 05:16:00', 'R007316')
ORDER BY started_utc DESC, rental_id DESC
LIMIT 20;

-- OR로 풀기: a < ? OR (a = ? AND b < ?)
EXPLAIN ANALYZE
SELECT rental_id, started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND (started_utc < '2026-01-08 05:16:00'
       OR (started_utc = '2026-01-08 05:16:00' AND rental_id < 'R007316'))
ORDER BY started_utc DESC, rental_id DESC
LIMIT 20;

-- [18-06] 공통 (성능 DB) (변동)
-- 구간 먼저: a <= ? AND (a < ? OR b < ?)
EXPLAIN ANALYZE
SELECT rental_id, started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc <= '2026-01-08 05:16:00'
  AND (started_utc < '2026-01-08 05:16:00' OR rental_id < 'R007316')
ORDER BY started_utc DESC, rental_id DESC
LIMIT 20;

-- [18-07] 공통 (성능 DB)
-- 지금 페이지의 첫 줄이 R037737(2026-02-07 12:16:00)일 때, 이전 페이지의 줄 5개
SELECT rental_id, started_utc
FROM (
    SELECT rental_id, started_utc FROM rental
    WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
      AND started_utc >= '2026-02-07 12:16:00'
      AND (started_utc > '2026-02-07 12:16:00' OR rental_id > 'R037737')
    ORDER BY started_utc ASC, rental_id ASC
    LIMIT 5
) AS previous_page
ORDER BY started_utc DESC, rental_id DESC;

-- [18-08] 공통 (성능 DB) (변동)
EXPLAIN ANALYZE
SELECT COUNT(*) FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED';

EXPLAIN ANALYZE
SELECT rental_id, started_utc, fee_krw, COUNT(*) OVER () AS total_count
FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
ORDER BY started_utc DESC, rental_id DESC
LIMIT 20;

EXPLAIN ANALYZE
SELECT COUNT(*) FROM (
    SELECT 1 AS x FROM rental
    WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
    LIMIT 1001
) AS capped;

-- [18-09] MySQL (성능 DB) (변동)
EXPLAIN ANALYZE
SELECT r.rental_id, r.started_utc, r.fee_krw
FROM (
    SELECT tenant_id, rental_id FROM rental
    WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
    ORDER BY started_utc DESC, rental_id DESC
    LIMIT 20 OFFSET 40000
) AS k
JOIN rental AS r ON r.tenant_id = k.tenant_id AND r.rental_id = k.rental_id
ORDER BY r.started_utc DESC, r.rental_id DESC;

-- [18-10] 공통 (성능 DB)
-- 첫 페이지 19줄의 마지막 두 줄
SELECT rental_id, started_utc FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01 00:00:00'
  AND started_utc <  '2026-02-08 00:00:00'
ORDER BY started_utc DESC, rental_id DESC LIMIT 2 OFFSET 17;

-- 잘못된 다음 페이지: 시각만 비교
SELECT rental_id, started_utc FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01 00:00:00'
  AND started_utc <  '2026-02-07 12:18:00'
ORDER BY started_utc DESC, rental_id DESC LIMIT 3;

-- 올바른 다음 페이지: 시각과 번호를 함께 비교
SELECT rental_id, started_utc FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01 00:00:00'
  AND started_utc <= '2026-02-07 12:18:00'
  AND (started_utc < '2026-02-07 12:18:00' OR rental_id < 'R037739')
ORDER BY started_utc DESC, rental_id DESC LIMIT 3;

-- [18-11] 공통 (성능 DB)
SELECT rental_id, started_utc FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01 00:00:00'
  AND started_utc <= '2026-02-07 12:18:00'
  AND (started_utc < '2026-02-07 12:18:00' OR rental_id < 'R037738')
ORDER BY started_utc DESC, rental_id DESC
LIMIT 20;

-- [18-12] 공통 (성능 DB)
WITH target AS (
    SELECT rental_id, started_utc FROM rental
    WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
      AND started_utc >= '2026-02-01 00:00:00'
      AND started_utc <  '2026-02-08 00:00:00'
), page1 AS (
    SELECT rental_id, ROW_NUMBER() OVER
           (ORDER BY started_utc DESC, rental_id DESC) AS pos
    FROM target ORDER BY started_utc DESC, rental_id DESC LIMIT 20
), page2 AS (
    SELECT rental_id, 20 + ROW_NUMBER() OVER
           (ORDER BY started_utc DESC, rental_id DESC) AS pos
    FROM target
    WHERE started_utc <= '2026-02-07 12:18:00'
      AND (started_utc < '2026-02-07 12:18:00' OR rental_id < 'R037738')
    ORDER BY started_utc DESC, rental_id DESC LIMIT 20
), both_pages AS (
    SELECT rental_id, pos FROM page1
    UNION ALL SELECT rental_id, pos FROM page2
), first40 AS (
    SELECT rental_id, ROW_NUMBER() OVER
           (ORDER BY started_utc DESC, rental_id DESC) AS pos
    FROM target ORDER BY started_utc DESC, rental_id DESC LIMIT 40
)
SELECT (SELECT COUNT(*) FROM both_pages) AS page_rows,
       (SELECT COUNT(*) FROM (SELECT * FROM both_pages
           EXCEPT ALL SELECT * FROM first40) AS a) AS only_pages,
       (SELECT COUNT(*) FROM (SELECT * FROM first40
           EXCEPT ALL SELECT * FROM both_pages) AS b) AS only_first40;
