-- 승인 한 건을 처리해요. psql 변수 tenant, user, key, bike, fail이 필요해요.
\set ON_ERROR_STOP on
\set QUIET on
set search_path = pebble;
-- region approve
begin;
-- 멱등 기록부터. 이 부탁을 처음 받았나? 같은 키가 처리 중이면 그 결과가 정해질 때까지 여기서 기다려요
with claimed as (
  insert into idempotency_record (tenant_id, user_id, operation, idem_key, request)
  values (:'tenant', :'user', 'APPROVE', :'key', jsonb_build_object('bike_id', :'bike'))
  on conflict do nothing
  returning 1
) select count(*) = 1 as first from claimed \gset

\if :first
  -- 조건부 갱신. 아직 AVAILABLE일 때만 바꿔요. 바뀐 행이 0개면 누가 먼저 가져간 거예요
  with held as (
    update bike set status = 'HELD', version = version + 1
    where tenant_id = :'tenant' and bike_id = :'bike' and status = 'AVAILABLE'
    returning 1
  ) select count(*) = 1 as won from held \gset
  \if :won
    \if :fail
      \echo '  예외 발생! 자전거는 바꿨지만 승인 기록은 아직 없어요. 롤백해요'
      rollback;
      \quit
    \endif
    -- 승인 기록과 다시 보낼 결과를 같은 트랜잭션에 남겨요
    insert into rental_approval (tenant_id, bike_id, user_id) values (:'tenant', :'bike', :'user') returning approval_id \gset
    update idempotency_record set approval_id = :approval_id
     where (tenant_id, user_id, operation, idem_key) = (:'tenant', :'user', 'APPROVE', :'key');
    commit;
    \echo '  201 R':approval_id :tenant/:bike 'HELD'
  \else
    rollback;                                            -- 멱등 기록도 함께 사라져요
    \echo '  409 BIKE_UNAVAILABLE'
  \endif
\else
  select r.request = jsonb_build_object('bike_id', :'bike') as same, r.approval_id
    from idempotency_record r
   where (tenant_id, user_id, operation, idem_key) = (:'tenant', :'user', 'APPROVE', :'key') \gset
  commit;
  \if :same
    \echo '  201 R':approval_id :tenant/:bike 'HELD (저장된 결과)'
  \else
    \echo '  409 KEY_REUSED'
  \endif
\endif
-- endregion
