-- 28장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 28   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

-- [28-01] 공통
CREATE TABLE daily_stats (
    tenant_id  VARCHAR(8) NOT NULL,
    kst_date   DATE NOT NULL,
    station_id VARCHAR(8) NOT NULL,
    as_of_utc  TIMESTAMP(0) NOT NULL,       -- 언제까지의 데이터로 셌나
    rides      INTEGER NOT NULL,
    riders     INTEGER NOT NULL,
    billed_krw INTEGER NOT NULL,
    paid_krw   INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, kst_date, station_id, as_of_utc),
    FOREIGN KEY (tenant_id, station_id)
        REFERENCES station (tenant_id, station_id)
);

-- [28-01a] 공통
CREATE TABLE stat_day (                    -- 한국 날짜와 그날의 UTC 구간
    kst_date DATE PRIMARY KEY,
    from_utc TIMESTAMP(0) NOT NULL,
    to_utc   TIMESTAMP(0) NOT NULL
);
INSERT INTO stat_day VALUES
    ('2026-05-17', '2026-05-16 15:00:00', '2026-05-17 15:00:00'),
    ('2026-05-18', '2026-05-17 15:00:00', '2026-05-18 15:00:00'),
    ('2026-05-19', '2026-05-18 15:00:00', '2026-05-19 15:00:00'),
    ('2026-05-20', '2026-05-19 15:00:00', '2026-05-20 15:00:00');

-- [28-02] 공통
INSERT INTO daily_stats
WITH target AS (                            -- 셀 대여 고르기: 대여 한 건이 한 줄
    SELECT d.kst_date, r.tenant_id, r.rental_id, r.station_id, r.rider_id, r.fee_krw
    FROM stat_day d
    JOIN rental r ON r.started_utc >= d.from_utc AND r.started_utc < d.to_utc
    WHERE r.ride_state = 'CLOSED'
),
paid AS (                                   -- 결제를 묶기: 이것도 대여 한 건이 한 줄
    SELECT tenant_id, rental_id, SUM(amount_krw) AS paid_krw
    FROM payment_attempt WHERE pay_state = 'CAPTURED'
    GROUP BY tenant_id, rental_id
)
SELECT s.tenant_id, d.kst_date, s.station_id, TIMESTAMP '2026-05-19 00:00:00',
       COUNT(t.rental_id), COUNT(DISTINCT t.rider_id),
       COALESCE(SUM(t.fee_krw), 0), COALESCE(SUM(p.paid_krw), 0)
FROM station s
CROSS JOIN stat_day d                       -- 모든 대여소에 붙이기: 실적이 없어도 줄이 생겨요
LEFT JOIN target t ON t.tenant_id = s.tenant_id
                  AND t.station_id = s.station_id AND t.kst_date = d.kst_date
LEFT JOIN paid p ON p.tenant_id = t.tenant_id AND p.rental_id = t.rental_id
WHERE d.kst_date <= DATE '2026-05-18'
GROUP BY s.tenant_id, d.kst_date, s.station_id;

-- [28-02a] 공통
SELECT station_id, rides, riders, billed_krw, paid_krw,
       billed_krw - paid_krw AS due_krw
FROM daily_stats
WHERE tenant_id = 'A' AND kst_date = DATE '2026-05-18'
ORDER BY station_id;

-- [28-03] 공통
SELECT SUM(rides) AS rides, SUM(billed_krw) AS billed_krw,
       SUM(riders) AS riders_added
FROM daily_stats
WHERE tenant_id = 'A' AND kst_date = DATE '2026-05-18';

SELECT COUNT(DISTINCT r.rider_id) AS riders_real
FROM rental r
JOIN stat_day d ON r.started_utc >= d.from_utc AND r.started_utc < d.to_utc
WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
  AND d.kst_date = DATE '2026-05-18';

-- [28-04] 공통
WITH src AS (
    SELECT 1 AS n, 'rides' AS item, COUNT(*) AS value FROM rental r
    WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
      AND r.started_utc >= '2026-05-17 15:00:00' AND r.started_utc < '2026-05-18 15:00:00'
    UNION ALL
    SELECT 2, 'billed_krw', SUM(r.fee_krw) FROM rental r
    WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
      AND r.started_utc >= '2026-05-17 15:00:00' AND r.started_utc < '2026-05-18 15:00:00'
    UNION ALL
    SELECT 3, 'paid_krw', SUM(p.amount_krw) FROM payment_attempt p
    WHERE p.tenant_id = 'A' AND p.pay_state = 'CAPTURED'
      AND EXISTS (SELECT 1 FROM rental r
                  WHERE r.tenant_id = p.tenant_id AND r.rental_id = p.rental_id
                    AND r.ride_state = 'CLOSED'
                    AND r.started_utc >= '2026-05-17 15:00:00'
                    AND r.started_utc <  '2026-05-18 15:00:00')
),
agg AS (
    SELECT SUM(rides) AS rides, SUM(billed_krw) AS billed_krw, SUM(paid_krw) AS paid_krw
    FROM daily_stats
    WHERE tenant_id = 'A' AND kst_date = DATE '2026-05-18'
)
SELECT src.item, src.value AS from_source,
       CASE src.n WHEN 1 THEN rides WHEN 2 THEN billed_krw ELSE paid_krw END AS from_stats,
       CASE src.n WHEN 1 THEN rides WHEN 2 THEN billed_krw ELSE paid_krw END - src.value AS diff
