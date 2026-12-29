-- 실습 B의 표: 대여소, 대여, 결제 시도 (집필 지시서 5.1절 원문)
CREATE TABLE station (
    tenant_id  VARCHAR(8) NOT NULL,
    station_id VARCHAR(8) NOT NULL,
    name_ko    VARCHAR(40) NOT NULL,
    PRIMARY KEY (tenant_id, station_id)
);

CREATE TABLE rental (
    tenant_id   VARCHAR(8) NOT NULL,
    rental_id   VARCHAR(24) NOT NULL,
    station_id  VARCHAR(8) NOT NULL,
    rider_id    VARCHAR(24) NOT NULL,
    started_utc TIMESTAMP(0) NOT NULL,
    ride_state  VARCHAR(10) NOT NULL,
    fee_krw     INTEGER,
    PRIMARY KEY (tenant_id, rental_id),
    FOREIGN KEY (tenant_id, station_id)
        REFERENCES station (tenant_id, station_id),
    CHECK (
        (ride_state = 'OPEN' AND fee_krw IS NULL)
        OR
        (ride_state = 'CLOSED' AND fee_krw IS NOT NULL AND fee_krw >= 0)
    )
);

CREATE TABLE payment_attempt (
    tenant_id  VARCHAR(8) NOT NULL,
    attempt_id VARCHAR(24) NOT NULL,
    rental_id  VARCHAR(24) NOT NULL,
    pay_state  VARCHAR(12) NOT NULL,
    amount_krw INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, attempt_id),
    FOREIGN KEY (tenant_id, rental_id)
        REFERENCES rental (tenant_id, rental_id),
    CHECK (pay_state IN ('CAPTURED', 'FAILED')),
    CHECK (amount_krw > 0)
);
