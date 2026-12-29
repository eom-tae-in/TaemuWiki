-- 08장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql 08   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

-- [08-02] 공통
CREATE VIEW may18_a AS
SELECT tenant_id, rental_id, station_id, rider_id, started_utc, fee_krw
FROM rental
WHERE tenant_id = 'A'
  AND ride_state = 'CLOSED'
  AND started_utc >= '2026-05-17 15:00:00'
  AND started_utc <  '2026-05-18 15:00:00';

SELECT s.station_id, s.name_ko, m.rental_id, m.fee_krw
FROM station AS s
JOIN may18_a AS m
  ON m.tenant_id = s.tenant_id
 AND m.station_id = s.station_id
ORDER BY s.station_id, m.rental_id;

-- [08-01] 공통
SELECT s.station_id, st.pay_state
FROM station AS s
CROSS JOIN (SELECT 'CAPTURED' AS pay_state UNION ALL SELECT 'FAILED') AS st
WHERE s.tenant_id = 'A'
ORDER BY s.station_id, st.pay_state;

-- [08-03] 공통
SELECT s.station_id, s.name_ko, m.rental_id, m.fee_krw
FROM station AS s
LEFT JOIN may18_a AS m
  ON m.tenant_id = s.tenant_id
 AND m.station_id = s.station_id
WHERE s.tenant_id = 'A'
ORDER BY s.station_id, m.rental_id;

-- [08-04] 공통
SELECT s.station_id,
       COUNT(*)           AS count_star,
       COUNT(m.rental_id) AS count_rental,
       SUM(m.fee_krw)     AS sum_raw,
       COALESCE(SUM(m.fee_krw), 0) AS billed_krw
FROM station AS s
LEFT JOIN may18_a AS m
  ON m.tenant_id = s.tenant_id
 AND m.station_id = s.station_id
WHERE s.tenant_id = 'A'
GROUP BY s.station_id
ORDER BY s.station_id;

-- [08-05] 공통
SELECT s.station_id, r.rental_id, r.ride_state
FROM station AS s
LEFT JOIN rental AS r
  ON r.tenant_id = s.tenant_id
 AND r.station_id = s.station_id
 AND r.ride_state = 'CLOSED'
WHERE s.tenant_id = 'A' AND s.station_id IN ('S2', 'S3', 'S4')
ORDER BY s.station_id, r.rental_id;

-- [08-06] 공통
SELECT s.station_id, r.rental_id, r.ride_state
FROM station AS s
LEFT JOIN rental AS r
  ON r.tenant_id = s.tenant_id
 AND r.station_id = s.station_id
WHERE s.tenant_id = 'A' AND s.station_id IN ('S2', 'S3', 'S4')
  AND r.ride_state = 'CLOSED'
ORDER BY s.station_id, r.rental_id;

-- [08-07] 공통
SELECT s.tenant_id AS station_tenant, s.station_id,
       r.tenant_id AS rental_tenant, r.rental_id, r.fee_krw
FROM station AS s
JOIN rental AS r
  ON r.station_id = s.station_id
WHERE s.tenant_id = 'A' AND s.station_id = 'S1'
ORDER BY r.tenant_id, r.rental_id;

-- [08-08] 공통
SELECT p.tenant_id, p.rental_id,
       COUNT(*)          AS captured_count,
       SUM(p.amount_krw) AS paid_krw
FROM payment_attempt AS p
JOIN may18_a AS m
  ON m.tenant_id = p.tenant_id AND m.rental_id = p.rental_id
WHERE p.pay_state = 'CAPTURED'
GROUP BY p.tenant_id, p.rental_id
ORDER BY p.rental_id;

-- [08-09] 공통
SELECT m.rental_id, m.fee_krw,
       COALESCE(paid.paid_krw, 0)             AS paid_krw,
       m.fee_krw - COALESCE(paid.paid_krw, 0) AS due_krw
FROM may18_a AS m
LEFT JOIN (
    SELECT tenant_id, rental_id, SUM(amount_krw) AS paid_krw
    FROM payment_attempt
    WHERE pay_state = 'CAPTURED'
    GROUP BY tenant_id, rental_id
) AS paid
  ON paid.tenant_id = m.tenant_id AND paid.rental_id = m.rental_id
ORDER BY m.rental_id;

