-- 옛 코드와 새 코드가 함께 도는 동안 열 이름을 바꿔요. station → station_id
\set QUIET on
\set VERBOSITY terse
set client_min_messages = warning;
drop schema if exists compat cascade; create schema compat; set search_path = compat;
create table rental (rental_id text primary key, station text not null);
insert into rental values ('R1', 'S7');
\echo '[한 번에 바꾸기] 열 이름을 바로 바꾸면'
begin; alter table rental rename column station to station_id;
\echo '  옛 코드가 넣기:'
insert into rental (rental_id, station) values ('R2', 'S7');
rollback;
\echo '[나눠서 바꾸기] 넓히고, 옮기고, 좁히기'
\echo '  1 넓히기: 새 열을 비어 있어도 되게 더하고, 양쪽을 맞추는 트리거를 둬요'
alter table rental add column station_id text;
create function fill_both() returns trigger language plpgsql as $$ begin new.station_id := coalesce(new.station_id, new.station); new.station := coalesce(new.station, new.station_id); return new; end $$;
create trigger fill_both before insert or update on rental for each row execute function fill_both();
insert into rental (rental_id, station) values ('R2', 'S7');
insert into rental (rental_id, station_id) values ('R3', 'S9');
\echo '    옛 코드가 넣은 R2, 새 코드가 넣은 R3'
select * from rental order by 1;
\echo '  2 옮기기: 옛 줄을 채워요'
update rental set station_id = station where station_id is null;
\echo '    비어 있는 줄 수'
select count(*) from rental where station_id is null;
\echo '  3 좁히기: 옛 코드가 모두 내려간 뒤에만'
alter table rental alter column station_id set not null; drop trigger fill_both on rental; drop function fill_both(); alter table rental drop column station;
insert into rental (rental_id, station_id) values ('R4', 'S9');
select * from rental order by 1;
drop schema compat cascade;
