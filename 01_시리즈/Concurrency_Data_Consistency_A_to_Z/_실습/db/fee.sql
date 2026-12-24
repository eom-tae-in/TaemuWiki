-- 27장(T16): 대여, 부과 원장, 보정 이력이에요. 시각은 모두 UTC로 저장해요
DROP TABLE IF EXISTS fee_fix;
DROP TABLE IF EXISTS fee_ledger;
DROP TABLE IF EXISTS rental;
CREATE TABLE rental (
    tenant_id VARCHAR(8) NOT NULL,
    rental_id VARCHAR(24) NOT NULL,
    rule_version INTEGER NOT NULL,       -- 대여를 시작할 때의 요금 규칙
    started_at TIMESTAMP(6) NOT NULL,
    returned_at TIMESTAMP(6) NULL,       -- 모르면 비워 둬요
    PRIMARY KEY (tenant_id, rental_id)
);
CREATE TABLE fee_ledger (
    tenant_id VARCHAR(8) NOT NULL,
    rental_id VARCHAR(24) NOT NULL,
    rule_version INTEGER NOT NULL,
    block_no INTEGER NOT NULL,           -- 몇 번째 10분 구간인가
    amount INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, rental_id, rule_version, block_no)
);
CREATE TABLE fee_fix (
    tenant_id VARCHAR(8) NOT NULL,
    rental_id VARCHAR(24) NOT NULL,
    rule_version INTEGER NOT NULL,
    block_no INTEGER NOT NULL,           -- 어느 부과를 고치나
    reason VARCHAR(24) NOT NULL,         -- 왜 고치나
    amount INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, rental_id, rule_version, block_no, reason),
    FOREIGN KEY (tenant_id, rental_id, rule_version, block_no)
        REFERENCES fee_ledger
            (tenant_id, rental_id, rule_version, block_no)
);
INSERT INTO rental VALUES
    ('A', 'R1', 1, '2026-05-18 00:00:37', NULL);   -- 한국 시각 09:00:37
