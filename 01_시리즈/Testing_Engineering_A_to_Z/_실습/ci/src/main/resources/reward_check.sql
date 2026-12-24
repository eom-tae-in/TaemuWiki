CREATE TABLE reward_due (
    tenant_id VARCHAR(8) NOT NULL,
    ride_id VARCHAR(24) NOT NULL,
    rule_code VARCHAR(16) NOT NULL,
    expected_points INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, ride_id, rule_code)
);
CREATE TABLE grant_import (
    row_id INTEGER PRIMARY KEY,
    tenant_id VARCHAR(8) NOT NULL,
    ride_id VARCHAR(24) NOT NULL,
    rule_code VARCHAR(16) NOT NULL,
    points INTEGER NOT NULL
);
