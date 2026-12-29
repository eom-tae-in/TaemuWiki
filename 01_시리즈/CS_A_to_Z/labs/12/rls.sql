-- 지역 경계를 DB에서 한 번 더 지켜요. 실습용 스키마 guard12를 만들고 끝나면 지워요.
drop schema if exists guard12 cascade; create schema guard12; set search_path = guard12;
create table bike (tenant_id text, bike_id text, status text, primary key (tenant_id, bike_id));
insert into bike values ('A','B17','AVAILABLE'), ('A','B18','AVAILABLE'), ('B','B17','AVAILABLE');

\echo [1] 조건에서 지역을 빠뜨린 갱신
begin; update bike set status = 'HELD' where bike_id = 'B17'; select * from bike order by 1, 2; rollback;

\echo [2] 지역을 넣은 갱신
begin; update bike set status = 'HELD' where tenant_id = 'A' and bike_id = 'B17'; rollback;

\echo [3] 행 수준 보안을 켜고, 앱 전용 역할로 지역을 빠뜨린 똑같은 문장을 실행
create role rental_app nologin; grant usage on schema guard12 to rental_app; grant select, update on bike to rental_app;
-- region rls
alter table bike enable row level security;
create policy same_region on bike
  using (tenant_id = current_setting('app.region', true));
-- endregion
begin; set local role rental_app; set local app.region = 'A';
update bike set status = 'HELD' where bike_id = 'B17'; select * from bike order by 1, 2; rollback;

\echo [4] 지역을 정하는 것을 잊으면
begin; set local role rental_app; select count(*) as 보이는_행 from bike; rollback;

\echo [5] 표의 주인이나 관리자로 접속하면 정책을 건너뛰어요
begin; set local app.region = 'A'; select count(*) as 보이는_행 from bike; rollback;

drop schema guard12 cascade; drop role rental_app;
