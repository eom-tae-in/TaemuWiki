-- 13장 실습 SQL (MySQL). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.
-- 실행: ./lab.sh run mysql 13   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)

-- [13-05] MySQL
CREATE TABLE pk_order (id INTEGER PRIMARY KEY, memo VARCHAR(10));
INSERT INTO pk_order
VALUES (5, 'first'), (2, 'second'), (9, 'third'), (1, 'fourth');
SELECT * FROM pk_order;

USE dbperf;
-- [13-07] MySQL (성능 DB) (변동)
CREATE INDEX rental_rider ON rental (rider_id);

SELECT variable_value INTO @before FROM performance_schema.global_status
WHERE variable_name = 'Innodb_buffer_pool_read_requests';
SELECT rental_id, fee_krw FROM rental
WHERE tenant_id = 'A' AND rental_id = 'R037759';
SELECT variable_value - @before AS pages_pk
FROM performance_schema.global_status
WHERE variable_name = 'Innodb_buffer_pool_read_requests';

SELECT variable_value INTO @before FROM performance_schema.global_status
WHERE variable_name = 'Innodb_buffer_pool_read_requests';
SELECT COUNT(rental_id) AS cnt FROM rental WHERE rider_id = 'U258';
SELECT variable_value - @before AS pages_index_only
FROM performance_schema.global_status
WHERE variable_name = 'Innodb_buffer_pool_read_requests';

SELECT variable_value INTO @before FROM performance_schema.global_status
WHERE variable_name = 'Innodb_buffer_pool_read_requests';
SELECT SUM(fee_krw) AS fee_sum FROM rental WHERE rider_id = 'U258';
SELECT variable_value - @before AS pages_with_lookup
FROM performance_schema.global_status
WHERE variable_name = 'Innodb_buffer_pool_read_requests';
