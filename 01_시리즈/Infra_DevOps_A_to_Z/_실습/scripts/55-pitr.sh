# 55장: 14시 이전의 대여를 조건 없이 지웠어요. 네 가지 백업으로 저마다 되살려 보고, 빠진 것을 바깥 기록과 맞대요 (J05)
. "$(dirname "$0")/../common.sh"; N=if-pitr-$$; docker network create $N > /dev/null; undo "docker network rm $N"; docker volume create $N > /dev/null; undo "docker volume rm $N"
pg() { docker run -d --rm --init --name $N-$1 --network $N --network-alias $1 -e POSTGRES_HOST_AUTH_METHOD=trust -v $N:/keep "${@:2}" > /dev/null; undo "docker rm -fv $N-$1"; }
q() { docker exec -i $N-$1 psql -h 127.0.0.1 -qAt -v ON_ERROR_STOP=1 -U postgres -d "${2:-postgres}"; }; up() { until_ok 200 "docker exec $N-$1 psql -h 127.0.0.1 -U postgres -c 'select 1'"; }
docker run --rm -v $N:/keep postgres:17 sh -c 'mkdir -p /keep/wal && chown -R postgres /keep' > /dev/null
#region archive
keep='test ! -f /keep/wal/%f && cp %p /keep/wal/%f'      # 다 쓴 WAL을 다른 곳에
pg live postgres:17 -c wal_level=replica \
  -c archive_mode=on -c archive_command="$keep"
#endregion archive
up live; docker exec $N-live sh -c 'echo "host replication all all trust" >> $PGDATA/pg_hba.conf'; echo 'select pg_reload_conf()' | q live > /dev/null
rides() { echo "insert into rides(id, at) select 'R' || g, clock_timestamp() from generate_series($1, $2) g" | q live; seq -f 'R%g' $1 $2 >> "$TMP/device.log"; }      # 자물쇠 회사도 저마다 열린 대여를 적어 둬요
echo 'create table rides(id text primary key, at timestamptz)' | q live; rides 1 1000
docker exec -u postgres $N-live pg_basebackup -h 127.0.0.1 -U postgres -D /keep/base -X none -c fast 2> /dev/null; docker exec $N-live pg_dump -h 127.0.0.1 -U postgres -Fc -f /keep/dump postgres      # 새벽 백업 둘
pg copy --entrypoint bash -u postgres postgres:17 -c 'mkdir -p /tmp/d && chmod 700 /tmp/d && pg_basebackup -h live -U postgres -D /tmp/d -R 2>/dev/null && exec postgres -D /tmp/d'; up copy
rides 1001 1600; sleep 1.2; T=$(echo 'select clock_timestamp()' | q live); sleep 1.2
#region mistake
echo "delete from rides where at < now()" | q live      # 지역 조건을 빼먹었어요
#endregion mistake
lost=$(date +%s.%N); rides 1601 1650; echo 'select pg_switch_wal()' | q live > /dev/null; until_ok 60 "[ \$(echo 'select count(*) = 0 from pg_ls_dir(\$\$pg_wal/archive_status\$\$) f where f like \$\$%.ready\$\$' | docker exec -i $N-live psql -h 127.0.0.1 -qAt -U postgres) = t ]"
n() { echo "select count(*) from rides where substr(id,2)::int $2" | q $1 ${3:-postgres}; }; row() { printf '%s\t%s\t%s\t%s\n' "$1" "$(n $2 '<= 1600' $3)" "$(n $2 '> 1600' $3)" "$4"; }
took() { $PY -c "print(f'{$(date +%s.%N) - $1:.1f}초')"; }
{ printf '되살리는 방법\t지운 1,600건 가운데\t그 뒤의 50건\t걸린 시간\n'; row "그대로 (사고 난 DB)" live "" -; until_ok 60 "[ \$(echo 'select count(*) from rides' | docker exec -i $N-copy psql -h 127.0.0.1 -qAt -U postgres) = 50 ]"; row "복제본으로 넘기기" copy "" "0초"
  t=$(date +%s.%N); echo 'create database again' | q live; docker exec $N-live pg_restore -h 127.0.0.1 -U postgres -d again /keep/dump; row "논리 백업 (새벽)" live again "$(took $t)"
  cat > "$TMP/pitr.sh" <<EOF
#region pitr
cp -r /keep/base /tmp/d && chmod 700 /tmp/d && touch /tmp/d/recovery.signal
cat >> /tmp/d/postgresql.auto.conf <<CONF
restore_command = 'cp /keep/wal/%f %p'          # 옮겨 둔 WAL을 다시 가져와
recovery_target_time = '$T'                     # 이 순간까지만 되풀이하고
recovery_target_action = 'pause'                # 멈춰서 보여 줘요. 맞으면 그때 열어요
CONF
exec postgres -D /tmp/d
#endregion pitr
EOF
  t=$(date +%s.%N); pg back --entrypoint bash -u postgres -v "$TMP/pitr.sh:/pitr.sh:ro" postgres:17 /pitr.sh; up back; until_ok 100 "[ \$(echo 'select pg_is_wal_replay_paused()' | docker exec -i $N-back psql -h 127.0.0.1 -qAt -U postgres) = t ]"; row "시점 복구 (지우기 바로 앞)" back "" "$(took $t)"; } | table
echo 'select pg_wal_replay_resume()' | q back > /dev/null; until_ok 100 "[ \$(echo 'select pg_is_in_recovery()' | docker exec -i $N-back psql -h 127.0.0.1 -qAt -U postgres) = f ]"
echo "select id from rides" | q back | sort > "$TMP/back"; echo "select id from rides" | q live | sort > "$TMP/live"; sort "$TMP/device.log" > "$TMP/dev"
head_ "되살린 DB를 자물쇠 회사의 기록과 맞대요"
say "  자물쇠는 열렸는데 되살린 DB에 없는 대여: $(comm -23 "$TMP/dev" "$TMP/back" | wc -l)건 ($(comm -23 "$TMP/dev" "$TMP/back" | sort -V | sed -n '1p;$p' | paste -sd~))"
say "  그 가운데 사고 난 DB에 남아 있는 것: $(comm -23 "$TMP/dev" "$TMP/back" | comm -12 - "$TMP/live" | wc -l)건"
docker exec $N-live pg_dump -h 127.0.0.1 -U postgres --data-only --on-conflict-do-nothing --inserts -t rides postgres > "$TMP/more.sql"; q back < "$TMP/more.sql" > /dev/null; echo "select id from rides" | q back | sort > "$TMP/back"
say "  옮겨 담은 뒤 빠진 것: $(comm -23 "$TMP/dev" "$TMP/back" | wc -l)건, 되살린 DB의 대여 $(wc -l < "$TMP/back")건"
