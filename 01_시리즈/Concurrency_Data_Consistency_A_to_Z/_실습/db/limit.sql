-- 한 회원은 동시에 두 대까지만 빌려요
DROP TABLE IF EXISTS rental_slot;
CREATE TABLE rental_slot (
    rider_id VARCHAR(24) NOT NULL,
    slot_no INTEGER NOT NULL CHECK (slot_no IN (1, 2)),
    bike_id VARCHAR(24) NOT NULL,
    PRIMARY KEY (rider_id, slot_no)
);
INSERT INTO rental_slot VALUES ('U1', 1, 'B17');
