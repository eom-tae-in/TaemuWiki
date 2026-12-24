create user payment password 'payment';
create database payment owner payment;
create user barista password 'barista';
create database barista owner barista;

-- 서로의 DB에는 들어갈 수 없어요
revoke connect on database cafe, payment, barista from public;
grant connect on database cafe to cafe;
grant connect on database payment to payment;
grant connect on database barista to barista;

\connect barista
create extension vector;                            -- 확장은 관리자만 넣을 수 있어요
