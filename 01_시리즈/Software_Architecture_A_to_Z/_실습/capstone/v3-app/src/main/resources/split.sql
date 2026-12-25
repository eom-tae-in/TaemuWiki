-- 보상을 떼면서 대여 앱 쪽에 새로 생긴 표
CREATE TABLE IF NOT EXISTS reward_owner (     -- 지금 누가 지급하나: LOCAL, MOVING(아무도), REMOTE
    tenant VARCHAR(32) PRIMARY KEY, owner VARCHAR(16) NOT NULL, epoch INT NOT NULL
);
CREATE TABLE IF NOT EXISTS wallet_change (    -- 보상 서비스가 알려 준 지갑의 변경
    tenant VARCHAR(32) NOT NULL, rider VARCHAR(32) NOT NULL, seq INT NOT NULL,
    rental_id VARCHAR(32) NOT NULL, purpose VARCHAR(16) NOT NULL,
    policy VARCHAR(16) NOT NULL, points INT NOT NULL,
    PRIMARY KEY(tenant, rider, seq)
);
CREATE TABLE IF NOT EXISTS shadow_check (     -- 두 쪽의 계산을 견준 것
    tenant VARCHAR(32) NOT NULL, event_id VARCHAR(32) NOT NULL,
    here VARCHAR(32) NOT NULL, there VARCHAR(32) NOT NULL, PRIMARY KEY(tenant, event_id)
);
