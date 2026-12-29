-- 고정 경로(57장)를 돌려 보고 더한 표예요. 같은 대여를 알리는 사건이 둘이어도 한 번만 세요
-- #region counted
CREATE TABLE counted_returns (                   -- 통계가 이미 센 대여. 판마다 따로
  version text NOT NULL, tenant_id text NOT NULL, ride_id bigint NOT NULL,
  PRIMARY KEY (version, tenant_id, ride_id)
);
-- #endregion
