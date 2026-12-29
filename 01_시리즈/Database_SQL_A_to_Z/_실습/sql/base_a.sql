-- 공통 실습 A: 대여소 5곳, 대여 8건, 결제 시도 6건
-- 비어 있는 실습 DB(dblab)에 한 번만 실행해요. 다시 시작하려면 ./lab.sh reset 을 써요.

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

INSERT INTO station (tenant_id, station_id, name_ko) VALUES
    ('A', 'S1', '가람역'), ('A', 'S2', '도서관'),
    ('A', 'S3', '시청'),   ('A', 'S4', '공원'),
    ('B', 'S1', '강변');

INSERT INTO rental
    (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state, fee_krw)
VALUES
    ('A','R01','S1','U1','2026-05-17 14:59:59','CLOSED', 900),
    ('A','R02','S1','U1','2026-05-17 15:00:00','CLOSED',1000),
    ('A','R03','S1','U2','2026-05-18 00:00:00','CLOSED',1000),
    ('A','R04','S2','U1','2026-05-18 00:00:00','CLOSED', 500),
    ('A','R05','S2','U3','2026-05-18 14:59:59','CLOSED',   0),
    ('A','R06','S3','U4','2026-05-18 06:00:00','OPEN',  NULL),
    ('A','R07','S1','U1','2026-05-18 15:00:00','CLOSED', 700),
    ('B','R02','S1','U1','2026-05-17 15:00:00','CLOSED',8000);

INSERT INTO payment_attempt
    (tenant_id, attempt_id, rental_id, pay_state, amount_krw)
VALUES
    ('A','P01','R02','FAILED',  1000),
    ('A','P02','R02','CAPTURED', 600),
    ('A','P03','R02','CAPTURED', 400),
    ('A','P04','R03','CAPTURED',1000),
    ('A','P05','R04','CAPTURED', 200),
    ('B','P02','R02','CAPTURED',8000);
