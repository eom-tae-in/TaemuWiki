-- 통합 지갑이 주인인 표. 지역의 원장은 그대로 지역 것이에요.
CREATE TABLE IF NOT EXISTS account (id VARCHAR(16) PRIMARY KEY);
CREATE TABLE IF NOT EXISTS account_link (      -- 지역의 이용자 하나는 계정 하나에만
    tenant VARCHAR(32) NOT NULL, rider VARCHAR(32) NOT NULL,
    account VARCHAR(16) NOT NULL REFERENCES account(id),
    proof VARCHAR(80) NOT NULL, linked_ms BIGINT NOT NULL,
    PRIMARY KEY(tenant, rider)
);
CREATE TABLE IF NOT EXISTS point_use (         -- 어디서 썼고, 어느 지역이 준 것을 썼나
    account VARCHAR(16) NOT NULL REFERENCES account(id), use_key VARCHAR(32) NOT NULL,
    used_at VARCHAR(32) NOT NULL, source VARCHAR(32) NOT NULL,
    points INT NOT NULL CHECK (points > 0),
    PRIMARY KEY(account, use_key, source)
);
