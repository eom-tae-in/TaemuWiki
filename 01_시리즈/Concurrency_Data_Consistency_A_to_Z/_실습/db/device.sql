-- 32장(T20): 잠금장치에 보낼 명령. 승인과 한 트랜잭션으로 적어요
DROP TABLE IF EXISTS unlock_job;
-- #region job
CREATE TABLE unlock_job (
    tenant_id VARCHAR(8) NOT NULL,
    approval_id VARCHAR(24) NOT NULL,
    command_id VARCHAR(40) NOT NULL UNIQUE,  -- 다시 보내도 같은 번호
    bike_id VARCHAR(24) NOT NULL,
    held_version INTEGER NOT NULL,           -- 확보할 때의 자전거 번호
    job_state VARCHAR(12) NOT NULL,
    tries INTEGER NOT NULL,
    evidence VARCHAR(60) NOT NULL,           -- 무엇을 보고 이 상태가 됐나
    next_check_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (tenant_id, approval_id),
    CHECK (job_state IN
        ('READY', 'SENT', 'OPENED', 'RELEASED', 'ASK_HUMAN'))
);
-- #endregion
-- 32장: 대여 하나의 진행. 어디까지 했는지 한 칸에 적어요
DROP TABLE IF EXISTS ride_saga;
-- #region saga
CREATE TABLE ride_saga (
    saga_id VARCHAR(24) PRIMARY KEY,
    bike_id VARCHAR(24) NOT NULL,
    held_version INTEGER NOT NULL,
    saga_state VARCHAR(12) NOT NULL,         -- 지금 하고 있는 일
    CHECK (saga_state IN ('PAYING', 'OPENING', 'RIDING',
        'REFUNDING', 'RELEASING', 'CANCELLED', 'ASK_HUMAN'))
);
-- #endregion
