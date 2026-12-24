-- 격리 창구의 장부. 격리 토픽의 사본을 "처음 있던 자리"마다 한 줄로 모아요.
-- #region quarantine
CREATE TABLE quarantine (
  ticket      bigint GENERATED ALWAYS AS IDENTITY UNIQUE,   -- 사람이 부르는 번호
  origin      text,                    -- 처음 있던 자리. 예: returns-0@1
  consumer    text,                    -- 누가 처리하다 실패했나
  record_key  text NOT NULL,
  body        text NOT NULL,           -- 원본 그대로. 고치지 않아요
  reason      text NOT NULL,
  state       text NOT NULL DEFAULT 'OPEN',   -- OPEN → SENT → DONE 또는 CLOSED
  failed      int  NOT NULL DEFAULT 1,        -- 격리된 횟수
  PRIMARY KEY (origin, consumer)
);
CREATE TABLE quarantine_log (          -- 누가 언제 무엇을 했나. 더하기만 해요
  seq bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  ticket bigint NOT NULL, who text NOT NULL, did text NOT NULL,
  at timestamptz NOT NULL DEFAULT now()
);
-- #endregion
