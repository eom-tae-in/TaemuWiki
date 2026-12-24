-- 승인을 시도한 기록. 승인이 되돌려져도 남겨요
CREATE TABLE attempt_log (
    seq BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id VARCHAR(8) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    idem_key VARCHAR(64) NOT NULL,
    result_code VARCHAR(24) NOT NULL
);
