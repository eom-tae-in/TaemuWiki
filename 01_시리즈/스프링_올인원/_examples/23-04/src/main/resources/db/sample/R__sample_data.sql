insert into member (name, grade) values ('태인', 'VIP'), ('민지', 'BASIC')
on conflict (name) do nothing;

insert into menu (name, price) values ('아메리카노', 4500), ('카페라떼', 5000)
on conflict (name) do nothing;

insert into stock (menu_id, quantity) select id, 100 from menu
on conflict (menu_id) do nothing;
