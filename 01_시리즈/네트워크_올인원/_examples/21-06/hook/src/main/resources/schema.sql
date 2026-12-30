CREATE TABLE inbox (                       -- 받은 알림을 적어 두는 장부
  id   VARCHAR(64) PRIMARY KEY,            -- webhook-id. 같은 알림은 두 번 들어가지 않아요
  body VARCHAR(4000) NOT NULL,
  got  TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  done BOOLEAN DEFAULT FALSE
);
CREATE TABLE orders (id BIGINT PRIMARY KEY, state VARCHAR(20), points INT);
INSERT INTO orders VALUES (31, 'waiting', 0), (32, 'waiting', 0);
