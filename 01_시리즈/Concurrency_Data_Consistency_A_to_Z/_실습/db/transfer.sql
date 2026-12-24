-- 39장: 좌석 예약, 선착순 쿠폰, 포인트 송금. 자전거에서 배운 것을 옮겨 봐요
DROP TABLE IF EXISTS seat;
DROP TABLE IF EXISTS booking;
-- #region seat
CREATE TABLE seat (
    show_id VARCHAR(8) NOT NULL,
    seat_no VARCHAR(8) NOT NULL,
    booking_id VARCHAR(24) NULL,             -- 지금 누구 것인가
    hold_until TIMESTAMP(6) NULL,            -- 결제를 언제까지 기다리나
    paid INTEGER NOT NULL,
    PRIMARY KEY (show_id, seat_no)
);
CREATE TABLE booking (
    booking_id VARCHAR(24) PRIMARY KEY,
    member_id VARCHAR(24) NOT NULL,
    seat_count INTEGER NOT NULL
);
-- #endregion
DROP TABLE IF EXISTS coupon_issue;
DROP TABLE IF EXISTS coupon;
-- #region coupon
CREATE TABLE coupon (
    coupon_id VARCHAR(24) PRIMARY KEY,
    left_count INTEGER NOT NULL,
    CHECK (left_count >= 0)
);
CREATE TABLE coupon_issue (
    coupon_id VARCHAR(24) NOT NULL,
    member_id VARCHAR(24) NOT NULL,
    PRIMARY KEY (coupon_id, member_id)       -- 한 사람에 한 장
);
-- #endregion
INSERT INTO coupon VALUES ('SPRING', 100);
DROP TABLE IF EXISTS point_entry;
DROP TABLE IF EXISTS point_account;
-- #region point
CREATE TABLE point_account (
    member_id VARCHAR(24) PRIMARY KEY,
    balance INTEGER NOT NULL,
    CHECK (balance >= 0)
);
CREATE TABLE point_entry (                   -- 옮길 때마다 두 줄, 합은 0
    transfer_id VARCHAR(40) NOT NULL,        -- 손님이 만든 요청 번호
    member_id VARCHAR(24) NOT NULL,
    amount INTEGER NOT NULL,
    PRIMARY KEY (transfer_id, member_id)
);
-- #endregion
INSERT INTO point_account VALUES ('M1', 1000), ('M2', 1000), ('M3', 1000), ('M4', 1000);
