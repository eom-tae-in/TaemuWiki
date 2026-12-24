-- #region clock
CREATE TABLE charge (
  rental_id  VARCHAR(20) PRIMARY KEY,
  charged_at DATETIME NOT NULL,                              -- 앱이 시계에게 물어 넣어요
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP     -- DB가 자기 시계로 넣어요
);
INSERT INTO charge (rental_id, charged_at) VALUES ('R1', '2026-05-18 01:00:37');
SELECT charged_at, created_at, charged_at = created_at AS same FROM charge;
-- #endregion
