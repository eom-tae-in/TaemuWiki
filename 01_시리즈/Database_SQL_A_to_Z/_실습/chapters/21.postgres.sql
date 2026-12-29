-- 21장 실습 SQL (PostgreSQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run postgres 21   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

\c dbbike
-- [21-17] PostgreSQL (승인 DB) (오류 예상)
SET TRANSACTION ISOLATION LEVEL SERIALIZABLE;
BEGIN;
SHOW transaction_isolation;
SET TRANSACTION ISOLATION LEVEL SERIALIZABLE;
SHOW transaction_isolation;
SELECT COUNT(*) AS bikes FROM bike;
SET TRANSACTION ISOLATION LEVEL READ COMMITTED;
ROLLBACK;
