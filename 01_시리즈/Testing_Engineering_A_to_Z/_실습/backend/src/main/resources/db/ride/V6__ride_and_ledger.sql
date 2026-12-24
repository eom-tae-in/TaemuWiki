-- 시각은 모두 1970년부터 센 초예요. 시간대나 DB 제품에 따라 달라지지 않아요
CREATE TABLE unlock_command (
    tenant_id VARCHAR(8) NOT NULL,
    command_id VARCHAR(24) NOT NULL,
    approval_id VARCHAR(24) NOT NULL,
    told VARCHAR(8) NOT NULL,
    PRIMARY KEY (tenant_id, command_id),
    UNIQUE (tenant_id, approval_id),
    CHECK (told IN ('PENDING', 'OPENED'))
);
CREATE TABLE ride (
    tenant_id VARCHAR(8) NOT NULL,
    ride_id VARCHAR(24) NOT NULL,
    approval_id VARCHAR(24) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    bike_id VARCHAR(24) NOT NULL,
    held_version INTEGER NOT NULL,
    started_at BIGINT NOT NULL,
    returned_at BIGINT,
    PRIMARY KEY (tenant_id, ride_id),
    UNIQUE (tenant_id, approval_id),
    FOREIGN KEY (tenant_id, approval_id) REFERENCES approval (tenant_id, approval_id)
);
-- #region ledger
-- 한 번 적은 부과는 고치거나 지우지 않아요
CREATE TABLE fee_charge (
    tenant_id VARCHAR(8) NOT NULL,
    ride_id VARCHAR(24) NOT NULL,
    rule_version VARCHAR(16) NOT NULL,
    block_no INTEGER NOT NULL,
    won INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, ride_id, rule_version, block_no),
    FOREIGN KEY (tenant_id, ride_id) REFERENCES ride (tenant_id, ride_id)
);
-- 돌려줄 돈. 어느 부과를 돌려주는지 함께 적어요. 부과 하나에 한 번이에요
CREATE TABLE fee_correction (
    tenant_id VARCHAR(8) NOT NULL,
    ride_id VARCHAR(24) NOT NULL,
    rule_version VARCHAR(16) NOT NULL,
    block_no INTEGER NOT NULL,
    won INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, ride_id, rule_version, block_no),
    FOREIGN KEY (tenant_id, ride_id, rule_version, block_no)
        REFERENCES fee_charge (tenant_id, ride_id, rule_version, block_no)
);
-- #endregion
CREATE TABLE ride_outbox (
    tenant_id VARCHAR(8) NOT NULL,
    event_id VARCHAR(24) NOT NULL,
    body VARCHAR(500) NOT NULL,
    sent BOOLEAN NOT NULL,
    PRIMARY KEY (tenant_id, event_id)
);
