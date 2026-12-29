-- 연습문제용 기본 데이터. 새 DB(dbdrill)에 한 번만 실행해요.
-- 표의 모양은 두 파일이 같고, 들어 있는 줄만 달라요.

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

-- 여기부터는 연습문제에서만 쓰는 표예요
CREATE TABLE rider (
    tenant_id  VARCHAR(8) NOT NULL,
    rider_id   VARCHAR(24) NOT NULL,
    invited_by VARCHAR(24),
    PRIMARY KEY (tenant_id, rider_id)
);

CREATE TABLE station_check (
    tenant_id   VARCHAR(8) NOT NULL,
    station_id  VARCHAR(8) NOT NULL,
    checked_utc TIMESTAMP(0) NOT NULL,
    check_state VARCHAR(4) NOT NULL,
    PRIMARY KEY (tenant_id, station_id, checked_utc),
    CHECK (check_state IN ('OK', 'DOWN'))
);

CREATE TABLE settlement_line (
    tenant_id  VARCHAR(8) NOT NULL,
    attempt_id VARCHAR(24) NOT NULL,
    amount_krw INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, attempt_id)
);

CREATE TABLE daily_station_total (
    tenant_id  VARCHAR(8) NOT NULL,
    station_id VARCHAR(8) NOT NULL,
    kst_date   DATE NOT NULL,
    ride_count INTEGER NOT NULL,
    billed_krw INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, station_id, kst_date)
);

CREATE TABLE wallet (
    tenant_id   VARCHAR(8) NOT NULL,
    rider_id    VARCHAR(24) NOT NULL,
    balance_krw INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, rider_id),
    CHECK (balance_krw >= 0)
);

CREATE TABLE wallet_event (
    event_id   VARCHAR(24) NOT NULL PRIMARY KEY,
    tenant_id  VARCHAR(8) NOT NULL,
    rider_id   VARCHAR(24) NOT NULL,
    amount_krw INTEGER NOT NULL
);

CREATE TABLE repair_job (
    job_id     INTEGER NOT NULL PRIMARY KEY,
    station_id VARCHAR(8) NOT NULL,
    job_state  VARCHAR(8) NOT NULL,
    CHECK (job_state IN ('READY', 'WORKING', 'DONE'))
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

INSERT INTO rider (tenant_id, rider_id, invited_by) VALUES
    ('A','U1',NULL), ('A','U2','U1'), ('A','U3','U2'), ('A','U4','U1'), ('A','U5','U3'),
    ('B','U1',NULL), ('B','U7','U1');

INSERT INTO station_check (tenant_id, station_id, checked_utc, check_state) VALUES
    ('A','S1','2026-05-18 00:00:00','OK'),
    ('A','S1','2026-05-18 01:00:00','DOWN'),
    ('A','S1','2026-05-18 02:00:00','DOWN'),
    ('A','S1','2026-05-18 03:00:00','OK'),
    ('A','S1','2026-05-18 04:00:00','DOWN'),
    ('A','S2','2026-05-18 00:00:00','OK'),
    ('A','S2','2026-05-18 01:00:00','OK'),
    ('A','S3','2026-05-18 00:30:00','DOWN'),
    ('B','S1','2026-05-18 05:00:00','OK');

INSERT INTO settlement_line (tenant_id, attempt_id, amount_krw) VALUES
    ('A','P02', 600), ('A','P04',1000), ('A','P05', 300), ('A','P09', 500), ('B','P02',8000);

INSERT INTO daily_station_total (tenant_id, station_id, kst_date, ride_count, billed_krw) VALUES
    ('A','S1','2026-05-17', 1,  900),
    ('A','S1','2026-05-18', 3, 3000),
    ('A','S2','2026-05-18', 2,  500),
    ('B','S1','2026-05-18', 1, 8000);

INSERT INTO wallet (tenant_id, rider_id, balance_krw) VALUES
    ('A','U1',1000), ('A','U2', 300), ('B','U1',1000);

INSERT INTO wallet_event (event_id, tenant_id, rider_id, amount_krw) VALUES
    ('E01','A','U1',1000);

INSERT INTO repair_job (job_id, station_id, job_state) VALUES
    (1,'S1','DONE'), (2,'S1','READY'), (3,'S2','READY'), (4,'S3','READY');
