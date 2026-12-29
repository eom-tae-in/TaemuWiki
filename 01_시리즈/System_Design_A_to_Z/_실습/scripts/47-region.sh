# 지역 1의 DB가 꺼져서 지역 2로 옮겼다가, 고친 뒤 되돌아와요. 모두 이 컴퓨터 안의 컨테이너예요. Docker만 있으면 돼요
. ./cluster.sh; D=$PWD/.runtime/region; rm -rf "$D"; mkdir -p "$D"; trap cluster_down EXIT; cluster_down; nets_up
t0=$(date +%s.%N); at() { printf '  %4.1f초  ' "$(echo "$(date +%s.%N) - $t0" | bc)"; echo "$1"; }
open_to() { echo "$1" > "$D/to.tmp"; mv "$D/to.tmp" "$D/to"; }                # 쓸 곳은 이 파일 한 줄뿐이에요
primary_up pg0 -c wal_log_hints=on -c wal_keep_size=256MB -c app.region=1; sq pg0 'CREATE TABLE rides(id int PRIMARY KEY, region text, at timestamptz DEFAULT clock_timestamp())'
far_up far pg0 100; replica_up r1 far -c wal_log_hints=on -c wal_keep_size=256MB -c app.region=2; soon bash -c "docker exec pg0 psql -AtqU postgres -c \"select 1 from pg_stat_replication where state='streaming'\" | grep -q 1"
open_to "$(url pg0)"; RUN_BUILT=1 ./run ch47.Writer "$D/to" "$D/acked" "$D/stop" > "$D/writer.txt" 2>&1 & W=$!
sleep 3; t0=$(date +%s.%N); echo "[지역 1이 꺼짐]"; docker kill far pg0 > /dev/null; at "꺼짐"
for miss in 1 2 3; do sleep 0.5; docker exec pg0 pg_isready -q 2> /dev/null && miss=0; done; at "0.5초마다 세 번 물어 모두 답이 없음"
open_to 멈춤; sq r1 'SELECT pg_promote()' > /dev/null; open_to "$(url r1)"; at "지역 2를 원본으로 올리고 쓰기를 넘김"; sleep 2
echo "[지역 1을 고쳐서 붙임]"
one_shot() { docker run --rm --volumes-from pg0 --network "$1" --user postgres --entrypoint bash postgres:17.12 -c "$2"; }
# 앱도 복제본도 닿지 않는 곳에서 혼자 켜서, 지역 2로 못 건너간 줄을 먼저 꺼내요
one_shot none "pg_ctl -w -o \"-c listen_addresses='' -c app.region=1 -c wal_log_hints=on -c wal_keep_size=256MB\" start > /dev/null 2>&1 && psql -XAtqU postgres -c 'SELECT id FROM rides ORDER BY id'; pg_ctl -w stop > /dev/null 2>&1" > "$D/old.txt"
sq r1 "SELECT id FROM rides WHERE region = '1' ORDER BY id" > "$D/new.txt"; sort "$D/old.txt" > "$D/o"; sort "$D/new.txt" > "$D/n"; comm -23 "$D/o" "$D/n" | sort -n > "$D/only-old.txt"
at "지역 1에만 있던 줄 $(wc -l < "$D/only-old.txt")건을 따로 꺼냄"
one_shot sd-db "pg_rewind --target-pgdata=\$PGDATA --source-server='host=r1 user=postgres dbname=postgres' --write-recovery-conf 2>&1" | tee "$D/rewind.txt" | grep -o 'servers diverged at WAL location [0-9A-F/]*\|Done!' | sed 's/^/         pg_rewind: /'
[ -n "$(one_shot none 'ls $PGDATA/standby.signal 2> /dev/null')" ] || { echo "  되감지 못했어요. 이대로 켜면 원본이 둘이 돼요"; exit 1; }
docker start pg0 > /dev/null; soon bash -c "docker exec r1 psql -AtqU postgres -c \"select 1 from pg_stat_replication where state='streaming'\" | grep -q 1"; at "지역 1이 복제본으로 따라붙음 (읽기 전용: $(sq pg0 'SELECT pg_is_in_recovery()'))"
sleep 1; echo "[계획해서 되돌아옴]"; open_to 멈춤; at "쓰기를 멈춤"; sleep 0.1; mark=$(sq r1 'SELECT pg_current_wal_lsn()')
soon bash -c "[ \"\$(docker exec pg0 psql -AtqU postgres -c \"select pg_last_wal_replay_lsn() >= '$mark'\")\" = t ]"; at "지역 1이 $mark까지 다 받음"
docker stop r1 > /dev/null; sq pg0 'SELECT pg_promote()' > /dev/null; open_to "$(url pg0)"; at "지역 2를 끄고 지역 1에 쓰기를 넘김"; sleep 1.5; touch "$D/stop"; wait $W
echo "[대여를 저장하는 앱이 겪은 일]"; cat "$D/writer.txt" | grep -v Picked
sq pg0 'SELECT id FROM rides' | sort > "$D/have"; sort "$D/acked" > "$D/a"; echo "  저장됐다는 답을 받은 것 $(wc -l < "$D/a")건, 지금 DB에 없는 것 $(comm -23 "$D/a" "$D/have" | wc -l)건 (따로 꺼내 둔 줄에 있는 것 $(comm -23 "$D/a" "$D/have" | comm -12 - <(sort "$D/only-old.txt") | wc -l)건)"
