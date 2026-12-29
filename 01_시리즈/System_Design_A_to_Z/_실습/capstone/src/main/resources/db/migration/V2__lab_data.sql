-- 합성 자료예요. A와 B에 같은 번호의 자전거가 있어요.
INSERT INTO bikes(tenant_id, bike_id, station_id)
  VALUES ('A','B17','S1'), ('A','B18','S1'), ('A','B19','S1'), ('A','B20','S2'), ('B','B17','S1');
INSERT INTO balances VALUES ('A','U1',1000), ('A','U2',1000), ('B','U1',1000);
