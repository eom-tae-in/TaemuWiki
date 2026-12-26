-- 자전거의 번호는 지역 안에서만 하나예요. 그래서 열쇠는 언제나 (지역, 번호)예요
create table bikes (
  region  text not null,
  id      text not null,
  status  text not null check (status in ('AVAILABLE','HELD','RIDING')),
  version int  not null,
  primary key (region, id)
);
create table rides (
  id         text primary key,
  region     text not null,
  bike_id    text not null,
  user_id    text not null,
  idem_key   text not null,
  request    text not null,                       -- 같은 키로 다른 요청이 왔는지 견주려고
  status     text not null check (status in ('PENDING','RIDING','CHECKING','RETURNED','CANCELED')),
  created_at timestamptz not null default now(),
  foreign key (region, bike_id) references bikes (region, id),
  unique (user_id, idem_key)                      -- 같은 요청은 대여 하나
);
create unique index one_active_ride on rides (region, bike_id)
  where status in ('PENDING','RIDING','CHECKING');     -- 자전거 한 대에 살아 있는 대여는 하나
create table commands (
  id        text primary key,
  ride_id   text not null references rides (id),
  kind      text not null,
  status    text not null check (status in ('READY','SENT','CONFIRMED','UNKNOWN','REJECTED')),
  attempts  int  not null default 0,
  next_at   timestamptz not null default now(),
  created_at timestamptz not null default now(),
  unique (ride_id, kind)                          -- 대여 하나에 잠금 풀기 명령은 하나
);
create index commands_due on commands (next_at) where status in ('READY','SENT','UNKNOWN');
