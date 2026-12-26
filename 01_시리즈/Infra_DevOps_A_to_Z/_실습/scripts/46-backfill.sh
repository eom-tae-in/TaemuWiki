# 46장: 옛 자료 30만 줄을 채우는 동안 다른 요청이 얼마나 기다리나. 한 번에 채우기와 나눠 채우기, 그리고 중간에 죽이기
. "$(dirname "$0")/../common.sh"; C=if-fill-$$; undo "docker rm -fv $C"
docker run -d --init --name $C -e POSTGRES_PASSWORD=lab-only postgres:17 > /dev/null; until_ok 100 "docker exec $C pg_isready -U postgres -h 127.0.0.1"
q() { docker exec -i $C psql -U postgres -h 127.0.0.1 -qAt -c "$1"; }
start() { q "drop table if exists bikes; create table bikes (id int primary key, battery text, battery_pct int); insert into bikes select g, (g % 100) || '%' from generate_series(1, 300000) g; analyze bikes" 2> /dev/null; }
cat > "$TMP/fill.sh" <<'EOF'
#region batch
# 아직 안 채운 것만 5천 줄씩. 한 묶음이 한 트랜잭션이라 죽어도 앞 묶음은 남아요
while :; do
  n=$(psql -U postgres -h 127.0.0.1 -qAt -c "
    with t as (select id from bikes where battery_pct is null
                order by id limit 5000)
    update bikes b set battery_pct = replace(b.battery, '%', '')::int
      from t where b.id = t.id returning 1" | wc -l)
  [ "$n" -le 1 ] && break
  sleep 0.05      # 쉬어 가요. 복제본이 따라오고 다른 요청이 끼어들 틈이에요
done
#endregion batch
EOF
docker cp -q "$TMP/fill.sh" $C:/fill.sh; fill() { docker exec $C bash /fill.sh; }
once() { q "update bikes set battery_pct = replace(battery, '%', '')::int where battery_pct is null"; }
# 채우는 동안 이용자의 요청을 흉내 내요: 자전거 하나를 고치는 일을 되풀이하며 가장 오래 걸린 때를 재요
cat > "$TMP/users.sh" <<'EOF'
printf '\\set id random(1, 300000)\nupdate bikes set battery = battery where id = :id;\n\\sleep 5 ms\n' > /tmp/u.sql; rm -f /tmp/log*
pgbench -U postgres -h 127.0.0.1 -n -f /tmp/u.sql -c 4 -T $1 -l --log-prefix=/tmp/log postgres > /dev/null 2>&1; cat /tmp/log* | awk '{if ($3 > m) m = $3; n++} END {printf "%d %d\n", m / 1000, n}' > /tmp/most
EOF
docker cp -q "$TMP/users.sh" $C:/users.sh; users() { docker exec $C bash /users.sh $1; }
try() { start; users $3 & local u=$!; sleep 1; local t0=$(date +%s%N); $2; local ms=$(( ($(date +%s%N) - t0) / 1000000 )); wait $u; read -r most n <<< "$(docker exec $C cat /tmp/most)"; printf '%s\t%s.%s초\t%sms\n' "$1" $((ms / 1000)) $((ms % 1000 / 100)) "$most"; }
{ printf '채우는 방법\t다 채우는 데\t그동안 가장 오래 기다린 요청\n'; try "한 번에 (UPDATE 하나)" once 5; try "5천 줄씩 나눠서" fill 14; } | table
head_ "나눠 채우다 중간에 죽이면"
start; fill & sleep 1.2; docker exec $C pkill -f fill.sh; wait; a=$(q "select count(battery_pct) from bikes"); fill; say "죽였을 때 $a줄까지 채움 → 다시 돌리니 $(q "select count(battery_pct) from bikes")줄, 틀린 값 $(q "select count(*) from bikes where battery_pct <> replace(battery, '%', '')::int")개"