FROM src CROSS JOIN agg ORDER BY src.n;

-- [28-05] 공통
SELECT station_id, rides, billed_krw FROM daily_stats
WHERE tenant_id = 'A' AND kst_date = DATE '2026-05-18'
EXCEPT
SELECT s.station_id,
       (SELECT COUNT(*) FROM rental r
        WHERE r.tenant_id = s.tenant_id AND r.station_id = s.station_id
          AND r.ride_state = 'CLOSED'
          AND r.started_utc >= '2026-05-17 15:00:00'
          AND r.started_utc <  '2026-05-18 15:00:00'),
       (SELECT COALESCE(SUM(r.fee_krw), 0) FROM rental r
        WHERE r.tenant_id = s.tenant_id AND r.station_id = s.station_id
          AND r.ride_state = 'CLOSED'
          AND r.started_utc >= '2026-05-17 15:00:00'
          AND r.started_utc <  '2026-05-18 15:00:00')
FROM station s WHERE s.tenant_id = 'A';

-- [28-06] 공통
CREATE TABLE pay_ledger (
    tenant_id    VARCHAR(8) NOT NULL,
    entry_id     VARCHAR(8) NOT NULL,
    rental_id    VARCHAR(24) NOT NULL,
    entry_kind   VARCHAR(12) NOT NULL,
    amount_krw   INTEGER NOT NULL,          -- 돌려준 돈과 깎아 준 요금은 음수
    occurred_utc TIMESTAMP(0) NOT NULL,     -- 일이 일어난 때
    recorded_utc TIMESTAMP(0) NOT NULL,     -- 우리 DB에 적힌 때
    PRIMARY KEY (tenant_id, entry_id),
    FOREIGN KEY (tenant_id, rental_id) REFERENCES rental (tenant_id, rental_id),
    CHECK (entry_kind = 'CAPTURE' AND amount_krw > 0
           OR entry_kind IN ('REFUND', 'FEE_ADJUST') AND amount_krw < 0)
);

-- [28-06a] 공통
INSERT INTO pay_ledger VALUES
 ('A','L01','R02','CAPTURE', 600, '2026-05-17 15:20:00', '2026-05-17 15:20:00'),
 ('A','L02','R02','CAPTURE', 400, '2026-05-17 15:21:00', '2026-05-17 15:21:00'),
 ('A','L03','R03','CAPTURE', 1000, '2026-05-18 00:40:00', '2026-05-18 00:40:00'),
 ('A','L04','R04','CAPTURE', 200, '2026-05-18 00:30:00', '2026-05-18 00:30:00'),
 ('A','L05','R04','CAPTURE', 300, '2026-05-18 12:00:00', '2026-05-20 01:10:00'),
 ('A','L06','R03','REFUND', -400, '2026-05-20 02:00:00', '2026-05-20 02:00:00'),
 ('A','L07','R03','FEE_ADJUST', -400, '2026-05-20 02:00:00', '2026-05-20 02:00:00'),
 ('B','L01','R02','CAPTURE', 8000, '2026-05-17 15:30:00', '2026-05-17 15:30:00');

-- [28-07] 공통
WITH asof AS (
    SELECT TIMESTAMP '2026-05-19 00:00:00' AS as_of_utc
    UNION ALL SELECT TIMESTAMP '2026-05-20 01:30:00'
    UNION ALL SELECT TIMESTAMP '2026-05-21 00:00:00'
),
target AS (
    SELECT tenant_id, rental_id, fee_krw FROM rental
    WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
      AND started_utc >= '2026-05-17 15:00:00' AND started_utc < '2026-05-18 15:00:00'
),
moved AS (
    SELECT a.as_of_utc,
           SUM(CASE WHEN l.entry_kind = 'FEE_ADJUST' THEN l.amount_krw ELSE 0 END) AS adjust_krw,
           SUM(CASE WHEN l.entry_kind = 'FEE_ADJUST' THEN 0 ELSE l.amount_krw END) AS paid_krw
    FROM asof a
    JOIN pay_ledger l ON l.recorded_utc <= a.as_of_utc
    JOIN target t ON t.tenant_id = l.tenant_id AND t.rental_id = l.rental_id
    GROUP BY a.as_of_utc
)
SELECT m.as_of_utc, b.fee_krw + m.adjust_krw AS billed_krw, m.paid_krw,
       b.fee_krw + m.adjust_krw - m.paid_krw AS due_krw
FROM moved m CROSS JOIN (SELECT SUM(fee_krw) AS fee_krw FROM target) b
ORDER BY m.as_of_utc;

