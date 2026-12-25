-- 보상이 주인인 표. 기준 코드의 표 둘에 처음 잔액을 담을 목적(OPENING)만 더 써요.
CREATE TABLE IF NOT EXISTS inbox (
    tenant VARCHAR(32) NOT NULL, event_id VARCHAR(32) NOT NULL,
    rental_id VARCHAR(32) NOT NULL, rider VARCHAR(32) NOT NULL,
    bike VARCHAR(32) NOT NULL, at_ms BIGINT NOT NULL,
    PRIMARY KEY(tenant, event_id)
);

CREATE TABLE IF NOT EXISTS reward_ledger (
    tenant VARCHAR(32) NOT NULL, rental_id VARCHAR(32) NOT NULL,
    purpose VARCHAR(32) NOT NULL, rider VARCHAR(32) NOT NULL,
    bike VARCHAR(32) NOT NULL, at_ms BIGINT NOT NULL,
    policy_version VARCHAR(16) NOT NULL,
    points INT NOT NULL CHECK (points > 0),
    PRIMARY KEY(tenant, rental_id, purpose)
);
-- 변경 2: 지급할 때 본 대여소와, 주지 않은 까닭
ALTER TABLE inbox ADD COLUMN IF NOT EXISTS station VARCHAR(32);
ALTER TABLE reward_ledger ADD COLUMN IF NOT EXISTS station VARCHAR(32);
CREATE TABLE IF NOT EXISTS reward_unpaid (
    tenant VARCHAR(32) NOT NULL, rental_id VARCHAR(32) NOT NULL,
    why VARCHAR(16) NOT NULL, policy_version VARCHAR(16) NOT NULL,
    PRIMARY KEY(tenant, rental_id)
);
