create user payment password 'payment';
create database payment owner payment;
revoke connect on database cafe from public;       -- 결제 계정은 카페 DB에 들어갈 수 없어요
