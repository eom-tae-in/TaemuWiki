-- 통합 프로젝트의 스키마와 고정 데이터예요. 07번의 표 세 개에 '알릴 일' 표 하나를 더했어요. 실행할 때마다 처음 상태로 되돌려요.
drop schema if exists pebble18 cascade;
create schema pebble18;
set search_path = pebble18;

-- region tables
create table bike (
  tenant_id text not null, bike_id text not null,
  status    text not null check (status in ('AVAILABLE', 'HELD')),
  version   integer not null,
  primary key (tenant_id, bike_id));

create table rental_approval (
  approval_id bigint generated always as identity primary key,
  tenant_id text not null, bike_id text not null, user_id text not null,
  idem_key text,                                              -- '표를 하나 줄인 구현'만 채워요
  approved_at timestamptz not null default now(), released_at timestamptz,
  foreign key (tenant_id, bike_id) references bike);
create unique index one_active_approval on rental_approval (tenant_id, bike_id) where released_at is null;
create unique index one_approval_per_key on rental_approval (tenant_id, user_id, idem_key);

create table idempotency_record (
  tenant_id text not null, user_id text not null, operation text not null, idem_key text not null,
  request jsonb not null, approval_id bigint references rental_approval,
  primary key (tenant_id, user_id, operation, idem_key));

create table outbox (                                         -- 커밋과 함께 남기는 '알릴 일'. 지도와 통계가 나중에 읽어요
  event_id bigint generated always as identity primary key,
  kind text not null, tenant_id text not null, bike_id text not null,
  request_id text not null, created_at timestamptz not null default clock_timestamp(), sent_at timestamptz);

create table rental_stats (tenant_id text primary key, held bigint not null);   -- 통계. 알릴 일을 읽은 뒤에 늘어나요
-- endregion

insert into bike values ('A', 'B17', 'AVAILABLE', 7), ('A', 'B18', 'AVAILABLE', 7), ('B', 'B17', 'AVAILABLE', 7);
