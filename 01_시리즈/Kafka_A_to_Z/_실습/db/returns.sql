-- 반납 서비스의 표. 업무 표와 보낼 편지함이 같은 DB에 있어요.
CREATE TABLE ride (
  tenant_id text NOT NULL, ride_id text NOT NULL, user_id text NOT NULL, bike_id text NOT NULL,
  state text NOT NULL DEFAULT 'RIDING', returned_at timestamptz,
  PRIMARY KEY (tenant_id, ride_id)
);
-- #region outbox
CREATE TABLE outbox (
  seq        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,  -- 꺼내는 순서
  event_id   text NOT NULL UNIQUE,                             -- 사건이 생길 때 한 번 정해요
  topic      text NOT NULL,
  record_key text NOT NULL,
  body       text NOT NULL,                                    -- 보낼 내용 그대로
  created_at timestamptz NOT NULL DEFAULT now(),
  sent_at    timestamptz                                       -- 브로커의 답을 받은 때
);
CREATE INDEX outbox_waiting ON outbox (seq) WHERE sent_at IS NULL;
-- #endregion
