-- 서비스마다 DB가 따로예요. 한 거래로 묶을 수 없어요
CREATE DATABASE rental; CREATE DATABASE bike; CREATE DATABASE pay; CREATE DATABASE point;
CREATE TABLE rental.rentals (id INT PRIMARY KEY, bike INT, user VARCHAR(20));
CREATE TABLE rental.outbox  (id BIGINT AUTO_INCREMENT PRIMARY KEY, topic VARCHAR(50), k VARCHAR(50), body VARCHAR(200), sent_at DATETIME(3) NULL);
CREATE TABLE rental.sagas   (id INT PRIMARY KEY, bike INT, user VARCHAR(20), step INT, state VARCHAR(20));
CREATE TABLE bike.bikes     (id INT PRIMARY KEY, held_by INT NULL);
INSERT INTO bike.bikes VALUES (7, NULL), (8, NULL), (9, NULL);
CREATE TABLE pay.payments   (rental INT PRIMARY KEY, user VARCHAR(20), won INT, state VARCHAR(20));
CREATE TABLE pay.wallets    (user VARCHAR(20) PRIMARY KEY, won INT);
INSERT INTO pay.wallets VALUES ('mina', 100000), ('jun', 1000);
CREATE TABLE point.points   (user VARCHAR(20) PRIMARY KEY, total INT);
CREATE TABLE point.done     (event VARCHAR(50) PRIMARY KEY);
