-- 39장: Connect가 읽을 손님 표와, Connect가 채울 조회용 표
CREATE TABLE rider (rider_id text PRIMARY KEY, name text NOT NULL, phone text NOT NULL);
-- #region view
CREATE TABLE payout_view (          -- 고객센터가 보는 조회용 표
  event_id text, ride_id text, points int
);
-- #endregion
