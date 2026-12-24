-- 26장(T15): 작업 권한(임대)과, 결과를 저장하는 자리예요
DROP TABLE IF EXISTS job_lease;
CREATE TABLE job_lease (
    tenant_id VARCHAR(8) NOT NULL,
    job_id VARCHAR(24) NOT NULL,
    owner_id VARCHAR(24) NOT NULL,       -- 지금 누가 맡았나
    fence_no BIGINT NOT NULL,            -- 지금까지 내준 가장 큰 번호
    expires_at TIMESTAMP(6) NOT NULL,    -- 언제까지 맡나 (DB의 시각)
    PRIMARY KEY (tenant_id, job_id)
);
INSERT INTO job_lease VALUES ('A', 'J1', '-', 40, '2026-01-01 00:00:00');
DROP TABLE IF EXISTS job_result;
CREATE TABLE job_result (
    tenant_id VARCHAR(8) NOT NULL,
    job_id VARCHAR(24) NOT NULL,
    last_fence BIGINT NOT NULL,
    result_text VARCHAR(64) NOT NULL,
    PRIMARY KEY (tenant_id, job_id)
);
INSERT INTO job_result VALUES ('A', 'J1', 40, 'initial');
