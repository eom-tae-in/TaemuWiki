-- 29장: 합계는 같은데 건별로는 틀린 데이터. 유일 키가 없던 시절의 기록이라고 봐요
DROP TABLE IF EXISTS paid_log;
DROP TABLE IF EXISTS should_pay;
CREATE TABLE should_pay (                -- 반납 기록에서 뽑은 "줘야 할 것"
    ride_id VARCHAR(24) PRIMARY KEY,
    points INTEGER NOT NULL
);
CREATE TABLE paid_log (                  -- 실제로 준 것. 일부러 유일 키가 없어요
    ride_id VARCHAR(24) NOT NULL,
    points INTEGER NOT NULL
);
INSERT INTO should_pay VALUES ('R1', 200), ('R2', 200), ('R3', 200);
INSERT INTO paid_log VALUES ('R1', 200), ('R1', 200), ('R9', 200);
