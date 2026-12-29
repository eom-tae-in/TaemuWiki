-- 운영(12부)에서 더한 표예요
-- #region delegations
CREATE TABLE delegations (                       -- 다른 지역을 잠깐 볼 권한. 기한과 까닭 없이는 못 줘요
  id        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  holder    text NOT NULL,                       -- 받은 사람. '소속:사용자'
  tenant_id text NOT NULL,                       -- 볼 수 있게 된 지역
  reason    text NOT NULL,
  granted_by text NOT NULL,
  until_at  timestamptz NOT NULL,
  revoked_at timestamptz,
  CHECK (granted_by <> holder)                   -- 자기가 자기에게 줄 수 없어요
);
-- #endregion
-- #region access
CREATE TABLE access_log (                        -- 운영자가 무엇을 보고 바꿨나. 거절된 시도도 적어요
  id        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  at        timestamptz NOT NULL DEFAULT now(),
  actor     text NOT NULL,
  tenant_id text NOT NULL,
  action    text NOT NULL,
  allowed   boolean NOT NULL,
  row_count int  NOT NULL DEFAULT 0,             -- 몇 줄을 가져갔나
  trace     text
);
CREATE INDEX access_actor ON access_log (actor, at);
-- #endregion
