-- 대여 서비스의 표. 지역은 어디서나 열쇠의 앞자리예요. 지역이 다르면 같은 R1도 다른 대여예요.
CREATE TABLE region (
  id         VARCHAR(8) PRIMARY KEY,
  rent_open  BOOLEAN DEFAULT TRUE NOT NULL      -- 새 대여만 막아요. 반납은 이 칸을 안 봐요
);
CREATE TABLE membership (
  member     VARCHAR(20), region VARCHAR(8) REFERENCES region,
  role       VARCHAR(12) NOT NULL,              -- RIDER, MANAGER
  until_at   TIMESTAMP WITH TIME ZONE NOT NULL,
  PRIMARY KEY (member, region)
);
CREATE TABLE bike (
  region     VARCHAR(8) REFERENCES region, id VARCHAR(8),
  state      VARCHAR(12) DEFAULT 'FREE' NOT NULL,   -- FREE, RENTED, CHECK
  place      VARCHAR(40) NOT NULL,
  PRIMARY KEY (region, id)
);
CREATE TABLE rental (
  region     VARCHAR(8), id VARCHAR(40),
  owner      VARCHAR(20) NOT NULL,
  bike       VARCHAR(8) NOT NULL,
  ask_key    VARCHAR(64) NOT NULL,              -- 같은 요청을 두 번 받아도 대여는 하나
  state      VARCHAR(16) NOT NULL,              -- ACTIVE, RETURNING, UNKNOWN, REVIEW, CLOSED
  started_at TIMESTAMP WITH TIME ZONE NOT NULL,
  asked_at   TIMESTAMP WITH TIME ZONE,          -- 반납을 청한 때. 요금은 여기서 멈춰요
  fee        INT,
  PRIMARY KEY (region, id),
  FOREIGN KEY (region, bike) REFERENCES bike,
  UNIQUE (owner, ask_key)
);
CREATE TABLE ledger (                           -- 더하기만 해요. 고치거나 지우지 않아요
  no         BIGINT AUTO_INCREMENT PRIMARY KEY,
  region     VARCHAR(8) NOT NULL, rental VARCHAR(40) NOT NULL,
  amount     INT NOT NULL, why VARCHAR(20) NOT NULL,
  UNIQUE (region, rental, why)                  -- 대여 하나에 요금은 한 번
);
CREATE TABLE compensation (
  region     VARCHAR(8), id VARCHAR(8), member VARCHAR(20) NOT NULL,
  amount     INT NOT NULL, public_note VARCHAR(80) NOT NULL, staff_note VARCHAR(80),
  PRIMARY KEY (region, id)
);
CREATE TABLE job (                              -- 재배치 일. 배정받은 기사만, 기한 안에
  region     VARCHAR(8), id VARCHAR(8), tech VARCHAR(20) NOT NULL,
  bike       VARCHAR(8) NOT NULL, to_place VARCHAR(40) NOT NULL,
  until_at   TIMESTAMP WITH TIME ZONE NOT NULL, done BOOLEAN DEFAULT FALSE NOT NULL,
  PRIMARY KEY (region, id)
);
CREATE TABLE delegation (                       -- 운영자가 한 지역을 잠깐 들여다볼 허락
  id         VARCHAR(40) PRIMARY KEY,
  operator   VARCHAR(20) NOT NULL, region VARCHAR(8) NOT NULL REFERENCES region,
  purpose    VARCHAR(80) NOT NULL,
  approved_by VARCHAR(20), until_at TIMESTAMP WITH TIME ZONE NOT NULL,
  CHECK (approved_by IS NULL OR approved_by <> operator)
);
CREATE TABLE lock_command (                     -- 자물쇠에 보낼 일. 번호가 같으면 같은 일
  key_id     VARCHAR(80) PRIMARY KEY,
  region     VARCHAR(8) NOT NULL, rental VARCHAR(40) NOT NULL, bike VARCHAR(8) NOT NULL,
  state      VARCHAR(12) DEFAULT 'READY' NOT NULL,  -- READY, UNKNOWN, DONE
  tries      INT DEFAULT 0 NOT NULL
);
CREATE TABLE push_device (sid VARCHAR(100) PRIMARY KEY, member VARCHAR(20) NOT NULL, token VARCHAR(80) NOT NULL);
CREATE TABLE push_job (no BIGINT AUTO_INCREMENT PRIMARY KEY, member VARCHAR(20) NOT NULL, text VARCHAR(80) NOT NULL, done BOOLEAN DEFAULT FALSE NOT NULL);
CREATE TABLE cut (sid VARCHAR(100) PRIMARY KEY, at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL);
CREATE TABLE audit (
  no         BIGINT AUTO_INCREMENT PRIMARY KEY,
  at         TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
  who        VARCHAR(20) NOT NULL, what VARCHAR(40) NOT NULL,
  target     VARCHAR(80) NOT NULL, result VARCHAR(20) NOT NULL
);
