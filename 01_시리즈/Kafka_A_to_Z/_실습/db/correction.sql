-- 원장은 고치지 않고 줄을 더해서 바로잡아요. 보정마다 자기 업무 키가 있어요.
-- #region correction
CREATE TABLE correction (
  tenant_id text, ticket text,              -- 보정 건의 이름. 두 번 실행해도 한 번만 들어가요
  ride_id text NOT NULL, user_id text NOT NULL,
  points int NOT NULL,                      -- 더 줄 것은 +, 거둘 것은 -
  reason text NOT NULL, approved_by text NOT NULL,
  made_at timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (tenant_id, ticket)
);
-- #endregion
