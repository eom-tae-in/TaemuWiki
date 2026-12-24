-- A와 B 지역에 같은 번호의 자전거 B17이 있어요. A의 U1은 1,000점을 갖고 시작해요.
INSERT INTO rental.bike VALUES ('A', 'B17', 'AVAILABLE', 7), ('B', 'B17', 'AVAILABLE', 7);
INSERT INTO rental.bike SELECT t, 'K' || n, 'AVAILABLE', 1 FROM unnest(ARRAY['A', 'B']) t, generate_series(1, 200) n;   -- 부하에 쓸 자전거
INSERT INTO rental.bike SELECT 'C', 'K' || n, 'AVAILABLE', 1 FROM generate_series(1, 20) n;                          -- 지급 규칙을 아직 안 정한 지역
INSERT INTO rewards.rule VALUES ('A', 'RETURN', 1, 200, '2026-01-01'), ('B', 'RETURN', 1, 100, '2026-01-01');
INSERT INTO rewards.balance VALUES ('A', 'U1', 1000, 1000), ('B', 'U1', 500, 500);
