-- 대여가 주인인 표. 다른 모듈은 이 표를 직접 읽지 않아요.
CREATE TABLE IF NOT EXISTS region (
    tenant VARCHAR(32) PRIMARY KEY, is_open BOOLEAN NOT NULL, rentals INT NOT NULL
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
    PRIMARY KEY(tenant, rental), UNIQUE(tenant, rider, request_key), UNIQUE(tenant, command),
    CHECK ((state = 'RETURNED') = (returned_ms IS NOT NULL))
);
CREATE TABLE IF NOT EXISTS outbox (
    tenant VARCHAR(32) NOT NULL, event_id VARCHAR(32) NOT NULL,
    rental_id VARCHAR(32) NOT NULL, rider VARCHAR(32) NOT NULL,
    bike VARCHAR(32) NOT NULL, at_ms BIGINT NOT NULL,
    state VARCHAR(16) NOT NULL, attempts INT NOT NULL,
    next_ms BIGINT NOT NULL, queued_ms BIGINT NOT NULL, last_error VARCHAR(200),
    PRIMARY KEY(tenant, event_id)
);
-- 운영자가 주인인 표
CREATE TABLE IF NOT EXISTS ops_action (
    no BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, tenant VARCHAR(32) NOT NULL,
    who VARCHAR(32) NOT NULL, what VARCHAR(80) NOT NULL, why VARCHAR(200) NOT NULL, at_ms BIGINT NOT NULL
);
