create table if not exists orders (id int primary key, bike varchar(20), price int, status varchar(20));
create table if not exists reservations (id int auto_increment primary key, bike int, day_no int, who varchar(20), idem varchar(40) unique, constraint one_per_day unique (bike, day_no));
insert into orders values (1, '바다', 3000, 'WAITING');
insert into orders values (2, '하늘', 5000, 'PAID');
