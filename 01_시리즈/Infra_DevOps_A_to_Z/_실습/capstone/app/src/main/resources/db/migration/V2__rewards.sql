create table return_events (                      -- 받은 사건을 먼저 적어 둬요 (inbox)
  id          text primary key,
  region      text not null,
  ride_id     text not null,
  fingerprint text not null,                      -- 번호는 같은데 내용이 다른 사건을 찾으려고
  status      text not null check (status in ('READY','DONE','HELD')),
  received_at timestamptz not null default now()
);
create table suspicious_events (                  -- 사람이 봐야 할 사건
  id bigint generated always as identity primary key,
  event_id text not null, reason text not null, body text not null, at timestamptz not null default now()
);
create table wallets (user_id text primary key, balance int not null check (balance >= 0));
create table ledger (
  id      bigint generated always as identity primary key,
  region  text not null,
  ride_id text not null,
  rule    text not null,
  user_id text not null references wallets (user_id),
  points  int  not null,
  event_id text not null,
  at      timestamptz not null default now(),
  unique (region, ride_id, rule)                  -- 같은 대여에 같은 규칙의 지급은 한 번
);
