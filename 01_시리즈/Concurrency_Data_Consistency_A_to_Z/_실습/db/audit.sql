-- 33장: 늦게 도착한 반납, 하루 마감, 보정, 지급 기록, 지갑
DROP TABLE IF EXISTS ride_return;
CREATE TABLE ride_return (
    ride_id VARCHAR(24) PRIMARY KEY,
    returned_at TIMESTAMP(6) NOT NULL,       -- 실제로 반납한 때
    received_at TIMESTAMP(6) NOT NULL,       -- 우리가 알게 된 때
    points INTEGER NOT NULL
);
INSERT INTO ride_return VALUES
    ('R1', '2026-05-18 20:00:00', '2026-05-18 20:00:01', 200),
    ('R2', '2026-05-18 22:10:00', '2026-05-18 22:10:01', 200),
    ('R3', '2026-05-18 23:58:00', '2026-05-19 00:20:00', 200);
DROP TABLE IF EXISTS day_change;
DROP TABLE IF EXISTS day_close;
-- #region close
CREATE TABLE day_close (                     -- 한 번 적으면 고치지 않아요
    day_of DATE PRIMARY KEY,
    as_of TIMESTAMP(6) NOT NULL,             -- 이때까지 받은 것으로 셈
    rides INTEGER NOT NULL,
    points INTEGER NOT NULL
);
CREATE TABLE day_change (                    -- 마감 뒤에 알게 된 것
    day_of DATE NOT NULL,
    ride_id VARCHAR(24) NOT NULL,
    points INTEGER NOT NULL,
    reason VARCHAR(40) NOT NULL,
    PRIMARY KEY (day_of, ride_id, reason)    -- 다시 돌려도 한 번
);
-- #endregion
DROP TABLE IF EXISTS should_pay;
CREATE TABLE should_pay (
    ride_id VARCHAR(24) PRIMARY KEY,
    points INTEGER NOT NULL,
    returned_at TIMESTAMP(6) NOT NULL
);
DROP TABLE IF EXISTS pay_entry;
-- #region entry
CREATE TABLE pay_entry (                     -- 지급과 보정을 쌓는 원장
    entry_key VARCHAR(48) PRIMARY KEY,       -- 같은 일은 한 번만
    ride_id VARCHAR(24) NOT NULL,
    points INTEGER NOT NULL,
    reason VARCHAR(40) NOT NULL
);
-- #endregion
INSERT INTO should_pay VALUES
    ('R1', 200, CURRENT_TIMESTAMP(6) - INTERVAL '3' HOUR),
    ('R2', 200, CURRENT_TIMESTAMP(6) - INTERVAL '3' HOUR),
    ('R3', 200, CURRENT_TIMESTAMP(6) - INTERVAL '3' HOUR),
    ('R4', 200, CURRENT_TIMESTAMP(6) - INTERVAL '1' MINUTE);
INSERT INTO pay_entry VALUES
    ('old-1', 'R1', 200, '지급'), ('old-2', 'R1', 200, '지급'),
    ('old-3', 'R3', 200, '지급');
