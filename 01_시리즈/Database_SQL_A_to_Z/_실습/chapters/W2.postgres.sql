-- W2장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres W2   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

\c dbdrill
-- [W2-13] 공통 (연습 DB)
BEGIN;
SELECT r.rental_id, r.fee_krw,
       COALESCE(p.paid_krw, 0)             AS paid_krw,
       r.fee_krw - COALESCE(p.paid_krw, 0) AS due_krw
FROM rental r
LEFT JOIN (
    SELECT tenant_id, rental_id, SUM(amount_krw) AS paid_krw
    FROM payment_attempt
    WHERE pay_state = 'CAPTURED'
    GROUP BY tenant_id, rental_id
) p ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
  AND r.fee_krw > COALESCE(p.paid_krw, 0)
ORDER BY due_krw DESC, r.rental_id;
ROLLBACK;

-- [W2-13x] 공통 (연습 DB)
BEGIN;
SELECT r.rental_id, r.fee_krw, p.amount_krw AS paid_krw,
       r.fee_krw - p.amount_krw AS due_krw
FROM rental r
JOIN payment_attempt p
  ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
 AND p.pay_state = 'CAPTURED'
WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
  AND r.fee_krw > p.amount_krw
ORDER BY due_krw DESC, r.rental_id, p.attempt_id;
ROLLBACK;

-- [W2-14] 공통 (연습 DB)
BEGIN;
WITH done AS (
    SELECT tenant_id, rental_id, rider_id, fee_krw
    FROM rental
    WHERE ride_state = 'CLOSED'
      AND started_utc >= '2026-05-17 15:00:00'
      AND started_utc <  '2026-05-18 15:00:00'
), paid AS (
    SELECT tenant_id, rental_id, SUM(amount_krw) AS paid_krw
    FROM payment_attempt
    WHERE pay_state = 'CAPTURED'
    GROUP BY tenant_id, rental_id
)
SELECT t.tenant_id,
       COUNT(d.rental_id)             AS ride_count,
       COUNT(DISTINCT d.rider_id)     AS rider_count,
       COALESCE(SUM(d.fee_krw), 0)    AS billed_krw,
       COALESCE(SUM(p.paid_krw), 0)   AS paid_krw,
       SUM(CASE WHEN d.fee_krw > 0 AND p.rental_id IS NULL
                THEN 1 ELSE 0 END)    AS unpaid_count
FROM (SELECT DISTINCT tenant_id FROM station) t
LEFT JOIN done d ON d.tenant_id = t.tenant_id
LEFT JOIN paid p ON p.tenant_id = d.tenant_id AND p.rental_id = d.rental_id
GROUP BY t.tenant_id
ORDER BY t.tenant_id;
ROLLBACK;

-- [W2-14x] 공통 (연습 DB)
BEGIN;
SELECT r.tenant_id, COUNT(*) AS ride_count,
       COUNT(DISTINCT r.rider_id) AS rider_count,
       SUM(r.fee_krw) AS billed_krw, SUM(p.amount_krw) AS paid_krw
FROM rental r
LEFT JOIN payment_attempt p
  ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
 AND p.pay_state = 'CAPTURED'
WHERE r.ride_state = 'CLOSED'
  AND r.started_utc >= '2026-05-17 15:00:00'
  AND r.started_utc <  '2026-05-18 15:00:00'
GROUP BY r.tenant_id
ORDER BY r.tenant_id;
ROLLBACK;

-- [W2-15] 공통 (연습 DB)
BEGIN;
SELECT rd.tenant_id, rd.rider_id
FROM rider rd
WHERE EXISTS (
        SELECT 1 FROM rental r
        WHERE r.tenant_id = rd.tenant_id AND r.rider_id = rd.rider_id
          AND r.ride_state = 'CLOSED')
  AND NOT EXISTS (
        SELECT 1 FROM rental r
        WHERE r.tenant_id = rd.tenant_id AND r.rider_id = rd.rider_id
          AND r.ride_state = 'CLOSED'
          AND r.fee_krw > (SELECT COALESCE(SUM(p.amount_krw), 0)
                           FROM payment_attempt p
                           WHERE p.tenant_id = r.tenant_id
                             AND p.rental_id = r.rental_id
                             AND p.pay_state = 'CAPTURED'))
ORDER BY rd.tenant_id, rd.rider_id;
ROLLBACK;

