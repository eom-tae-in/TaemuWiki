-- 돌멩이 서비스의 최소 스키마와 고정 데이터예요. 실행할 때마다 처음 상태로 되돌려요.
drop schema if exists pebble cascade;
create schema pebble;
set search_path = pebble;

-- region tables
create table bike (
  tenant_id text    not null,
  bike_id   text    not null,
  status    text    not null check (status in ('AVAILABLE', 'HELD')),
  version   integer not null check (version >= 0),
  primary key (tenant_id, bike_id)                       -- A/B17과 B/B17은 다른 자전거
);

create table rental_approval (
  approval_id bigint generated always as identity primary key,
  tenant_id   text not null,
  bike_id     text not null,
  user_id     text not null,
  approved_at timestamptz not null default now(),
  released_at timestamptz,                               -- 반납하면 채워요. 진행 중이면 비어 있어요
  foreign key (tenant_id, bike_id) references bike (tenant_id, bike_id)
);

-- 진행 중인 승인은 자전거마다 많아야 하나. 코드가 틀려도 DB가 막아요
create unique index one_active_approval on rental_approval (tenant_id, bike_id) where released_at is null;

create table idempotency_record (
  tenant_id   text not null,
  user_id     text not null,
  operation   text not null,
  idem_key    text not null,
  request     jsonb not null,                            -- 같은 키로 내용을 바꿨는지 비교해요
  approval_id bigint references rental_approval (approval_id),
  primary key (tenant_id, user_id, operation, idem_key)
);
-- endregion

insert into bike values ('A', 'B17', 'AVAILABLE', 7), ('A', 'B18', 'AVAILABLE', 7), ('B', 'B17', 'AVAILABLE', 7);
