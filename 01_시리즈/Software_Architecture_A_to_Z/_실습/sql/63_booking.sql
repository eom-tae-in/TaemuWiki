-- 45분 설계 면접의 넷째 문제. 겹치는 시간에 두 번 예약되지 않는지, 기관이 다르면 괜찮은지 봐요
DROP SCHEMA IF EXISTS s63 CASCADE; CREATE SCHEMA s63; SET search_path = s63, public;
--#region table
CREATE EXTENSION btree_gist;
CREATE TABLE booking (
    org text, booking text, room text NOT NULL,
    during tstzrange NOT NULL, state text NOT NULL,
    PRIMARY KEY (org, booking),
    EXCLUDE USING gist (org WITH =, room WITH =, during WITH &&)
        WHERE (state = 'BOOKED'));
--#endregion
INSERT INTO booking VALUES ('A', '1', '강당', '[2027-01-01 10:00+09, 2027-01-01 12:00+09)', 'BOOKED');
INSERT INTO booking VALUES ('A', '2', '강당', '[2027-01-01 12:00+09, 2027-01-01 13:00+09)', 'BOOKED');
INSERT INTO booking VALUES ('B', '1', '강당', '[2027-01-01 10:00+09, 2027-01-01 12:00+09)', 'BOOKED');
CREATE FUNCTION try(b text, from_ text, to_ text) RETURNS text LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO booking VALUES ('A', b, '강당', tstzrange(('2027-01-01 ' || from_ || '+09')::timestamptz, ('2027-01-01 ' || to_ || '+09')::timestamptz), 'BOOKED');
    RETURN '예약됨';
EXCEPTION WHEN exclusion_violation THEN RETURN '거절 ' || SQLSTATE; END $$;
\pset format unaligned
\pset tuples_only
\pset fieldsep ''
SELECT 'A 10~12시와 A 12~13시, B 10~12시    ' || count(*) || '건 예약됨' FROM booking;
SELECT 'A 11~13시를 더 예약                 ' || try('3', '11:00', '13:00');
UPDATE booking SET state = 'CANCELED' WHERE org = 'A' AND booking = '1';
SELECT 'A 10~12시를 취소하고 10:30~11시     ' || try('4', '10:30', '11:00');
SET client_min_messages = error; DROP SCHEMA s63 CASCADE;
