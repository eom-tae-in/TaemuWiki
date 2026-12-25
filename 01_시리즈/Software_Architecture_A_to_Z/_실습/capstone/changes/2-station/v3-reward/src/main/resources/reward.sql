-- 보상 서비스만 쓰는 DB. 대여 앱은 이 표를 몰라요.
CREATE TABLE IF NOT EXISTS turn (           -- 지금 이 지역의 지급이 내 차례인가
    tenant VARCHAR(32) PRIMARY KEY, mine BOOLEAN NOT NULL, epoch INT NOT NULL
);
CREATE TABLE IF NOT EXISTS wallet (
    tenant VARCHAR(32) NOT NULL, rider VARCHAR(32) NOT NULL, seq INT NOT NULL,
    PRIMARY KEY(tenant, rider)
);
CREATE TABLE IF NOT EXISTS inbox (
    tenant VARCHAR(32) NOT NULL, event_id VARCHAR(32) NOT NULL, rental_id VARCHAR(32) NOT NULL,
    fact VARCHAR(200) NOT NULL, PRIMARY KEY(tenant, event_id)
);
CREATE TABLE IF NOT EXISTS ledger (
    tenant VARCHAR(32) NOT NULL, rental_id VARCHAR(32) NOT NULL, purpose VARCHAR(16) NOT NULL,
    rider VARCHAR(32) NOT NULL, fact VARCHAR(200) NOT NULL,
    policy VARCHAR(16) NOT NULL, points INT NOT NULL CHECK (points > 0),
    seq INT NOT NULL, origin VARCHAR(16) NOT NULL,         -- 여기서 준 것인지, 넘겨받은 것인지
    PRIMARY KEY(tenant, rental_id, purpose), UNIQUE(tenant, rider, seq)
);
-- 변경 2: 지급할 때 본 대여소
ALTER TABLE inbox ADD COLUMN IF NOT EXISTS station VARCHAR(32);
ALTER TABLE ledger ADD COLUMN IF NOT EXISTS station VARCHAR(32);
