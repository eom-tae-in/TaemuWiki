-- 운영 안내서의 질문이에요. 모두 읽기만 해요. ?에 찾을 값을 넣어요.
-- 인수 시험의 Papers#runbook이 이 파일을 그대로 읽어 고장 난 상태에 물어요.

-- #region member
-- rental: 이 사람은 이 지역에 지금 속하나
SELECT region AS 지역, role AS 역할,
       until_at > CURRENT_TIMESTAMP AS 지금유효
FROM membership WHERE member = ?;
-- #endregion

-- #region return
-- rental: 끝나지 않은 반납은 어디에 멈춰 있나
SELECT r.id AS 대여, r.state AS 대여상태, c.state AS 명령상태,
       c.tries > 1 AS 다시물음, r.fee AS 요금
FROM rental r JOIN lock_command c ON c.region = r.region AND c.rental = r.id
WHERE r.state IN ('RETURNING', 'UNKNOWN', 'REVIEW') ORDER BY r.asked_at;
-- #endregion

-- #region ended
-- auth: 끝난 로그인의 까닭
SELECT why AS 까닭, COUNT(*) AS 수 FROM login
WHERE ended_at > DATEADD(MINUTE, -10, CURRENT_TIMESTAMP)
GROUP BY why ORDER BY why;
-- #endregion

-- #region unsent
-- auth: 아직 못 알린 끊기
SELECT target AS 받을곳, COUNT(*) AS 안보냄 FROM outbox
WHERE sent_at IS NULL GROUP BY target ORDER BY target;
-- #endregion

-- #region live
-- auth: 이 사람의 살아 있는 로그인
SELECT client AS 앱, device AS 기기 FROM login
WHERE member = ? AND ended_at IS NULL ORDER BY started_at;
-- #endregion

-- #region looked
-- rental: 위임으로 누가 무엇을 봤나
SELECT d.operator AS 본사람, d.purpose AS 까닭, d.approved_by AS 승인,
       a.target AS 본것, COUNT(*) AS 횟수
FROM delegation d JOIN audit a ON a.who = d.operator
     AND a.what = 'RENTAL_READ' AND a.target LIKE d.region || '/%'
WHERE d.id = ? GROUP BY d.operator, d.purpose, d.approved_by, a.target;
-- #endregion

-- #region keys
-- auth: 서명 키를 누가 바꿨나
SELECT who AS 바꾼사람, what AS 한일, COUNT(*) AS 수 FROM audit
WHERE what LIKE 'KEY%' GROUP BY who, what ORDER BY what;
-- #endregion
