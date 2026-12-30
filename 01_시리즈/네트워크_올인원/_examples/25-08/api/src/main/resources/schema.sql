create table if not exists bikes (id int primary key, state varchar(20));
insert ignore into bikes values (123, 'free'), (124, 'free');
