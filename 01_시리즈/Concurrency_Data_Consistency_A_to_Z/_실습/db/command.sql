-- 22장: 승인 명령의 진행 상태를 따로 기억해요. 한 명령에 한 행이에요
DROP TABLE IF EXISTS command_record;
CREATE TABLE command_record (
    tenant_id VARCHAR(8) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    operation_name VARCHAR(16) NOT NULL,
    idem_key VARCHAR(64) NOT NULL,
    bike_id VARCHAR(24) NOT NULL,         -- 같은 키에 다른 입력인지 비교해요
    command_state VARCHAR(12) NOT NULL,
    attempt_no INTEGER NOT NULL,          -- 몇 번째 시도가 맡았나
    started_at TIMESTAMP(6) NOT NULL,     -- 그 시도가 언제 시작했나
    seen_version INTEGER,                 -- 처음에 본 자전거 번호
    approval_id VARCHAR(24),
    held_version INTEGER,
    refusal VARCHAR(24),
    PRIMARY KEY (tenant_id, rider_id, operation_name, idem_key),
    CHECK (command_state IN
        ('PROCESSING', 'SUCCEEDED', 'REFUSED', 'RETRYABLE'))
);
