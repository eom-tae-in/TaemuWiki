# 46장: 1초도 안 걸리는 ALTER TABLE이 왜 서비스를 세우나. 누가 표를 읽는 중일 때, 기다릴 시간을 정해 둘 때와 아닐 때
. "$(dirname "$0")/../common.sh"; C=if-lock-$$; undo "docker rm -fv $C"
docker run -d --name $C -e POSTGRES_PASSWORD=lab-only postgres:17 > /dev/null; until_ok 100 "docker exec $C pg_isready -U postgres -h 127.0.0.1"
q() { docker exec -i $C psql -U postgres -h 127.0.0.1 -qAt -c "$1" 2>&1; }
q "create table bikes as select g as id, 'A' as region, (g % 100) || '%' as battery from generate_series(1, 800000) g; alter table bikes add primary key (id); analyze bikes" | grep ERROR && exit 1
ms() { local t=$(date +%s%N); "$@" > "$TMP/out"; echo $(( ($(date +%s%N) - t) / 1000000 )); }
report() { q "begin; select count(*) from bikes; select pg_sleep(6); commit" > /dev/null; }      # 6초 동안 표를 잡고 있는 보고서 질의
try() { report & local r=$!; sleep 1; ( q "$2" > "$TMP/ddl"; date +%s%N > "$TMP/end" ) & local d=$!; sleep 0.5
  local read; read=$(ms q "select battery from bikes where id = 17"); wait $d $r; printf '%s\t%sms\t%s\n' "$1" "$read" "$(grep -oE 'lock timeout' "$TMP/ddl" | head -1 | sed 's/lock timeout/포기함 (lock timeout). 다시 하면 돼요/' | grep . || echo 바뀜)"; }
head_ "6초짜리 보고서가 도는 중에 열을 더하면, 그사이 온 짧은 조회는"
{ printf 'ALTER를 부르는 방법\t짧은 조회가 걸린 시간\tALTER\n'
#region timeout
  try "그냥" "alter table bikes add column battery_pct int"
  try "0.5초만 기다리게" "set lock_timeout = '500ms'; alter table bikes add column note text"
#endregion timeout
} | table
head_ "표 전체를 훑는 일을 하는 동안 다른 요청이 고칠 수 있나 (80만 줄)"
long() { ( q "$2" > /dev/null ) & local d=$!; sleep 0.15; local w; w=$(ms q "set lock_timeout = '20s'; update bikes set region = 'B' where id = 17"); local t=$(date +%s%N); wait $d; printf '%s\t%sms\n' "$1" "$w"; }
{ printf '하는 일\t그사이 온 고치기가 걸린 시간\n'
  long "CREATE INDEX" "create index by_battery on bikes (battery, region, id)"
  long "CREATE INDEX CONCURRENTLY" "create index concurrently by_region on bikes (region, battery, id)"
  long "ALTER … TYPE bigint (표를 다시 씀)" "alter table bikes alter column id type bigint"; } | table
