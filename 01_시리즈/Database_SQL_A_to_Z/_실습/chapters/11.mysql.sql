-- 11장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql 11   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

-- [11-01] 공통
CREATE TABLE ride_log (
    ride_id     INTEGER     NOT NULL PRIMARY KEY,
    rider_id    VARCHAR(8)  NOT NULL,
    started_utc TIMESTAMP(0) NOT NULL
);
INSERT INTO ride_log (ride_id, rider_id, started_utc) VALUES
    ( 1, 'U1', '2026-05-17 14:59:59'),
    ( 2, 'U1', '2026-05-17 15:00:00'),
    ( 3, 'U2', '2026-05-18 03:00:00'),
    ( 4, 'U3', '2026-05-18 14:59:59'),
    ( 5, 'U1', '2026-05-18 15:00:00'),
    ( 6, 'U2', '2026-05-19 09:00:00'),
    ( 7, 'U4', '2026-05-20 23:00:00'),
    ( 8, 'U1', '2026-05-21 01:00:00'),
    ( 9, 'U3', '2026-05-22 02:00:00'),
    (10, 'U4', '2026-05-22 03:00:00'),
    (11, 'U5', '2026-05-22 16:00:00');

-- [11-02] MySQL
SELECT CAST(CONVERT_TZ(started_utc, 'UTC', 'Asia/Seoul') AS DATE) AS kst_date,
       COUNT(*) AS ride_count
FROM ride_log
GROUP BY kst_date
ORDER BY kst_date;

-- [11-04] MySQL
CREATE TABLE calendar_day AS
WITH RECURSIVE d (kst_date) AS (
    SELECT CAST('2026-05-17' AS DATE)
    UNION ALL
    SELECT kst_date + INTERVAL 1 DAY FROM d WHERE kst_date < '2026-05-23'
)
SELECT kst_date,
       CAST(kst_date AS DATETIME) - INTERVAL 9 HOUR AS start_utc,
       CAST(kst_date AS DATETIME)
         + INTERVAL 1 DAY - INTERVAL 9 HOUR         AS end_utc
FROM d;
SELECT kst_date, start_utc, end_utc FROM calendar_day ORDER BY kst_date LIMIT 3;

-- [11-06] 공통
SELECT c.kst_date,
       COUNT(l.ride_id)           AS ride_count,
       COUNT(DISTINCT l.rider_id) AS rider_count
FROM calendar_day AS c
LEFT JOIN ride_log AS l
  ON l.started_utc >= c.start_utc
 AND l.started_utc <  c.end_utc
GROUP BY c.kst_date
ORDER BY c.kst_date;

-- [11-07] 공통
WITH daily AS (
    SELECT c.kst_date, COUNT(l.ride_id) AS ride_count
    FROM calendar_day AS c
    LEFT JOIN ride_log AS l
      ON l.started_utc >= c.start_utc AND l.started_utc < c.end_utc
    GROUP BY c.kst_date
)
SELECT kst_date, ride_count,
       LAG(ride_count) OVER w AS prev_count,
       ride_count - LAG(ride_count) OVER w AS diff,
       ROUND(100.0 * (ride_count - LAG(ride_count) OVER w)
             / NULLIF(LAG(ride_count) OVER w, 0), 1) AS change_pct
FROM daily
WINDOW w AS (ORDER BY kst_date)
ORDER BY kst_date;

-- [11-08] 공통
WITH daily AS (
    SELECT c.kst_date, COUNT(l.ride_id) AS ride_count
    FROM calendar_day AS c
    LEFT JOIN ride_log AS l
      ON l.started_utc >= c.start_utc AND l.started_utc < c.end_utc
    GROUP BY c.kst_date
),
only_days_with_rides AS (
    SELECT kst_date,
           ROUND(AVG(ride_count) OVER (
               ORDER BY kst_date
               ROWS BETWEEN 2 PRECEDING AND CURRENT ROW), 2) AS wrong_avg3
    FROM daily
    WHERE ride_count > 0
)
SELECT d.kst_date, d.ride_count,
       ROUND(AVG(d.ride_count) OVER w, 2) AS avg3,
       COUNT(*) OVER w AS days_in_window,
       o.wrong_avg3
