-- V1: 표 여섯 개가 한 DB에 있어요. 반납과 지급이 한 트랜잭션이에요.
CREATE TABLE IF NOT EXISTS region (
    tenant VARCHAR(32) PRIMARY KEY, state VARCHAR(16) NOT NULL, rentals INT NOT NULL
);
CREATE TABLE IF NOT EXISTS bike (
    tenant VARCHAR(32) NOT NULL, bike VARCHAR(32) NOT NULL,
    station VARCHAR(32) NOT NULL, state VARCHAR(16) NOT NULL,
    PRIMARY KEY(tenant, bike)
);
CREATE TABLE IF NOT EXISTS rental (
    tenant VARCHAR(32) NOT NULL, rental VARCHAR(32) NOT NULL,
    rider VARCHAR(32) NOT NULL, bike VARCHAR(32) NOT NULL,
    request_key VARCHAR(64) NOT NULL, command VARCHAR(32) NOT NULL,
    state VARCHAR(16) NOT NULL, started_ms BIGINT NOT NULL, returned_ms BIGINT,
    PRIMARY KEY(tenant, rental), UNIQUE(tenant, rider, request_key), UNIQUE(tenant, command)
);
CREATE TABLE IF NOT EXISTS reward_ledger (
    tenant VARCHAR(32) NOT NULL, rental VARCHAR(32) NOT NULL, purpose VARCHAR(16) NOT NULL,
    rider VARCHAR(32) NOT NULL, policy VARCHAR(16) NOT NULL, points INT NOT NULL CHECK (points > 0),
    PRIMARY KEY(tenant, rental, purpose)
);
CREATE TABLE IF NOT EXISTS ops_action (
    no BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, tenant VARCHAR(32) NOT NULL,
    who VARCHAR(32) NOT NULL, what VARCHAR(64) NOT NULL, why VARCHAR(200) NOT NULL, at_ms BIGINT NOT NULL
);
-- 변경 2: 반납한 대여소와 주지 않은 까닭
ALTER TABLE rental ADD COLUMN IF NOT EXISTS returned_station VARCHAR(32);
ALTER TABLE rental ADD COLUMN IF NOT EXISTS unpaid VARCHAR(16);
