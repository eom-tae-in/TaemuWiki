-- 실습 D의 표: 자전거, 승인 (집필 지시서 7.1절 원문)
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
    UNIQUE (tenant_id, rider_id, operation_name, idem_key),
    UNIQUE (tenant_id, bike_id, held_version),
    FOREIGN KEY (tenant_id, bike_id) REFERENCES bike (tenant_id, bike_id)
);
