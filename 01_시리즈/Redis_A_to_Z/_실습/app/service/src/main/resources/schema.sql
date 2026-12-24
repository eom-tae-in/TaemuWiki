-- 원본이에요. 승인을 판정하는 것은 이 표들의 조건과 고유 키뿐이에요.
CREATE TABLE IF NOT EXISTS bike (
    tenant_id VARCHAR(8) NOT NULL,
    bike_id VARCHAR(24) NOT NULL,
    bike_state VARCHAR(12) NOT NULL,
    version_no INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, bike_id),
    CHECK (bike_state IN ('AVAILABLE', 'HELD')),
    CHECK (version_no >= 1)
);
CREATE TABLE IF NOT EXISTS rider (              -- 그 지역에서 빌릴 수 있는 사람
    tenant_id VARCHAR(8) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    PRIMARY KEY (tenant_id, rider_id)
);
CREATE TABLE IF NOT EXISTS approval (
    tenant_id VARCHAR(8) NOT NULL,
    approval_id VARCHAR(24) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    operation_name VARCHAR(16) NOT NULL,
    idem_key VARCHAR(64) NOT NULL,
    bike_id VARCHAR(24) NOT NULL,
    held_version INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, approval_id),
    UNIQUE (tenant_id, rider_id, operation_name, idem_key),
    UNIQUE (tenant_id, bike_id, held_version),
    FOREIGN KEY (tenant_id, bike_id) REFERENCES bike (tenant_id, bike_id)
);
CREATE TABLE IF NOT EXISTS outbox (             -- 밖에 알릴 일. 승인과 같은 트랜잭션에 적어요
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id VARCHAR(8) NOT NULL,
    bike_id VARCHAR(24) NOT NULL,
    version_no INTEGER NOT NULL,
    bike_state VARCHAR(12) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    published_at DATETIME(3) NULL,
    KEY waiting (published_at, id)
);
CREATE TABLE IF NOT EXISTS station (            -- 대여소의 이름과 자리. 거의 안 바뀌어요
    tenant_id VARCHAR(8) NOT NULL,
    station_id VARCHAR(16) NOT NULL,
    station_name VARCHAR(40) NOT NULL,
    lat DOUBLE NOT NULL,
    lon DOUBLE NOT NULL,
    tile_id VARCHAR(16) NOT NULL,               -- 지도 조각의 이름. Grid가 정해요
    PRIMARY KEY (tenant_id, station_id),
    KEY by_tile (tenant_id, tile_id)
);
CREATE TABLE IF NOT EXISTS bike_place (         -- 지금 서 있는 대여소
    tenant_id VARCHAR(8) NOT NULL,
    bike_id VARCHAR(24) NOT NULL,
    station_id VARCHAR(16) NOT NULL,
    PRIMARY KEY (tenant_id, bike_id),
    KEY by_station (tenant_id, station_id)
);
CREATE TABLE IF NOT EXISTS ride (               -- 끝난 여행. 보상의 원천이에요
    tenant_id VARCHAR(8) NOT NULL,
    ride_id VARCHAR(24) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    returned_at DATETIME(3) NOT NULL,
    PRIMARY KEY (tenant_id, ride_id),
    KEY by_time (tenant_id, returned_at)
);
CREATE TABLE IF NOT EXISTS settle_run (         -- 정산 실행. 날짜마다 한 줄이고, 맡은 서버와 기한을 적어요
    tenant_id VARCHAR(8) NOT NULL,
    work_day DATE NOT NULL,
    owner_name VARCHAR(24) NOT NULL,
    lease_until DATETIME(3) NOT NULL,
    done_at DATETIME(3) NULL,
    PRIMARY KEY (tenant_id, work_day)
);
CREATE TABLE IF NOT EXISTS reward (             -- 지급 원장. 반납과 규칙마다 한 줄뿐이에요
    tenant_id VARCHAR(8) NOT NULL,
    ride_id VARCHAR(24) NOT NULL,
    rule_name VARCHAR(16) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    points INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, ride_id, rule_name)
);
CREATE TABLE IF NOT EXISTS balance (            -- 사람마다의 잔액. 원장의 합과 같아야 해요
    tenant_id VARCHAR(8) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    points INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, rider_id)
);
