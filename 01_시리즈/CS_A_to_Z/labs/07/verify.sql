\pset footer off
set search_path = pebble;
-- region verify
select tenant_id || '/' || bike_id as bike, status, version,
       (select count(*) from rental_approval a
         where (a.tenant_id, a.bike_id) = (b.tenant_id, b.bike_id) and a.released_at is null) as active_approvals
  from bike b order by 1;

-- 어긋난 것이 하나라도 있으면 줄이 나와요. 아무것도 안 나와야 정상이에요
select 'HELD인데 승인이 없음' as problem, tenant_id, bike_id from bike b
 where status = 'HELD' and not exists (select 1 from rental_approval a
       where (a.tenant_id, a.bike_id) = (b.tenant_id, b.bike_id) and a.released_at is null)
union all
select 'AVAILABLE인데 승인이 있음', tenant_id, bike_id from bike b
 where status = 'AVAILABLE' and exists (select 1 from rental_approval a
       where (a.tenant_id, a.bike_id) = (b.tenant_id, b.bike_id) and a.released_at is null)
union all
select '결과가 없는 멱등 기록', tenant_id, idem_key from idempotency_record where approval_id is null;
-- endregion
