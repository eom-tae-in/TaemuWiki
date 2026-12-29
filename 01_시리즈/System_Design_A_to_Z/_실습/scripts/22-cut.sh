# 원본과 10ms 떨어진 복제본. 서버끼리의 길만 끊어 보고, 원본을 꺼 보고, 둘 다 원본인 척하게 해 봐요
. ./cluster.sh; trap cluster_down EXIT; app() { RUN_BUILT=1 ./run ch22.Cut "$@" 2>&1 | grep -v Picked; }
fresh() { cluster_down; nets_up; primary_up pg0 -c wal_sender_timeout=60s; sq pg0 "create table paid(id bigserial primary key, note text); create table bikes(id text primary key, owner text); insert into bikes values ('B18', null)"; far_up far pg0 10; replica_up r1 far
          soon bash -c "docker exec pg0 psql -AtqU postgres -c \"select 1 from pg_stat_replication where state='streaming'\" | grep -q 1"; [ "$1" = async ] || { sq pg0 "alter system set synchronous_standby_names = 'r1'" > /dev/null; sq pg0 "select pg_reload_conf()" > /dev/null; sleep 0.5; }; }
for mode in async sync; do
  fresh $mode; [ $mode = async ] && echo "[기다리지 않는 복제]" || echo "[복제본의 답을 기다리는 복제]"
  app time "$(url pg0)"; cut r1; echo "  -- 복제본과 끊김 --"; app one "$(url pg0)"
  echo "  원본에 남은 '끊긴 동안': $(sq pg0 "select count(*) from paid where note = '끊긴 동안'")건"
  fresh $mode; rm -f .runtime/burst; app burst "$(url pg0)" .runtime/burst > .runtime/burst.out & sleep 2; cut r1; sleep 1; docker kill pg0 > /dev/null; wait $!; echo "  -- 길이 끊기고 1초 뒤 원본이 꺼짐, 복제본을 원본으로 --"; cat .runtime/burst.out
  sleep 0.5; sq r1 "select pg_promote()" > /dev/null; echo "  새 원본에 남은 것 $(sq r1 "select count(*) from paid where note = '승인'")건"
done
fresh async; echo "[끊긴 채로 복제본도 원본이 되면]"; cut r1; sq r1 "select pg_promote()" > /dev/null
echo "  옛 원본: U1이 B18을 $(sq pg0 "update bikes set owner = 'U1' where id = 'B18' and owner is null returning '확보'")"; echo "  새 원본: U2가 B18을 $(sq r1 "update bikes set owner = 'U2' where id = 'B18' and owner is null returning '확보'")"
echo "  B18의 주인: 옛 원본 $(sq pg0 "select owner from bikes"), 새 원본 $(sq r1 "select owner from bikes")"
