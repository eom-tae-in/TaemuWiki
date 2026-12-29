-- V2(지도)에서 더한 표예요
-- #region stations
CREATE TABLE stations (
  tenant_id  text NOT NULL,
  station_id text NOT NULL,
  name       text NOT NULL,
  lon        double precision NOT NULL,          -- 경도(동서). 한국은 124~132
  lat        double precision NOT NULL,          -- 위도(남북). 한국은 33~39
  PRIMARY KEY (tenant_id, station_id)
);
CREATE INDEX stations_place ON stations (tenant_id, lon, lat);
CREATE INDEX bikes_station ON bikes (tenant_id, station_id);
-- #endregion
INSERT INTO stations VALUES
  ('A','S1','시청 앞',   127.003, 37.500), ('A','S2','중앙공원', 127.005, 37.504), ('A','S3','대학교', 127.000, 37.504),
  ('A','S4','북문 시장', 127.000, 37.508), ('B','S1','역 광장', 127.000, 37.500);
-- 지도는 읽기만 하는 계정으로 따로 들어와요. 지도가 아무리 바빠도 대여의 연결을 뺏지 않아요
DO $$ BEGIN IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'map_reader') THEN CREATE ROLE map_reader LOGIN; END IF; END $$;
GRANT SELECT ON stations, bikes TO map_reader;
