-- 25장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql 25   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

-- [25-02] MySQL (변동)
SELECT storage_engines->>'$.InnoDB.LSN' AS log_now,
       storage_engines->>'$.InnoDB.LSN_checkpoint' AS last_checkpoint,
       storage_engines->>'$.InnoDB.LSN'
         - storage_engines->>'$.InnoDB.LSN_checkpoint' AS bytes_to_redo
FROM performance_schema.log_status;

USE dbperf;
-- [25-05] MySQL (성능 DB)
CREATE TABLE ride_copy LIKE rental;
INSERT INTO ride_copy SELECT * FROM rental;
SELECT file_size AS before_delete
FROM information_schema.innodb_tablespaces WHERE name = 'dbperf/ride_copy';
DELETE FROM ride_copy WHERE tenant_id = 'A' AND ride_state = 'CLOSED';
DO SLEEP(2);
SELECT file_size AS after_delete
FROM information_schema.innodb_tablespaces WHERE name = 'dbperf/ride_copy';
OPTIMIZE TABLE ride_copy;
SELECT file_size AS after_optimize
FROM information_schema.innodb_tablespaces WHERE name = 'dbperf/ride_copy';
DROP TABLE ride_copy;
