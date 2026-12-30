CREATE TABLE payments (id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id INT NOT NULL, amount INT NOT NULL);
CREATE TABLE idem (                        -- 열쇠마다 한 줄. 같은 손님의 같은 열쇠는 두 번 못 들어와요
  user_id VARCHAR(40) NOT NULL, k VARCHAR(100) NOT NULL,
  print   CHAR(64) NOT NULL,               -- 요청 본문의 지문(SHA-256)
  state   VARCHAR(10) NOT NULL, code INT, body VARCHAR(2000),
  started DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (user_id, k));
CREATE TABLE card_company (k VARCHAR(100) PRIMARY KEY, amount INT NOT NULL);   -- 카드사 흉내. 그쪽도 열쇠를 봐요
