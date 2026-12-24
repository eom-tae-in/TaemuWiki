-- 30장(T18): 화면용 자전거 상태, 지갑, 받은 변화량
DROP TABLE IF EXISTS bike_view;
CREATE TABLE bike_view (
    tenant_id VARCHAR(8) NOT NULL,
    bike_id VARCHAR(24) NOT NULL,
    bike_state VARCHAR(12) NOT NULL,
    version_no INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, bike_id)
);
INSERT INTO bike_view VALUES ('A', 'B17', 'AVAILABLE', 7);
DROP TABLE IF EXISTS wallet;
CREATE TABLE wallet (
    tenant_id VARCHAR(8) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    balance INTEGER NOT NULL,
    version_no INTEGER NOT NULL,         -- 몇 번째 변화까지 반영했나
    PRIMARY KEY (tenant_id, rider_id)
);
INSERT INTO wallet VALUES ('A', 'U1', 1000, 7);
DROP TABLE IF EXISTS wallet_change;
-- #region change
CREATE TABLE wallet_change (             -- 받은 변화. 아직 못 더한 것도 있어요
    tenant_id VARCHAR(8) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    version_no INTEGER NOT NULL,
    points INTEGER NOT NULL,
    applied INTEGER NOT NULL,            -- 1이면 잔액에 더함
    arrived_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (tenant_id, rider_id, version_no)
);
-- #endregion
