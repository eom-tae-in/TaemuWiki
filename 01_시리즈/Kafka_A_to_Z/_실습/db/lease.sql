-- 릴레이를 여러 대 켤 때 더하는 칸
-- #region lease
ALTER TABLE outbox ADD owner       text,            -- 지금 맡은 릴레이
                   ADD lease_until timestamptz,     -- 이때까지 못 끝내면 남이 가져가요
                   ADD attempts    int NOT NULL DEFAULT 0;
-- #endregion
