-- 28~30장(T17, T18): 반납, 보낼 이벤트, 받은 이벤트, 지급 원장, 지갑
DROP TABLE IF EXISTS outbox;
DROP TABLE IF EXISTS ride;
CREATE TABLE ride (
    tenant_id VARCHAR(8) NOT NULL,
    ride_id VARCHAR(24) NOT NULL,
    ride_state VARCHAR(12) NOT NULL,
    version_no INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, ride_id)
);
-- #region outbox
CREATE TABLE outbox (
    event_id VARCHAR(40) PRIMARY KEY,
    tenant_id VARCHAR(8) NOT NULL,
    ride_id VARCHAR(24) NOT NULL,        -- 같은 대여끼리 순서를 지켜요
    version_no INTEGER NOT NULL,         -- 그 대여의 몇 번째 변화인가
    body VARCHAR(400) NOT NULL,
    created_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) NOT NULL,
    sent_at TIMESTAMP(6) NULL,           -- 비어 있으면 아직 안 보냄
    UNIQUE (tenant_id, ride_id, version_no)
);
CREATE INDEX outbox_waiting ON outbox (sent_at, created_at);
-- #endregion
DROP TABLE IF EXISTS receipt;
CREATE TABLE receipt (                   -- 이 소비자가 이 이벤트를 받았나
    tenant_id VARCHAR(8) NOT NULL,
    consumer_name VARCHAR(24) NOT NULL,
    event_id VARCHAR(40) NOT NULL,
    body VARCHAR(400) NOT NULL,
    PRIMARY KEY (tenant_id, consumer_name, event_id)
);
DROP TABLE IF EXISTS reward_grant;
CREATE TABLE reward_grant (              -- 이 대여의 이 보상을 줬나
    tenant_id VARCHAR(8) NOT NULL,
    ride_id VARCHAR(24) NOT NULL,
    rule_code VARCHAR(16) NOT NULL,
    points INTEGER NOT NULL,
    event_id VARCHAR(40) NOT NULL,       -- 어느 이벤트 때문에 줬나
    PRIMARY KEY (tenant_id, ride_id, rule_code)
);
DROP TABLE IF EXISTS wallet;
CREATE TABLE wallet (
    tenant_id VARCHAR(8) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    balance INTEGER NOT NULL,
    version_no INTEGER NOT NULL,         -- 몇 번째 변화까지 반영했나
    PRIMARY KEY (tenant_id, rider_id)
);
INSERT INTO ride VALUES ('A', 'R1', 'RIDING', 7);
INSERT INTO wallet VALUES ('A', 'U1', 1000, 7);
