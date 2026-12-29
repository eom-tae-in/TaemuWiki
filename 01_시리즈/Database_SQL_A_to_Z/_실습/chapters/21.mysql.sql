-- 21장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql 21   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

USE dbbike;
-- [21-16] MySQL (승인 DB) (오류 예상)
SET TRANSACTION ISOLATION LEVEL SERIALIZABLE;
BEGIN;
SELECT COUNT(*) AS bikes FROM bike;
SELECT trx_isolation_level FROM information_schema.innodb_trx
WHERE trx_mysql_thread_id = CONNECTION_ID();
SET TRANSACTION ISOLATION LEVEL READ COMMITTED;
COMMIT;
