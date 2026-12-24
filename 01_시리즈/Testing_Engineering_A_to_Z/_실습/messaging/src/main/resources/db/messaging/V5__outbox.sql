-- 반납. 대여마다 한 번이에요
CREATE TABLE ride_return (
    tenant_id VARCHAR(8) NOT NULL,
    ride_id VARCHAR(24) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    PRIMARY KEY (tenant_id, ride_id)
);
-- 보낼 것. 반납과 같은 트랜잭션에 적어요
CREATE TABLE outbox (
    seq BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_id VARCHAR(24) NOT NULL UNIQUE,
    rider_id VARCHAR(24) NOT NULL,
    body VARCHAR(500) NOT NULL,
    sent BOOLEAN NOT NULL
);
-- 지갑을 바꾸는 증분. 번호 순서대로만 더해요
CREATE TABLE wallet_change (
    tenant_id VARCHAR(8) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    version_no INTEGER NOT NULL,
    delta INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, rider_id, version_no)
);
