-- V3(사건 전달)에서 더한 표예요
-- #region stats
CREATE TABLE daily_returns (                     -- 읽기만 하려고 만든 표. 지워도 사건에서 다시 만들어요
  version   text NOT NULL,                       -- 만든 방법의 판. 새 방법은 새 판에 따로 쌓아요
  tenant_id text NOT NULL,
  day       date NOT NULL,                       -- 한국 날짜
  returns   int  NOT NULL,
  PRIMARY KEY (version, tenant_id, day)
);
CREATE TABLE read_model (name text PRIMARY KEY, version text NOT NULL);   -- 지금 화면이 보는 판
INSERT INTO read_model VALUES ('daily_returns', 'v1');
-- #endregion
-- #region notices
CREATE TABLE notices (                           -- 반납 알림. 대여 하나에 한 통
  tenant_id text NOT NULL, ride_id bigint NOT NULL,
  accepted_at timestamptz NOT NULL DEFAULT now(),  -- 발송사가 받아 준 때. 이용자가 읽은 때가 아니에요
  PRIMARY KEY (tenant_id, ride_id)
);
-- #endregion
