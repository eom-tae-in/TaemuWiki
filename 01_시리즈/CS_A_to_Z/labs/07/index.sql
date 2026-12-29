-- 대여 이력 50만 건으로 인덱스와 실행 계획을 봐요
\pset footer off
\set QUIET on
drop schema if exists plan cascade; create schema plan; set search_path = plan;
set max_parallel_workers_per_gather = 0;                       -- 계획을 읽기 쉽게 한 줄기로
create table rental as
  select i as rental_id,
         case when random() < 0.95 then 'A' else 'B' end as tenant_id,   -- 95%가 A 지역
         'U' || (random() * 20000)::int as user_id,
         timestamp '2026-01-01' + random() * interval '350 days' as started_at,
         (random() * 90)::int as minutes
    from generate_series(1, 500000) i;
analyze rental;
\echo '[1] 인덱스 없이 한 사람의 최근 이력 5건'
explain (analyze, costs off, timing off, summary off, buffers on)
select * from rental where tenant_id='A' and user_id='U77' order by started_at desc limit 5;

create index rental_history on rental (tenant_id, user_id, started_at desc);
analyze rental;
\echo '[2] 복합 인덱스 (tenant_id, user_id, started_at desc)'
explain (analyze, costs off, timing off, summary off, buffers on)
select * from rental where tenant_id='A' and user_id='U77' order by started_at desc limit 5;

\echo '[3] 앞 열이 빠진 조건. tenant_id 없이 user_id만'
explain (analyze, costs off, timing off, summary off, buffers on)
select count(*) from rental where user_id='U77';

\echo '[4] 가운데 열이 빠진 조건. started_at은 인덱스에 있지만 범위를 좁히지 못해요'
explain (analyze, costs off, timing off, summary off, buffers on)
select count(*) from rental where tenant_id='B' and started_at >= '2026-12-01';

create index rental_tenant on rental (tenant_id);
\echo '[5] 선택도. 전체의 95%를 가져오는 조건'
explain (analyze, costs off, timing off, summary off, buffers on)
select sum(minutes) from rental where tenant_id='A';
\echo '[6] 선택도. 전체의 5%를 가져오는 조건'
explain (analyze, costs off, timing off, summary off, buffers on)
select sum(minutes) from rental where tenant_id='B';

\echo '[7] 열에 함수를 씌우면'
explain (analyze, costs off, timing off, summary off, buffers on)
select count(*) from rental where tenant_id='A' and lower(user_id)='u77';

\echo '[8] 크기와 쓰기 비용'
select pg_size_pretty(pg_relation_size('rental')) as table_size, pg_size_pretty(pg_relation_size('rental_history')) as history_index;
drop index rental_history, rental_tenant;
\timing on
insert into rental select i, 'A', 'U' || (i % 20000), now(), 10 from generate_series(1, 200000) i;
\timing off
create index on rental (tenant_id, user_id, started_at desc); create index on rental (tenant_id); create index on rental (started_at); create index on rental (user_id);
\echo '   위는 인덱스 0개, 아래는 인덱스 4개일 때 20만 건 넣기'
\timing on
insert into rental select i, 'A', 'U' || (i % 20000), now(), 10 from generate_series(1, 200000) i;
\timing off
drop schema plan cascade;