FROM daily AS d
LEFT JOIN only_days_with_rides AS o ON o.kst_date = d.kst_date
WINDOW w AS (ORDER BY d.kst_date ROWS BETWEEN 2 PRECEDING AND CURRENT ROW)
ORDER BY d.kst_date;

-- [11-09] 공통
SELECT CAST(CAST('2026-01-31' AS DATE) + INTERVAL '1' MONTH AS DATE)
           AS jan31_plus_1m,
       CAST(CAST('2028-01-31' AS DATE) + INTERVAL '1' MONTH AS DATE)
           AS leap_jan31_plus_1m,
       CAST(CAST('2028-02-29' AS DATE) + INTERVAL '1' YEAR AS DATE)
           AS leap_day_plus_1y,
       CAST(CAST(CAST('2026-01-31' AS DATE) + INTERVAL '1' MONTH AS DATE)
            + INTERVAL '1' MONTH AS DATE)
           AS plus_1m_twice,
       CAST(CAST('2026-01-31' AS DATE) + INTERVAL '2' MONTH AS DATE)
           AS plus_2m;

-- [11-10] 공통
WITH visit AS (          -- 한 줄 = 이용자 한 명이 하루에 한 번이라도 이용한 사실
    SELECT DISTINCT c.kst_date, l.rider_id
    FROM calendar_day AS c
    JOIN ride_log AS l
      ON l.started_utc >= c.start_utc AND l.started_utc < c.end_utc
)
SELECT v.kst_date,
       COUNT(*)              AS riders,
       COUNT(n.rider_id)     AS came_next_day,
       ROUND(100.0 * COUNT(n.rider_id) / NULLIF(COUNT(*), 0), 1) AS next_day_pct
FROM visit AS v
LEFT JOIN visit AS n
  ON n.rider_id = v.rider_id
 AND n.kst_date = CAST(v.kst_date + INTERVAL '1' DAY AS DATE)
GROUP BY v.kst_date
ORDER BY v.kst_date;

-- [11-11] MySQL
WITH visit AS (
    SELECT DISTINCT c.kst_date, l.rider_id
    FROM calendar_day AS c
    JOIN ride_log AS l
      ON l.started_utc >= c.start_utc AND l.started_utc < c.end_utc
),
first_visit AS (
    SELECT rider_id, MIN(kst_date) AS cohort_date FROM visit GROUP BY rider_id
),
gap AS (
    SELECT f.cohort_date, v.rider_id,
           DATEDIFF(v.kst_date, f.cohort_date) AS days_after
    FROM first_visit AS f
    JOIN visit AS v ON v.rider_id = f.rider_id
)
SELECT cohort_date,
       COUNT(DISTINCT rider_id) AS cohort_size,
       COUNT(DISTINCT CASE WHEN days_after = 1
                           THEN rider_id END) AS day1,
       COUNT(DISTINCT CASE WHEN days_after BETWEEN 1 AND 4
                           THEN rider_id END) AS within_4_days
FROM gap
GROUP BY cohort_date
ORDER BY cohort_date;

-- [11-13] 공통
SELECT c.kst_date, COUNT(r.rental_id) AS started_count,
       COALESCE(SUM(r.fee_krw), 0) AS billed_krw
FROM calendar_day AS c
LEFT JOIN rental AS r
  ON r.tenant_id = 'A'
 AND r.started_utc >= c.start_utc AND r.started_utc < c.end_utc
WHERE c.kst_date BETWEEN '2026-05-17' AND '2026-05-19'
GROUP BY c.kst_date
ORDER BY c.kst_date;

-- [11-14] MySQL
WITH visit AS (
    SELECT DISTINCT c.kst_date, l.rider_id
    FROM calendar_day AS c
    JOIN ride_log AS l
      ON l.started_utc >= c.start_utc AND l.started_utc < c.end_utc
),
numbered AS (
    SELECT rider_id, kst_date,
           kst_date - INTERVAL ROW_NUMBER() OVER (
               PARTITION BY rider_id ORDER BY kst_date) DAY AS island
    FROM visit
),
streak AS (
    SELECT rider_id, island, COUNT(*) AS days
    FROM numbered GROUP BY rider_id, island
)
SELECT rider_id, MAX(days) AS longest_streak
FROM streak GROUP BY rider_id ORDER BY rider_id;
