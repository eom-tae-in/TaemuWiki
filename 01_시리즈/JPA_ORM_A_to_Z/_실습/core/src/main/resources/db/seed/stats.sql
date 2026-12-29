-- 실습 B의 기준 데이터. 값을 바꾸면 본문의 정답도 달라져요.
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
