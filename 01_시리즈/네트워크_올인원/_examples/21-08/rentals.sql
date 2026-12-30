-- 대여 100만 건. 시각은 초 단위라 같은 시각이 여럿 있어요
CREATE TABLE rentals (id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id INT NOT NULL, bike_id INT NOT NULL,
  started_at DATETIME NOT NULL, minutes INT NOT NULL, memo CHAR(100) NOT NULL DEFAULT '', KEY newest (started_at, id));
SET SESSION cte_max_recursion_depth = 1000000;
INSERT INTO rentals (user_id, bike_id, started_at, minutes)
  WITH RECURSIVE n (i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 1000000)
  SELECT i % 5000, i % 300, '2026-01-01' + INTERVAL (i DIV 3) * 60 SECOND, 5 + i % 50 FROM n;
ANALYZE TABLE rentals;
