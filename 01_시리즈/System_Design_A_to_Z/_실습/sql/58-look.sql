-- 사고가 났을 때 가장 먼저 묻는 다섯 가지예요. 읽기만 하고, 하나에 1초를 넘기면 스스로 그만둬요
SET statement_timeout = '1s';
-- #region stuck
-- 대여가 어디서 멈췄나. 지난 한 시간의 안 끝난 대여를 단계마다 세요
SELECT r.tenant_id AS 지역, r.state AS 대여, c.status AS 명령,
       count(*) AS 건수, max(now() - r.created_at)::interval(0) AS 가장_오래된
  FROM rides r JOIN lock_commands c ON c.ride_id = r.id
 WHERE r.state IN ('HELD', 'UNKNOWN', 'REVIEW')
   AND r.created_at > now() - interval '1 hour'
 GROUP BY 1, 2, 3 ORDER BY 건수 DESC;
-- #endregion
-- #region blocked
-- 누가 누구를 막고 있나. 막는 쪽이 하던 말까지 보여요
SELECT w.pid AS 기다림, b.pid AS 막는_쪽, b.state AS 막는_쪽_상태,
       (now() - b.xact_start)::interval(0) AS 쥔_시간, left(b.query, 40) AS 마지막_말
  FROM pg_stat_activity w
  CROSS JOIN LATERAL unnest(pg_blocking_pids(w.pid)) AS p(pid)
  JOIN pg_stat_activity b ON b.pid = p.pid
 ORDER BY 쥔_시간 DESC LIMIT 5;
-- #endregion
-- #region seats
-- DB 자리를 누가 쓰나. 한도에 얼마나 가까운가
SELECT datname AS DB, state AS 상태, count(*) AS 연결,
       current_setting('max_connections') AS 한도
  FROM pg_stat_activity WHERE backend_type = 'client backend'
 GROUP BY 1, 2 ORDER BY 연결 DESC;
-- #endregion
-- #region pay
-- 반납했는데 보상이 아직인 대여. 사건이 안 나갔나, 나갔는데 안 받았나
SELECT r.tenant_id AS 지역,
       CASE WHEN o.done_at IS NULL THEN '사건이 아직 안 나감'
            ELSE '나갔는데 지급이 없음' END AS 멈춘_곳,
       count(*) AS 건수, max(now() - r.returned_at)::interval(0) AS 가장_오래된
  FROM rides r JOIN outbox o ON o.ride_id = r.id
 WHERE r.state = 'RETURNED'
   AND NOT EXISTS (SELECT FROM grants g WHERE g.ride_id = r.id)
 GROUP BY 1, 2;
-- #endregion
-- #region denied
-- 지난 한 시간에 거절당한 사람과 많이 가져간 사람
SELECT actor AS 사람, tenant_id AS 지역, action AS 한_일, allowed AS 허락,
       count(*) AS 횟수, sum(row_count) AS 가져간_줄
  FROM access_log WHERE at > now() - interval '1 hour'
 GROUP BY 1, 2, 3, 4 ORDER BY allowed, 횟수 DESC LIMIT 10;
-- #endregion
