-- 승인을 시도한 기록. PostgreSQL에는 AUTO_INCREMENT가 없어요
CREATE TABLE attempt_log (
    seq BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tenant_id VARCHAR(8) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    idem_key VARCHAR(64) NOT NULL,
    result_code VARCHAR(24) NOT NULL
);
