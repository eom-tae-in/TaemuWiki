# 대여가 이어지는 중에 표를 통째로 지우는 실수를 해요. 복제본과 시점 복구는 각각 무엇을 살릴까요? Docker만 있으면 돼요
. ./cluster.sh; trap 'cluster_down; docker volume rm sd-wal > /dev/null 2>&1' EXIT; cluster_down; docker volume rm sd-wal > /dev/null 2>&1; nets_up
box="docker run --rm -v sd-wal:/wal postgres:17.12"; $box bash -c 'mkdir /wal/log && chown -R postgres /wal'
now() { date +%s.%N; }; since() { echo "$(now) - $1" | bc | xargs printf '%.1f초'; }
# 원본. 변경 기록 파일을 다 쓰거나 5초가 지나면 /wal/log로 옮겨 보관해요
docker run -d --label sd-lab=cluster --name pg0 --network sd-app -v sd-wal:/wal -e POSTGRES_HOST_AUTH_METHOD=trust postgres:17.12 postgres \
  -c archive_mode=on -c "archive_command=test ! -f /wal/log/%f && cp %p /wal/log/%f" -c archive_timeout=5s > /dev/null
docker network connect sd-db pg0; soon docker exec pg0 psql -h 127.0.0.1 -U postgres -c 'select 1'; docker exec pg0 bash -c 'echo "host replication all all trust" >> $PGDATA/pg_hba.conf'; sq pg0 'select pg_reload_conf()' > /dev/null
sq pg0 "CREATE TABLE rides(id bigserial PRIMARY KEY, at timestamptz NOT NULL DEFAULT clock_timestamp())"; replica_up r1 pg0
docker exec -u postgres pg0 pg_basebackup -D /wal/base -c fast -X none 2> /dev/null; echo "[백업을 떠 두고, 대여가 0.1초마다 하나씩]"
lend() { sq pg0 "DO \$\$ BEGIN FOR i IN 1..$1 LOOP INSERT INTO rides DEFAULT VALUES; COMMIT; PERFORM pg_sleep(0.1); END LOOP; END \$\$"; }
lend 60; echo "  사고 직전의 대여: $(sq pg0 'SELECT count(*) FROM rides')건"; good=$(sq pg0 'SELECT clock_timestamp()'); sleep 0.3
hurt=$(now); sq pg0 'DELETE FROM rides'; echo "  실수로 DELETE FROM rides"; lend 20                       # 사고 뒤에도 손님은 와요
echo "  지금 원본: $(sq pg0 'SELECT count(*) FROM rides')건, 복제본: $(sq r1 'SELECT count(*) FROM rides')건"
restore() { # restore 이름 [복구 목표…]. 백업을 풀고 보관한 기록을 차례로 다시 적용해요
  docker run -d --label sd-lab=cluster --name "$1" -v sd-wal:/wal --user postgres --entrypoint bash postgres:17.12 -c "cp -r /wal/base/. \$PGDATA && chmod 700 \$PGDATA && touch \$PGDATA/recovery.signal && exec postgres -c archive_mode=off -c restore_command='cp /wal/log/%f %p' -c recovery_target_action=promote $2" > /dev/null
  soon bash -c "[ \"\$(docker exec $1 psql -h 127.0.0.1 -XAtqU postgres -c 'select pg_is_in_recovery()' 2> /dev/null)\" = f ]"; }
sq pg0 'SELECT pg_switch_wal()' > /dev/null; sleep 1
from=$(now); restore back "-c recovery_target_time='$good'"
echo "[사고 직전 시각으로 복구]"; echo "  복구본의 대여: $(sq back 'SELECT count(*) FROM rides')건 (백업 풀기부터 열리기까지 $(since "$from"))"
echo "  사고 뒤에 원본에만 생긴 대여: $(sq pg0 'SELECT count(*) FROM rides')건, 번호 $(sq pg0 "SELECT min(id) || '~' || max(id) FROM rides"). 따로 옮겨야 해요"
echo "  복구본이 다음에 줄 번호: $(sq back "SELECT nextval('rides_id_seq')")"
echo "[이번에는 원본의 디스크가 통째로 사라지면]"; sq pg0 'SELECT pg_switch_wal()' > /dev/null; lend 70; last=$(sq pg0 'SELECT count(*) FROM rides'); docker kill pg0 > /dev/null
restore late ""; have=$(sq late 'SELECT count(*) FROM rides'); echo "  원본에 있던 대여 $last건, 보관한 기록으로 살린 것 $have건"
echo "  잃은 것 $((last - have))건. 0.1초에 하나였으니 약 $(echo "($last - $have) / 10" | bc -l | xargs printf '%.1f')초 치"
