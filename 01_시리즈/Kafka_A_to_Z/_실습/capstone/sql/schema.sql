-- 서비스마다 계정과 스키마가 따로예요. 남의 표는 볼 수도 없어요.
-- #region owners
CREATE ROLE rental LOGIN PASSWORD :'pw';
CREATE SCHEMA rental AUTHORIZATION rental;
CREATE ROLE rewards LOGIN PASSWORD :'pw';
CREATE SCHEMA rewards AUTHORIZATION rewards;
CREATE ROLE stats LOGIN PASSWORD :'pw';
CREATE SCHEMA stats AUTHORIZATION stats;
CREATE ROLE maps LOGIN PASSWORD :'pw';
CREATE SCHEMA maps AUTHORIZATION maps;
CREATE ROLE notify LOGIN PASSWORD :'pw';
CREATE SCHEMA notify AUTHORIZATION notify;
-- #endregion

SET ROLE rental;
-- #region rental
CREATE TABLE rental.bike (                -- 자전거의 지금 상태. 원본이에요
  tenant_id text, bike_id text,
  state   text   NOT NULL,                -- AVAILABLE 또는 IN_USE
  version bigint NOT NULL,                -- 바뀔 때마다 1씩 커져요
  ride_id text,
  PRIMARY KEY (tenant_id, bike_id)
);
CREATE TABLE rental.ride (                -- 대여 한 번
  tenant_id text, ride_id text,
  request_id text NOT NULL,               -- 앱이 정한 요청 번호. 다시 눌러도 같아요
  user_id text NOT NULL, bike_id text NOT NULL,
  state   text NOT NULL DEFAULT 'RIDING', -- RIDING 또는 RETURNED
  rented_at   timestamptz NOT NULL DEFAULT now(),
  returned_at timestamptz,
  event_id    text,                       -- 반납 사건의 번호. 한 번만 정해요
  rented_version bigint NOT NULL,         -- 빌렸을 때 자전거의 버전
  bike_version   bigint,                  -- 반납했을 때 자전거의 버전
  PRIMARY KEY (tenant_id, ride_id),
  UNIQUE (tenant_id, request_id)
);
-- #endregion
-- #region outbox
CREATE TABLE rental.outbox (
  seq        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  event_id   text NOT NULL,
  topic      text NOT NULL,
  record_key text NOT NULL,
  body       text NOT NULL,
  trace_id   text NOT NULL,               -- 한 요청을 끝까지 따라가는 번호
  created_at timestamptz NOT NULL DEFAULT now(),
  sent_at    timestamptz,                 -- 브로커의 답을 받은 때
  sent_to    text                         -- 앉은 자리. 예: returns-2@0
);
CREATE INDEX outbox_waiting ON rental.outbox (seq) WHERE sent_at IS NULL;
-- #endregion
CREATE SEQUENCE rental.ride_a; CREATE SEQUENCE rental.ride_b; CREATE SEQUENCE rental.ride_c;
CREATE SEQUENCE rental.event;
RESET ROLE;

SET ROLE rewards;
-- #region rewards
CREATE TABLE rewards.rule (               -- 지급 규칙. 고치지 않고 새 판을 더해요
  tenant_id text, rule text, version int,
  points int NOT NULL, starts_at timestamptz NOT NULL,
  PRIMARY KEY (tenant_id, rule, version)
);
CREATE TABLE rewards.inbox (              -- 수신 기록: 이 사건을 본 적이 있나?
  tenant_id text, event_id text,
  content text NOT NULL,
  origin  text NOT NULL, trace_id text, received_at timestamptz NOT NULL DEFAULT clock_timestamp(),
  PRIMARY KEY (tenant_id, event_id)
);
CREATE TABLE rewards.payout (             -- 지급 원장: 이 대여에 준 적이 있나?
  tenant_id text, ride_id text, rule text,
  rule_version int  NOT NULL,             -- 어떤 규칙의 몇째 판으로 줬나
  user_id      text NOT NULL,
  points       int  NOT NULL,
  event_id     text NOT NULL,             -- 처음 지급하게 한 사건
  paid_at timestamptz NOT NULL DEFAULT clock_timestamp(),
  PRIMARY KEY (tenant_id, ride_id, rule)
);
-- #endregion
CREATE TABLE rewards.conflict (
  origin text PRIMARY KEY, tenant_id text NOT NULL, ride_id text NOT NULL, event_id text NOT NULL,
  reason text NOT NULL, content text NOT NULL, state text NOT NULL DEFAULT 'OPEN', at timestamptz NOT NULL DEFAULT clock_timestamp()
);
CREATE TABLE rewards.balance (tenant_id text, user_id text, opening int NOT NULL DEFAULT 0, points int NOT NULL, PRIMARY KEY (tenant_id, user_id));
CREATE TABLE rewards.quarantine (
  ticket bigint GENERATED ALWAYS AS IDENTITY UNIQUE, origin text PRIMARY KEY,
  record_key text, body text, trace_id text, reason text NOT NULL,
  state text NOT NULL DEFAULT 'OPEN',     -- OPEN → SENT → DONE 또는 CLOSED
  failed int NOT NULL DEFAULT 1, at timestamptz NOT NULL DEFAULT clock_timestamp()
);
CREATE TABLE rewards.quarantine_log (seq bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, ticket bigint NOT NULL, who text NOT NULL, did text NOT NULL, at timestamptz NOT NULL DEFAULT clock_timestamp());
RESET ROLE;

SET ROLE stats;
-- #region stats
CREATE TABLE stats.counted (              -- 이미 센 대여. 사건 번호가 달라도 한 번이에요
  tenant_id text, ride_id text, day date NOT NULL, event_id text NOT NULL,
  origin text NOT NULL, trace_id text, at timestamptz NOT NULL DEFAULT clock_timestamp(),
  PRIMARY KEY (tenant_id, ride_id)
);
CREATE TABLE stats.daily (tenant_id text, day date, returns int NOT NULL, PRIMARY KEY (tenant_id, day));
-- #endregion
RESET ROLE;

SET ROLE maps;
-- #region maps
CREATE TABLE maps.bike_view (             -- 지도에 보여 줄 사본. 버전이 큰 것만 남겨요
  tenant_id text, bike_id text, state text NOT NULL, version bigint NOT NULL,
  origin text NOT NULL, seen_at timestamptz NOT NULL DEFAULT clock_timestamp(),
  PRIMARY KEY (tenant_id, bike_id)
);
-- #endregion
CREATE TABLE maps.arrival (seq bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, tenant_id text, bike_id text, version bigint, origin text, trace_id text, taken boolean NOT NULL, at timestamptz NOT NULL DEFAULT clock_timestamp());
RESET ROLE;

SET ROLE notify;
CREATE TABLE notify.message (tenant_id text, ride_id text, kind text, state text NOT NULL, origin text NOT NULL, trace_id text, at timestamptz NOT NULL DEFAULT clock_timestamp(), PRIMARY KEY (tenant_id, ride_id, kind));
CREATE TABLE notify.phone (idem_key text PRIMARY KEY, body text NOT NULL, calls int NOT NULL DEFAULT 1);     -- 흉내 낸 바깥 문자 서비스. 같은 번호의 요청은 한 번만 보내요
RESET ROLE;