-- [W2-15x] 공통 (연습 DB)
BEGIN;
SELECT rd.tenant_id, rd.rider_id
FROM rider rd
WHERE NOT EXISTS (
        SELECT 1 FROM rental r
        WHERE r.tenant_id = rd.tenant_id AND r.rider_id = rd.rider_id
          AND r.ride_state = 'CLOSED'
          AND r.fee_krw > (SELECT COALESCE(SUM(p.amount_krw), 0)
                           FROM payment_attempt p
                           WHERE p.tenant_id = r.tenant_id
                             AND p.rental_id = r.rental_id
                             AND p.pay_state = 'CAPTURED'))
ORDER BY rd.tenant_id, rd.rider_id;
ROLLBACK;

-- [W2-16] 공통 (연습 DB)
BEGIN;
SELECT COALESCE(o.attempt_id, x.attempt_id) AS attempt_id,
       o.amount_krw AS our_krw, x.amount_krw AS their_krw,
       CASE WHEN x.attempt_id IS NULL THEN '우리만'
            ELSE '금액 다름' END AS diff_kind
FROM payment_attempt o
LEFT JOIN settlement_line x
  ON x.tenant_id = o.tenant_id AND x.attempt_id = o.attempt_id
WHERE o.tenant_id = 'A' AND o.pay_state = 'CAPTURED'
  AND (x.attempt_id IS NULL OR x.amount_krw <> o.amount_krw)
UNION ALL
SELECT x.attempt_id, NULL, x.amount_krw, '결제사만'
FROM settlement_line x
LEFT JOIN payment_attempt o
  ON o.tenant_id = x.tenant_id AND o.attempt_id = x.attempt_id
 AND o.pay_state = 'CAPTURED'
WHERE x.tenant_id = 'A' AND o.attempt_id IS NULL
ORDER BY attempt_id;
ROLLBACK;

-- [W2-16b] PostgreSQL (연습 DB)
BEGIN;
SELECT attempt_id, o.amount_krw AS our_krw, x.amount_krw AS their_krw,
       CASE WHEN x.amount_krw IS NULL THEN '우리만'
            WHEN o.amount_krw IS NULL THEN '결제사만'
            ELSE '금액 다름' END AS diff_kind
FROM (SELECT * FROM payment_attempt
      WHERE tenant_id = 'A' AND pay_state = 'CAPTURED') o
FULL JOIN (SELECT * FROM settlement_line WHERE tenant_id = 'A') x
  USING (tenant_id, attempt_id)
WHERE o.amount_krw IS DISTINCT FROM x.amount_krw
ORDER BY attempt_id;
ROLLBACK;

-- [W2-16x] 공통 (연습 DB)
BEGIN;
SELECT o.attempt_id, o.amount_krw AS our_krw, x.amount_krw AS their_krw
FROM payment_attempt o
LEFT JOIN settlement_line x
  ON x.tenant_id = o.tenant_id AND x.attempt_id = o.attempt_id
WHERE o.tenant_id = 'A' AND o.pay_state = 'CAPTURED'
  AND x.amount_krw <> o.amount_krw
ORDER BY o.attempt_id;
ROLLBACK;

-- [W2-17] 공통 (연습 DB)
BEGIN;
WITH ranked AS (
    SELECT tenant_id, station_id, check_state, checked_utc,
           ROW_NUMBER() OVER (PARTITION BY tenant_id, station_id
                              ORDER BY checked_utc DESC) AS rn
    FROM station_check
)
SELECT s.station_id,
       COALESCE(c.check_state, '점검 없음') AS last_state, c.checked_utc
FROM station s
LEFT JOIN ranked c
  ON c.tenant_id = s.tenant_id AND c.station_id = s.station_id AND c.rn = 1
WHERE s.tenant_id = 'A'
ORDER BY s.station_id;
ROLLBACK;

-- [W2-17x] 공통 (연습 DB)
BEGIN;
SELECT s.station_id, MAX(c.check_state) AS last_state,
       MAX(c.checked_utc) AS checked_utc
FROM station s
LEFT JOIN station_check c
  ON c.tenant_id = s.tenant_id AND c.station_id = s.station_id
WHERE s.tenant_id = 'A'
GROUP BY s.station_id
ORDER BY s.station_id;
ROLLBACK;

-- [W2-18] 공통 (연습 DB)
BEGIN;
SELECT rider_id, rental_id, started_utc,
       LAG(started_utc) OVER (PARTITION BY rider_id
                              ORDER BY started_utc, rental_id) AS prev_utc,
       ROW_NUMBER() OVER (PARTITION BY rider_id
                          ORDER BY started_utc, rental_id) AS nth_ride
