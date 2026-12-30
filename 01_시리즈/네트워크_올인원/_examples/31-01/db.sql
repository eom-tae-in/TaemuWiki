CREATE TABLE bike (id INT PRIMARY KEY, name VARCHAR(20));
INSERT INTO bike SELECT seq, CONCAT('bike-', seq) FROM seq_1_to_100;
