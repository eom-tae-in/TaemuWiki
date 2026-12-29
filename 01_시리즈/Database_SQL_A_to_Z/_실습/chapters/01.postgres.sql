-- 01장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 01   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

-- [01-01] 공통
CREATE TABLE rider (
    tenant_id VARCHAR(8)  NOT NULL,
    rider_id  VARCHAR(24) NOT NULL,
    nickname  VARCHAR(40) NOT NULL,
    PRIMARY KEY (tenant_id, rider_id)
);

CREATE TABLE favorite_station (
    tenant_id  VARCHAR(8)  NOT NULL,
    rider_id   VARCHAR(24) NOT NULL,
    station_id VARCHAR(8)  NOT NULL,
    added_utc  TIMESTAMP(0) NOT NULL,
    PRIMARY KEY (tenant_id, rider_id, station_id),
    FOREIGN KEY (tenant_id, rider_id)   REFERENCES rider (tenant_id, rider_id),
    FOREIGN KEY (tenant_id, station_id) REFERENCES station (tenant_id, station_id)
);

INSERT INTO rider (tenant_id, rider_id, nickname) VALUES
    ('A', 'U1', '바람'), ('A', 'U2', '구름'), ('B', 'U1', '노을');

INSERT INTO favorite_station (tenant_id, rider_id, station_id, added_utc) VALUES
    ('A', 'U1', 'S1', '2026-05-01 00:00:00'),
    ('A', 'U1', 'S4', '2026-05-02 00:00:00'),
    ('A', 'U2', 'S1', '2026-05-03 00:00:00');

-- [01-02] 공통 (오류 예상)
INSERT INTO favorite_station (tenant_id, rider_id, station_id, added_utc)
VALUES ('A', 'U1', 'S1', '2026-05-09 00:00:00');

-- [01-03] 공통
CREATE TABLE station_bad (
    station_id VARCHAR(8)  NOT NULL PRIMARY KEY,
    tenant_id  VARCHAR(8)  NOT NULL,
    name_ko    VARCHAR(40) NOT NULL
);
INSERT INTO station_bad (station_id, tenant_id, name_ko)
VALUES ('S1', 'A', '가람역');

-- [01-04] 공통 (오류 예상)
INSERT INTO station_bad (station_id, tenant_id, name_ko)
VALUES ('S1', 'B', '강변');

-- [01-05] 공통
SELECT tenant_id, station_id, name_ko
FROM station
WHERE station_id = 'S1'
ORDER BY tenant_id;

-- [01-06] 공통
CREATE TABLE part_type (
    part_code VARCHAR(16) NOT NULL PRIMARY KEY,
    name_ko   VARCHAR(40) NOT NULL
);
CREATE TABLE damage_report (
    tenant_id    VARCHAR(8)  NOT NULL,
    report_id    VARCHAR(24) NOT NULL,
    bike_id      VARCHAR(24) NOT NULL,
    rider_id     VARCHAR(24) NOT NULL,
    mechanic_id  VARCHAR(24),
    reported_utc TIMESTAMP(0) NOT NULL,
    PRIMARY KEY (tenant_id, report_id),
    FOREIGN KEY (tenant_id, rider_id) REFERENCES rider (tenant_id, rider_id)
);
CREATE TABLE damage_report_part (
    tenant_id VARCHAR(8)  NOT NULL,
    report_id VARCHAR(24) NOT NULL,
    part_code VARCHAR(16) NOT NULL,
    PRIMARY KEY (tenant_id, report_id, part_code),
    FOREIGN KEY (tenant_id, report_id) REFERENCES damage_report (tenant_id, report_id),
    FOREIGN KEY (part_code) REFERENCES part_type (part_code)
);
INSERT INTO part_type (part_code, name_ko)
VALUES ('BRAKE', '브레이크'), ('TIRE', '타이어');
INSERT INTO damage_report (tenant_id, report_id, bike_id, rider_id, mechanic_id, reported_utc)
VALUES ('A', 'D1', 'B17', 'U1', NULL, '2026-05-18 01:00:00');
INSERT INTO damage_report_part (tenant_id, report_id, part_code)
VALUES ('A', 'D1', 'BRAKE'), ('A', 'D1', 'TIRE');
