-- NULL, 조인, 집계에서 자주 틀리는 것들이에요
\pset footer off
\pset null '(null)'
\set QUIET on
drop schema if exists b cascade; create schema b; set search_path = b;
create table member (user_id text primary key, name text);
create table rental (rental_id text primary key, user_id text references member, minutes int, coupon text);
create table payment (rental_id text references rental, amount int);
insert into member values ('U1','가람'), ('U2','나래'), ('U3','다온');
insert into rental values ('R1','U1',30,'C10'), ('R2','U1',10,null), ('R3','U2',50,null), ('R4',null,20,null);
insert into payment values ('R1',1000), ('R1',500), ('R3',2000);

\echo '[1] NULL은 값이 아니라 "모름"'
select null = null as "null = null", null <> 'C10' as "null <> C10", null is null as "null is null", 1 in (2, null) as "1 in (2,null)", 1 not in (2, null) as "1 not in (2,null)";
\echo '[2] C10이 아닌 대여를 찾기. 쿠폰을 안 쓴 대여가 빠져요'
select 'coupon <> C10' as query, count(*) from rental where coupon <> 'C10'
union all select 'is distinct from', count(*) from rental where coupon is distinct from 'C10';
\echo '[3] 대여한 적 없는 회원. NOT IN과 NULL'
select 'not in' as query, count(*) from member where user_id not in (select user_id from rental)
union all select 'not exists', count(*) from member m where not exists (select 1 from rental r where r.user_id = m.user_id);
\echo '[4] 세기'
select count(*) as "count(*)", count(coupon) as "count(coupon)", sum(minutes) as sum, avg(minutes)::numeric(5,1) as avg from rental;
\echo '[5] 안쪽 조인과 왼쪽 조인'
select m.name, r.rental_id from member m join rental r using (user_id) order by 1, 2;
select m.name, r.rental_id from member m left join rental r using (user_id) order by 1, 2;
\echo '[6] 조인이 행을 불려서 합이 틀려요. 가람의 이용 시간은 30+10=40분'
select m.name, sum(r.minutes) as wrong_minutes, sum(p.amount) as amount from member m join rental r using (user_id) left join payment p using (rental_id) group by 1 order by 1;
select m.name, sum(r.minutes) as minutes, sum(p.amount) as amount from member m join rental r using (user_id)
  left join (select rental_id, sum(amount) as amount from payment group by 1) p using (rental_id) group by 1 order by 1;
\echo '[7] 묶기 전에 거르기(where)와 묶은 뒤에 거르기(having)'
select user_id, count(*) from rental where minutes >= 20 group by 1 having count(*) >= 1 order by 1;
drop schema b cascade;
