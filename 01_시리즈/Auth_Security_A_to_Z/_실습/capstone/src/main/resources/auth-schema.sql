-- 인가 서버의 표. 대여 서비스는 이 DB를 열지 않아요.
CREATE TABLE member (
  id         VARCHAR(20) PRIMARY KEY,
  email      VARCHAR(80) NOT NULL,            -- 연락처. 사람을 구별하는 열쇠가 아니에요
  secret     VARCHAR(200) NOT NULL,           -- {bcrypt}로 저장한 값
  role       VARCHAR(20) NOT NULL,
  active     BOOLEAN DEFAULT TRUE NOT NULL
);
CREATE TABLE social_link (                    -- 외부 계정 하나는 회원 하나에만
  issuer     VARCHAR(120) NOT NULL,
  subject    VARCHAR(120) NOT NULL,
  member     VARCHAR(20) NOT NULL REFERENCES member,
  linked_at  TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (issuer, subject)
);
CREATE TABLE login (                          -- 로그인 하나 = 기기 하나 = 갱신 계열 하나
  sid        VARCHAR(100) PRIMARY KEY,
  member     VARCHAR(20) NOT NULL,
  client     VARCHAR(100) NOT NULL,
  device     VARCHAR(40),
  started_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
  ended_at   TIMESTAMP WITH TIME ZONE,
  why        VARCHAR(40)
);
CREATE TABLE used_refresh (                   -- 이미 쓴 갱신 토큰의 해시
  hash       VARCHAR(64) PRIMARY KEY,
  sid        VARCHAR(100) NOT NULL REFERENCES login
);
CREATE TABLE outbox (                         -- 다른 서비스에 알릴 일
  no         BIGINT AUTO_INCREMENT PRIMARY KEY,
  target     VARCHAR(20) NOT NULL,
  sids       VARCHAR(2000) NOT NULL,
  sent_at    TIMESTAMP WITH TIME ZONE
);
CREATE TABLE audit (
  no         BIGINT AUTO_INCREMENT PRIMARY KEY,
  at         TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
  who        VARCHAR(20) NOT NULL,
  what       VARCHAR(40) NOT NULL,
  target     VARCHAR(100) NOT NULL
);
