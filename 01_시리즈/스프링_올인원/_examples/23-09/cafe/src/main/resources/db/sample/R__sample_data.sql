insert into member (name, grade, role)
select v.name, v.grade, v.role from (values ('태인', 'VIP', 'CUSTOMER'), ('민지', 'BASIC', 'CUSTOMER'), ('점주', 'BASIC', 'OWNER')) v (name, grade, role)
where not exists (select 1 from member m where m.name = v.name);

-- 비밀번호는 모두 cafe1234! 이에요. 연습용이라 여기 적어 둬요
insert into login_key (member_id, provider, provider_id, password)
select min(m.id), 'LOCAL', v.login_id, '{bcrypt}$2a$10$s14BEqUj9CZbGMCw1KOaTeP9OTmAYwQnUBz1C/0Lw4l.yrozOSlYu'
from (values ('태인', 'taein'), ('민지', 'minji'), ('점주', 'owner')) v (name, login_id) join member m on m.name = v.name
group by v.login_id
on conflict (provider, provider_id) do nothing;

insert into menu (name, price) values
    ('아메리카노', 4500), ('카페라떼', 5000), ('바닐라라떼', 5500), ('카페모카', 5500), ('콜드브루', 5000),
    ('디카페인 아메리카노', 5000), ('오트라떼', 5800), ('유자차', 5500), ('딸기스무디', 6500), ('치즈케이크', 6800)
on conflict (name) do nothing;

insert into stock (menu_id, quantity) select id, 100 from menu
on conflict (menu_id) do nothing;
