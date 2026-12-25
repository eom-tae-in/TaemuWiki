CREATE TABLE rental (
    tenant VARCHAR(32) NOT NULL, rental_id VARCHAR(32) NOT NULL,
    rider VARCHAR(32) NOT NULL, bike VARCHAR(32) NOT NULL,
    event_id VARCHAR(32), at_ms BIGINT,
    PRIMARY KEY(tenant, rental_id),
    CHECK ((event_id IS NULL AND at_ms IS NULL)
        OR (event_id IS NOT NULL AND at_ms IS NOT NULL))
);

CREATE TABLE outbox (
    tenant VARCHAR(32) NOT NULL, event_id VARCHAR(32) NOT NULL,
    rental_id VARCHAR(32) NOT NULL, rider VARCHAR(32) NOT NULL,
    bike VARCHAR(32) NOT NULL, at_ms BIGINT NOT NULL,
    delivered BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY(tenant, event_id),
    UNIQUE(tenant, rental_id)
);
