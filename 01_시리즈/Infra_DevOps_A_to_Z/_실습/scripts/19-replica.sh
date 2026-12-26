# 19장: 복제본은 백업일까, 넘어가면 마지막 저장은 남을까. 진짜 PostgreSQL 둘로 비동기와 동기를 견줘요
. "$(dirname "$0")/../common.sh"; docker pull -q postgres:17 > /dev/null
one() { local n=if-19$1-$$ sync=$2; docker network create $n > /dev/null
  q() { docker exec $n-$1 psql -U postgres -At -c "$2" 2>&1; }
  docker run -d --name $n-p --network $n --network-alias p -e POSTGRES_HOST_AUTH_METHOD=trust postgres:17 -c wal_level=replica > /dev/null
  until_ok 60 "docker exec $n-p pg_isready -h 127.0.0.1"; docker exec $n-p sh -c 'echo "host replication all all trust" >> $PGDATA/pg_hba.conf'; q p 'select pg_reload_conf()' > /dev/null
  #region standby
  docker run -d --name $n-s --network $n --user postgres \
             --entrypoint sh postgres:17 -c '
    chmod 700 $PGDATA
    pg_basebackup -h p -U postgres -D $PGDATA -R -d "application_name=standby" &&
    exec postgres' > /dev/null
  #endregion standby
  until_ok 60 "[ \"\$(docker exec $n-p psql -U postgres -At -c 'select state from pg_stat_replication')\" = streaming ]"
  [ $sync = yes ] && { q p "alter system set synchronous_standby_names = 'standby'" > /dev/null; q p 'select pg_reload_conf()' > /dev/null; sleep 1; }
  q p "create table rides(id int primary key)" > /dev/null; q p "insert into rides select generate_series(1,1000)" > /dev/null; sleep 1
  { printf '대기 DB의 줄 수\t%s\n' "$(q s 'select count(*) from rides')"
    q p "delete from rides where id > 900" > /dev/null; sleep 1; printf '원본에서 100줄을 실수로 지운 뒤 대기 DB\t%s\n' "$(q s 'select count(*) from rides')"
  #region cut
  docker network disconnect $n $n-s                 # 둘 사이가 끊겨요
  ok=0; for i in $(seq 2001 2020); do               # 이용자는 계속 저장해요
    docker exec $n-p timeout 1 psql -U postgres -qc "insert into rides values ($i)" \
      > /dev/null 2>&1 && ok=$((ok + 1)); done
  docker kill $n-p > /dev/null                      # 원본이 죽어요
  q s 'select pg_promote()' > /dev/null             # 대기를 원본으로 올려요
  #endregion cut
    printf '끊긴 사이 "저장됐다"고 답한 수\t%s / 20\n' $ok; printf '그 가운데 새 원본에 있는 수\t%s\n' "$(q s 'select count(*) from rides where id > 2000')"; } > "$TMP/$1"; }
for w in a s; do undo "docker rm -f -v if-19$w-$$-p if-19$w-$$-s; docker network rm if-19$w-$$"; done
one a no & one s yes & wait
{ printf '한 일\t비동기 복제\t동기 복제\n'; paste "$TMP/a" <(cut -f2 "$TMP/s"); } | table