-- [08-10] 공통
SELECT s.station_id, s.name_ko,
       COUNT(m.rental_id)              AS ride_count,
       COUNT(DISTINCT m.rider_id)      AS rider_count,
       COALESCE(SUM(m.fee_krw), 0)     AS billed_krw,
       COALESCE(SUM(paid.paid_krw), 0) AS paid_krw,
       COALESCE(SUM(m.fee_krw), 0) - COALESCE(SUM(paid.paid_krw), 0) AS due_krw
FROM station AS s
LEFT JOIN may18_a AS m
  ON m.tenant_id = s.tenant_id AND m.station_id = s.station_id
LEFT JOIN (
    SELECT tenant_id, rental_id, SUM(amount_krw) AS paid_krw
    FROM payment_attempt
    WHERE pay_state = 'CAPTURED'
    GROUP BY tenant_id, rental_id
) AS paid
  ON paid.tenant_id = m.tenant_id AND paid.rental_id = m.rental_id
WHERE s.tenant_id = 'A'
GROUP BY s.tenant_id, s.station_id, s.name_ko
ORDER BY s.station_id;

-- [08-11] 공통
CREATE TABLE ride_note (
    tenant_id VARCHAR(8) NOT NULL,
    note_id   VARCHAR(8) NOT NULL,
    rental_id VARCHAR(24) NOT NULL,
    PRIMARY KEY (tenant_id, note_id)
);
INSERT INTO ride_note (tenant_id, note_id, rental_id) VALUES
    ('A', 'N1', 'R02'), ('A', 'N2', 'R02'), ('A', 'N3', 'R02');

SELECT m.rental_id, COUNT(*) AS line_count,
       SUM(p.amount_krw) AS wrong_paid, COUNT(n.note_id) AS wrong_notes
FROM may18_a AS m
LEFT JOIN payment_attempt AS p
  ON p.tenant_id = m.tenant_id AND p.rental_id = m.rental_id
 AND p.pay_state = 'CAPTURED'
LEFT JOIN ride_note AS n
  ON n.tenant_id = m.tenant_id AND n.rental_id = m.rental_id
WHERE m.rental_id = 'R02'
GROUP BY m.rental_id;

-- [08-12] 공통
CREATE TABLE pg_statement (
    attempt_id VARCHAR(24) NOT NULL PRIMARY KEY,
    amount_krw INTEGER     NOT NULL
);
INSERT INTO pg_statement (attempt_id, amount_krw)
VALUES ('P02', 600), ('P03', 450), ('P77', 900);

-- [08-14] MySQL
SELECT o.attempt_id, o.amount_krw AS ours, x.amount_krw AS theirs
FROM payment_attempt AS o
LEFT JOIN pg_statement AS x ON x.attempt_id = o.attempt_id
WHERE o.tenant_id = 'A' AND o.pay_state = 'CAPTURED'
  AND NOT (o.amount_krw <=> x.amount_krw)
UNION ALL
SELECT x.attempt_id, NULL, x.amount_krw
FROM pg_statement AS x
WHERE NOT EXISTS (
    SELECT 1 FROM payment_attempt AS o
    WHERE o.tenant_id = 'A' AND o.pay_state = 'CAPTURED' AND o.attempt_id = x.attempt_id
)
ORDER BY attempt_id;

-- [08-15] 공통
SELECT a.rider_id, a.rental_id AS first_rental, b.rental_id AS second_rental
FROM may18_a AS a
JOIN may18_a AS b
  ON b.tenant_id = a.tenant_id
 AND b.rider_id = a.rider_id
 AND b.rental_id > a.rental_id
ORDER BY a.rider_id, a.rental_id;

-- [08-16] 공통
SELECT r.rider_id,
       COUNT(*)                        AS ride_count,
       COALESCE(SUM(r.fee_krw), 0)     AS billed_krw,
       COALESCE(SUM(paid.paid_krw), 0) AS paid_krw
FROM rental AS r
LEFT JOIN (
    SELECT tenant_id, rental_id, SUM(amount_krw) AS paid_krw
    FROM payment_attempt
    WHERE pay_state = 'CAPTURED'
    GROUP BY tenant_id, rental_id
) AS paid
  ON paid.tenant_id = r.tenant_id AND paid.rental_id = r.rental_id
WHERE r.tenant_id = 'A'
GROUP BY r.rider_id
ORDER BY r.rider_id;
