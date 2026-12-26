-- 실습용 첫 자료예요. 운영에는 이 폴더를 넣지 않아요
insert into bikes values ('A','B17','AVAILABLE',7), ('B','B17','AVAILABLE',3), ('A','B18','AVAILABLE',1) on conflict do nothing;
insert into bikes select 'A', 'L' || g, 'AVAILABLE', 1 from generate_series(1, 500) g on conflict do nothing;
insert into wallets values ('U1', 1000), ('U2', 0) on conflict do nothing;
-- 배포 점검이 빌려 볼 자전거. 진짜 자전거가 없는 지역 T에 둬요 (59장)
insert into bikes values ('T','CHECK','AVAILABLE',1) on conflict do nothing;
insert into wallets values ('CHECK', 0) on conflict do nothing;
insert into wallets select 'V' || g, 0 from generate_series(1, 500) g on conflict do nothing;
