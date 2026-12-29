-- 두 곳이 같은 사실을 고칠 때와, 주인에게만 고치게 할 때를 견줘요.
\pset footer off
DROP TABLE IF EXISTS rides, bikes;
CREATE TABLE bikes(bike text PRIMARY KEY, held text, v int NOT NULL);
CREATE TABLE rides(id text PRIMARY KEY, bike text, state text);
INSERT INTO bikes VALUES ('B17', NULL, 7);
\echo '[점검 도구가 직접 고침]'
-- #region both
-- 대여 서비스: R1이 B17을 확보해요
UPDATE bikes SET held = 'R1', v = v + 1 WHERE bike = 'B17' AND held IS NULL;
INSERT INTO rides VALUES ('R1', 'B17', 'ACTIVE');

-- 점검 도구: 어제 받은 목록에 B17이 "이상 없음"이라 비워 둬요
UPDATE bikes SET held = NULL WHERE bike = 'B17';

-- 대여 서비스: 비어 있으니 다음 사람 R2에게 줘요
UPDATE bikes SET held = 'R2', v = v + 1 WHERE bike = 'B17' AND held IS NULL;
INSERT INTO rides VALUES ('R2', 'B17', 'ACTIVE');
-- #endregion
-- #region compare
SELECT bike, count(*) AS "타고 있는 사람", string_agg(id, ', ' ORDER BY id) AS "대여"
  FROM rides WHERE state = 'ACTIVE' GROUP BY bike HAVING count(*) > 1;
-- #endregion
TRUNCATE rides; UPDATE bikes SET held = NULL, v = 7;
\echo '[점검 도구는 주인에게 부탁함]'
UPDATE bikes SET held = 'R1', v = v + 1 WHERE bike = 'B17' AND held IS NULL;
INSERT INTO rides VALUES ('R1', 'B17', 'ACTIVE');
-- #region ask
-- 점검 도구의 부탁: "내가 본 것은 버전 7이에요. 아직 그대로면 비워 주세요"
WITH done AS (
  UPDATE bikes SET held = NULL, v = v + 1
  WHERE bike = 'B17' AND v = 7 AND held IS NULL RETURNING 1)
SELECT count(*) AS "바뀐 줄" FROM done;
-- #endregion
SELECT bike, held AS "주인", v AS "버전" FROM bikes;
SELECT count(*) AS "주인이 둘인 자전거" FROM (SELECT bike FROM rides WHERE state = 'ACTIVE' GROUP BY bike HAVING count(*) > 1) x;
