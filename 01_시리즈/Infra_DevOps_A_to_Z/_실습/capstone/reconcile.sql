-- 이름 | 깨진 줄의 수를 세는 질의. 모두 0이어야 해요. 읽기만 해요
자전거 한 대에 살아 있는 대여가 둘 | select count(*) from (select 1 from rides where status in ('PENDING','RIDING','CHECKING') group by region, bike_id having count(*) > 1) x
대여는 있는데 명령이 없음 | select count(*) from rides r where not exists (select 1 from commands c where c.ride_id = r.id)
반납했는데 지급이 없음 | select count(*) from rides r where status = 'RETURNED' and not exists (select 1 from ledger l where l.ride_id = r.id and l.rule = 'RETURN')
같은 대여에 두 번 지급 | select count(*) from (select 1 from ledger group by region, ride_id, rule having count(*) > 1) x
원장의 지역이 대여와 다름 | select count(*) from ledger l join rides r on r.id = l.ride_id where r.region <> l.region
빌려 간 자전거가 빈 것으로 보임 | select count(*) from rides r join bikes b on b.region = r.region and b.id = r.bike_id where r.status in ('RIDING','CHECKING') and b.status = 'AVAILABLE'
