-- 지시서의 자전거와 승인. 두 DB에서 똑같이 만들어요
DROP TABLE IF EXISTS approval;
DROP TABLE IF EXISTS bike;
CREATE TABLE bike (
    tenant_id VARCHAR(8) NOT NULL,
    bike_id VARCHAR(24) NOT NULL,
    bike_state VARCHAR(12) NOT NULL,
    version_no INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, bike_id),
    CHECK (bike_state IN ('AVAILABLE', 'HELD')),
    CHECK (version_no >= 0)
);
CREATE TABLE approval (
    tenant_id VARCHAR(8) NOT NULL,
    approval_id VARCHAR(24) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    operation_name VARCHAR(16) NOT NULL,
    idem_key VARCHAR(64) NOT NULL,
    bike_id VARCHAR(24) NOT NULL,
    held_version INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, approval_id),
    CONSTRAINT uk_approval_command
        UNIQUE (tenant_id, rider_id, operation_name, idem_key),
    CONSTRAINT uk_approval_hold UNIQUE (tenant_id, bike_id, held_version),
    CONSTRAINT fk_approval_bike FOREIGN KEY (tenant_id, bike_id)
        REFERENCES bike (tenant_id, bike_id)
);
INSERT INTO bike (tenant_id, bike_id, bike_state, version_no) VALUES
    ('A', 'B17', 'AVAILABLE', 7),
    ('A', 'B18', 'AVAILABLE', 7),
    ('B', 'B17', 'AVAILABLE', 7);
