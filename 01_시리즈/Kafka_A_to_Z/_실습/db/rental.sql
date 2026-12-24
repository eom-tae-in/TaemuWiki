-- 대여 시작의 진행표(우리 DB)와, 흉내 낸 결제사와 자물쇠(남의 것)
-- #region saga
CREATE TABLE saga (
  ride_id text PRIMARY KEY,
  step    text NOT NULL            -- PAY → UNLOCK → DONE,  안 되면 REFUND → CANCELLED
);
-- #endregion
CREATE TABLE bank (idem_key text PRIMARY KEY, ride_id text NOT NULL, won int NOT NULL);
CREATE TABLE lock (ride_id text PRIMARY KEY, opened boolean NOT NULL);
