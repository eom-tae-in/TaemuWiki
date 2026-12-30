create database if not exists t; use t; drop table if exists log15, log45, log6;
create table log15(ip varchar(15)); insert into log15 values ('2001:db8:1:1::10');
create table log45(ip varchar(45)); insert into log45 values ('2001:db8:1:1::10'), ('2001:db8:1:1:0:0:0:10');
create table log6(ip inet6);        insert into log6  values ('2001:db8:1:1::10'), ('2001:db8:1:1:0:0:0:10'), ('203.0.113.64');
select 'varchar(45)' as 칸, count(*) as 찾은_줄 from log45 where ip = '2001:db8:1:1::10' union all select 'inet6', count(*) from log6 where ip = '2001:db8:1:1::10';
select ip, hex(ip) from log6;
