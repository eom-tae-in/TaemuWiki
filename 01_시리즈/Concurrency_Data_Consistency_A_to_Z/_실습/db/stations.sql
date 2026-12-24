-- 지시서의 대여소 두 곳. 둘 가운데 한 곳은 늘 열려 있어야 해요
DROP TABLE IF EXISTS station_service;
DROP TABLE IF EXISTS service_area;
CREATE TABLE service_area (
    tenant_id VARCHAR(8) PRIMARY KEY,
    gate_version INTEGER NOT NULL
);
CREATE TABLE station_service (
    tenant_id VARCHAR(8) NOT NULL,
    station_id VARCHAR(8) NOT NULL,
    is_open INTEGER NOT NULL CHECK (is_open IN (0, 1)),
    revision INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, station_id),
    FOREIGN KEY (tenant_id) REFERENCES service_area (tenant_id)
);
INSERT INTO service_area VALUES ('A', 0);
INSERT INTO station_service VALUES ('A', 'S1', 1, 0), ('A', 'S2', 1, 0);