-- [28-08] 공통
SELECT r.rental_id, r.fee_krw,
       SUM(CASE WHEN l.entry_kind = 'FEE_ADJUST' THEN l.amount_krw
                ELSE 0 END) AS adjust_krw,
       SUM(CASE WHEN l.entry_kind = 'FEE_ADJUST' THEN 0
                ELSE l.amount_krw END) AS paid_krw,
       r.fee_krw - SUM(CASE WHEN l.entry_kind = 'FEE_ADJUST' THEN 0
                            ELSE l.amount_krw END) AS due_without_adjust,
       r.fee_krw - SUM(CASE WHEN l.entry_kind = 'FEE_ADJUST' THEN -l.amount_krw
                            ELSE l.amount_krw END) AS due_krw
FROM rental r
JOIN pay_ledger l ON l.tenant_id = r.tenant_id AND l.rental_id = r.rental_id
WHERE r.tenant_id = 'A' AND r.rental_id = 'R03'
GROUP BY r.rental_id, r.fee_krw;

-- [28-09] 공통
SELECT d.kst_date, COALESCE(SUM(l.amount_krw), 0) AS cash_krw
FROM stat_day d
LEFT JOIN pay_ledger l
  ON l.occurred_utc >= d.from_utc AND l.occurred_utc < d.to_utc
 AND l.tenant_id = 'A' AND l.entry_kind <> 'FEE_ADJUST'
WHERE d.kst_date >= DATE '2026-05-18'
GROUP BY d.kst_date ORDER BY d.kst_date;

-- [28-10] 공통
SELECT DISTINCT d.kst_date
FROM pay_ledger l
JOIN rental r ON r.tenant_id = l.tenant_id AND r.rental_id = l.rental_id
JOIN stat_day d ON r.started_utc >= d.from_utc AND r.started_utc < d.to_utc
WHERE l.recorded_utc > '2026-05-19 00:00:00'      -- 지난번 집계의 기준 시각
ORDER BY d.kst_date;

-- [28-11] 공통
INSERT INTO daily_stats
WITH target AS (
    SELECT tenant_id, rental_id, station_id, rider_id, fee_krw FROM rental
    WHERE ride_state = 'CLOSED'
      AND started_utc >= '2026-05-17 15:00:00' AND started_utc < '2026-05-18 15:00:00'
),
moved AS (
    SELECT tenant_id, rental_id,
           SUM(CASE WHEN entry_kind = 'FEE_ADJUST' THEN amount_krw ELSE 0 END) AS adjust_krw,
           SUM(CASE WHEN entry_kind = 'FEE_ADJUST' THEN 0 ELSE amount_krw END) AS paid_krw
    FROM pay_ledger WHERE recorded_utc <= '2026-05-21 00:00:00'
    GROUP BY tenant_id, rental_id
)
SELECT s.tenant_id, DATE '2026-05-18', s.station_id, TIMESTAMP '2026-05-21 00:00:00',
       COUNT(t.rental_id), COUNT(DISTINCT t.rider_id),
       COALESCE(SUM(t.fee_krw), 0) + COALESCE(SUM(m.adjust_krw), 0),
       COALESCE(SUM(m.paid_krw), 0)
FROM station s
LEFT JOIN target t ON t.tenant_id = s.tenant_id AND t.station_id = s.station_id
LEFT JOIN moved m ON m.tenant_id = t.tenant_id AND m.rental_id = t.rental_id
GROUP BY s.tenant_id, s.station_id;

-- [28-11a] 공통
SELECT o.station_id, o.billed_krw AS billed_19th, n.billed_krw AS billed_21st,
       o.paid_krw AS paid_19th, n.paid_krw AS paid_21st
FROM daily_stats o
JOIN daily_stats n ON n.tenant_id = o.tenant_id AND n.kst_date = o.kst_date
                  AND n.station_id = o.station_id
WHERE o.tenant_id = 'A' AND o.kst_date = DATE '2026-05-18'
  AND o.as_of_utc = '2026-05-19 00:00:00' AND n.as_of_utc = '2026-05-21 00:00:00'
ORDER BY o.station_id;

-- [28-11b] 공통
SELECT entry_id, rental_id, entry_kind, amount_krw, occurred_utc, recorded_utc
FROM pay_ledger
WHERE tenant_id = 'A'
  AND recorded_utc >  '2026-05-19 00:00:00'
  AND recorded_utc <= '2026-05-21 00:00:00'
ORDER BY entry_id;

-- [28-12] 공통
SELECT s.station_id,
       SUM(CASE WHEN r.ride_state = 'CLOSED' THEN 1 ELSE 0 END) AS rides,
       SUM(CASE WHEN r.ride_state = 'OPEN' THEN 1 ELSE 0 END) AS not_counted_open
FROM station s
LEFT JOIN rental r ON r.tenant_id = s.tenant_id AND r.station_id = s.station_id
                  AND r.started_utc >= '2026-05-17 15:00:00'
                  AND r.started_utc <  '2026-05-18 15:00:00'
WHERE s.tenant_id = 'A'
GROUP BY s.station_id ORDER BY s.station_id;
