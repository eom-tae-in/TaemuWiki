-- 가까운 대여소 5곳을 인덱스 없이, 그리고 GiST 인덱스로 찾아요
\pset footer off
create temp table station as
  select i as id, point(30000 * random(), 30000 * random()) as location
  from generate_series(1, 50000) i;
analyze station;

\echo '[1] 인덱스 없이'
explain (analyze, costs off, timing off, buffers off, summary off)
select id from station order by location <-> point '(15000,15000)' limit 5;

create index on station using gist (location);
analyze station;

\echo '[2] GiST 인덱스로'
explain (analyze, costs off, timing off, buffers off, summary off)
select id from station order by location <-> point '(15000,15000)' limit 5;

\echo '[3] 두 방법의 답이 같은가'
begin;
create temp table by_index on commit drop as
  select id from station order by location <-> point '(15000,15000)' limit 5;
set local enable_indexscan = off;
select (select array_agg(id order by id) from by_index)
     = (select array_agg(id order by id) from (select id from station order by location <-> point '(15000,15000)' limit 5) t) as same;
commit;
