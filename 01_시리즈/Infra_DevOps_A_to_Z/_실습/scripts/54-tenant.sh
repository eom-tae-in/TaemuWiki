# 54장: 지역 A의 담당자에게 B의 대여가 보이나. 코드가 조건을 잊어도 DB가 막게 해요 (합성 자료)
. "$(dirname "$0")/../common.sh"; D=if-tenant-$$; docker run -d --rm --name $D -e POSTGRES_HOST_AUTH_METHOD=trust --tmpfs /var/lib/postgresql/data postgres:17 > /dev/null; undo "docker rm -fv $D"
q() { docker exec -i $D psql -h 127.0.0.1 -qAt -v ON_ERROR_STOP=1 -U "$1" -d postgres 2>&1; }; until_ok 100 "docker exec $D psql -h 127.0.0.1 -U postgres -c 'select 1'"
q postgres > /dev/null <<'EOF'
create table rides(region text, id text, bike text, primary key(region, id));
insert into rides values ('A','R1','B17'), ('A','R2','B18'), ('B','R1','B17'), ('B','R9','B40');
create role boss login; alter table rides owner to boss;
create role app login; grant select, insert on rides to app;
EOF
who() { local o; o=$(cat); case $o in *"row-level security"*) echo "거절: 정책에 어긋나요";; *ERROR*) echo "${o##*ERROR: }";; "") echo "0줄";; *) echo "$o" | grep -E '^[AB]\|' | sort | uniq | cut -d'|' -f1 | uniq -c | awk '{print $2" "$1"줄"}' | paste -sd, | sed 's/,/, /';; esac; }
ALL="select region, id from rides;"
{ printf '묻는 방법\tA의 담당자가 받은 것\n'
  printf '코드가 조건을 적음\t%s\n' "$(q app <<< "select region, id from rides where region = 'A';" | who)"
  printf '코드가 조건을 잊음\t%s\n' "$(q app <<< "$ALL" | who)"
q boss > /dev/null <<'EOF'
--#region rls
alter table rides enable row level security;
create policy my_region on rides
  using      (region = current_setting('app.region', true))   -- 읽을 때
  with check (region = current_setting('app.region', true));  -- 적을 때
--#endregion rls
EOF
  printf '행 보안을 켜고, 또 잊음\t%s\n' "$(q app <<< "begin; set local app.region = 'A'; $ALL commit;" | who)"
  printf '지역을 안 알려 줌\t%s\n' "$(q app <<< "$ALL" | who)"
  printf 'B의 대여를 적으려 함\t%s\n' "$(q app <<< "begin; set local app.region = 'A'; insert into rides values ('B','R77','B1'); commit;" | who)"
  printf '표의 주인으로 접속함\t%s\n' "$(q boss <<< "begin; set local app.region = 'A'; $ALL commit;" | who)"; } | table
head_ "연결 하나를 돌려 쓰면 (먼저 A의 요청, 다음에 지역을 빼먹은 요청)"
{ printf '지역을 적는 말\t다음 요청이 받은 것\n'
  printf 'set (연결에 남아요)\t%s\n' "$(q app <<< "set app.region = 'A'; select 1 where false; $ALL" | who)"
  printf 'set local (트랜잭션과 함께 사라져요)\t%s\n' "$(q app <<< "begin; set local app.region = 'A'; select 1 where false; commit; $ALL" | who)"; } | table