FROM rental
WHERE tenant_id = 'A'
ORDER BY rider_id, nth_ride;
ROLLBACK;

-- [W2-18x] 공통 (연습 DB)
BEGIN;
SELECT rider_id, rental_id, started_utc,
       LAG(started_utc) OVER (ORDER BY rider_id, started_utc) AS prev_utc
FROM rental
WHERE tenant_id = 'A'
ORDER BY rider_id, started_utc;
ROLLBACK;

-- [W2-19] 공통 (연습 DB)
BEGIN;
WITH st AS (
    SELECT s.station_id, COALESCE(SUM(r.fee_krw), 0) AS billed_krw
    FROM station s
    LEFT JOIN rental r
      ON r.tenant_id = s.tenant_id AND r.station_id = s.station_id
     AND r.ride_state = 'CLOSED'
    WHERE s.tenant_id = 'A'
    GROUP BY s.station_id
)
SELECT station_id, billed_krw,
       ROUND(100.0 * billed_krw
             / NULLIF(SUM(billed_krw) OVER (), 0), 1) AS share_percent,
       RANK() OVER (ORDER BY billed_krw DESC) AS rk
FROM st
ORDER BY rk, station_id;
ROLLBACK;

-- [W2-19x] 공통 (연습 DB)
BEGIN;
SELECT station_id, SUM(fee_krw) AS billed_krw,
       ROUND(100.0 * SUM(fee_krw) / SUM(SUM(fee_krw)) OVER (), 1) AS share_percent,
       RANK() OVER (ORDER BY SUM(fee_krw) DESC) AS rk
FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
GROUP BY station_id
ORDER BY rk, station_id;
ROLLBACK;

-- [W2-20] 공통 (연습 DB)
BEGIN;
SELECT s.station_id,
       COUNT(CASE WHEN h.kst_hour < 12 THEN 1 END)  AS before_noon,
       COUNT(CASE WHEN h.kst_hour >= 12 AND h.kst_hour < 18 THEN 1 END) AS afternoon,
       COUNT(CASE WHEN h.kst_hour >= 18 THEN 1 END) AS evening,
       COUNT(h.rental_id) AS total
FROM station s
LEFT JOIN (
    SELECT tenant_id, station_id, rental_id,
           EXTRACT(HOUR FROM started_utc + INTERVAL '9' HOUR) AS kst_hour
    FROM rental
) h ON h.tenant_id = s.tenant_id AND h.station_id = s.station_id
WHERE s.tenant_id = 'A'
GROUP BY s.station_id
ORDER BY s.station_id;
ROLLBACK;

-- [W2-20x] 공통 (연습 DB)
BEGIN;
SELECT s.station_id,
       COUNT(CASE WHEN h.kst_hour < 12 THEN 1 END)  AS before_noon,
       COUNT(CASE WHEN h.kst_hour >= 12 AND h.kst_hour < 18 THEN 1 END) AS afternoon,
       COUNT(CASE WHEN h.kst_hour >= 18 THEN 1 END) AS evening,
       COUNT(*) AS total
FROM station s
LEFT JOIN (
    SELECT tenant_id, station_id, rental_id,
           EXTRACT(HOUR FROM started_utc) AS kst_hour
    FROM rental
) h ON h.tenant_id = s.tenant_id AND h.station_id = s.station_id
WHERE s.tenant_id = 'A'
GROUP BY s.station_id
ORDER BY s.station_id;
ROLLBACK;

-- [W2-21] 공통 (연습 DB)
BEGIN;
WITH RECURSIVE cal (kst_date) AS (
    SELECT CAST('2026-05-17' AS DATE)
    UNION ALL
    SELECT CAST(kst_date + INTERVAL '1' DAY AS DATE) FROM cal
    WHERE kst_date < '2026-05-21'
), daily AS (
    SELECT CAST(started_utc + INTERVAL '9' HOUR AS DATE) AS kst_date,
           SUM(fee_krw) AS billed_krw
    FROM rental
    WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
      AND started_utc >= '2026-05-16 15:00:00'
      AND started_utc <  '2026-05-21 15:00:00'
    GROUP BY CAST(started_utc + INTERVAL '9' HOUR AS DATE)
)
SELECT c.kst_date, COALESCE(d.billed_krw, 0) AS billed_krw,
       SUM(COALESCE(d.billed_krw, 0)) OVER (ORDER BY c.kst_date) AS running_krw
