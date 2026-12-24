-- 보상 서비스의 표. 여러 서버가 같은 표에 함께 적어요.
-- #region inbox
CREATE TABLE inbox (                     -- 수신 기록: 이 사건을 처리한 적이 있나?
  tenant_id text, consumer text, event_id text,
  content     text NOT NULL,             -- 업무 값만 이어 붙인 것(비교용)
  received_at timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (tenant_id, consumer, event_id)
);
CREATE TABLE payout (                    -- 지급 원장: 이 대여에 이 규칙으로 준 적이 있나?
  tenant_id text, ride_id text, reward_rule text,
  user_id   text NOT NULL,
  points    int  NOT NULL,
  event_id  text NOT NULL,               -- 처음 지급하게 한 사건
  paid_at   timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (tenant_id, ride_id, reward_rule)
);
-- #endregion
-- #region conflict
CREATE TABLE conflict (                  -- 충돌 보관: 사람이 봐야 하는 것
  cluster_id text, topic_id text, partition_no int, source_offset bigint,
  consumer text,
  event_id text NOT NULL, reason text NOT NULL, content text NOT NULL,
  state text NOT NULL DEFAULT 'OPEN',    -- OPEN → RESOLVED
  PRIMARY KEY (cluster_id, topic_id, partition_no, source_offset, consumer)
);
CREATE TABLE balance (                   -- 화면에 빨리 보여 줄 잔액. 원장에서 다시 만들 수 있어요
  tenant_id text, user_id text, points int NOT NULL,
  PRIMARY KEY (tenant_id, user_id)
);
-- #endregion