FROM cal c
LEFT JOIN daily d ON d.kst_date = c.kst_date
ORDER BY c.kst_date;
ROLLBACK;

-- [W2-21x] 공통 (연습 DB)
BEGIN;
SELECT CAST(started_utc + INTERVAL '9' HOUR AS DATE) AS kst_date,
       SUM(fee_krw) AS billed_krw
FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-05-16 15:00:00'
  AND started_utc <  '2026-05-21 15:00:00'
GROUP BY CAST(started_utc + INTERVAL '9' HOUR AS DATE)
ORDER BY kst_date;
ROLLBACK;

-- [W2-22] 공통 (연습 DB)
BEGIN;
WITH ordered AS (
    SELECT station_id, fee_krw,
           ROW_NUMBER() OVER (PARTITION BY station_id ORDER BY fee_krw) AS rn,
           COUNT(*)     OVER (PARTITION BY station_id)                  AS cnt
    FROM rental
    WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
)
SELECT station_id, MAX(cnt) AS ride_count, ROUND(AVG(fee_krw), 1) AS median_krw
FROM ordered
WHERE rn * 2 BETWEEN cnt AND cnt + 2
GROUP BY station_id
ORDER BY station_id;
ROLLBACK;

-- [W2-22b] PostgreSQL (연습 DB)
BEGIN;
SELECT station_id, COUNT(*) AS ride_count,
       PERCENTILE_CONT(0.5) WITHIN GROUP (ORDER BY fee_krw) AS median_krw
FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
GROUP BY station_id
ORDER BY station_id;
ROLLBACK;

-- [W2-22x] 공통 (연습 DB)
BEGIN;
SELECT station_id, COUNT(*) AS ride_count, ROUND(AVG(fee_krw), 1) AS avg_krw
FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
GROUP BY station_id
ORDER BY station_id;
ROLLBACK;

-- [W2-23] 공통 (연습 DB)
BEGIN;
WITH RECURSIVE tree (rider_id, step_no) AS (
    SELECT rider_id, 0 FROM rider
    WHERE tenant_id = 'A' AND rider_id = 'U1'
    UNION ALL
    SELECT c.rider_id, t.step_no + 1
    FROM tree t
    JOIN rider c ON c.tenant_id = 'A' AND c.invited_by = t.rider_id
    WHERE t.step_no < 10
)
SELECT rider_id, step_no FROM tree WHERE step_no > 0
ORDER BY step_no, rider_id;
ROLLBACK;

-- [W2-23x] 공통 (연습 DB)
BEGIN;
SELECT c.rider_id, 1 AS step_no FROM rider c WHERE c.tenant_id = 'A' AND c.invited_by = 'U1'
UNION ALL
SELECT c2.rider_id, 2 FROM rider c JOIN rider c2 ON c2.tenant_id = 'A' AND c2.invited_by = c.rider_id
WHERE c.tenant_id = 'A' AND c.invited_by = 'U1'
UNION ALL
SELECT c3.rider_id, 3 FROM rider c JOIN rider c2 ON c2.tenant_id = 'A' AND c2.invited_by = c.rider_id
JOIN rider c3 ON c3.tenant_id = 'A' AND c3.invited_by = c2.rider_id
WHERE c.tenant_id = 'A' AND c.invited_by = 'U1'
ORDER BY step_no, rider_id;
ROLLBACK;

-- [W2-24] 공통 (연습 DB)
BEGIN;
WITH marked AS (
    SELECT tenant_id, station_id, checked_utc, check_state,
           ROW_NUMBER() OVER (PARTITION BY tenant_id, station_id
                              ORDER BY checked_utc)
         - ROW_NUMBER() OVER (PARTITION BY tenant_id, station_id, check_state
                              ORDER BY checked_utc) AS grp
    FROM station_check
)
SELECT tenant_id, station_id, MIN(checked_utc) AS first_down,
       MAX(checked_utc) AS last_down, COUNT(*) AS checks
FROM marked
WHERE check_state = 'DOWN'
GROUP BY tenant_id, station_id, grp
ORDER BY tenant_id, station_id, first_down;
ROLLBACK;

-- [W2-24x] 공통 (연습 DB)
BEGIN;
SELECT tenant_id, station_id, MIN(checked_utc) AS first_down,
       MAX(checked_utc) AS last_down, COUNT(*) AS checks
FROM station_check
WHERE check_state = 'DOWN'
GROUP BY tenant_id, station_id
ORDER BY tenant_id, station_id;
ROLLBACK;
