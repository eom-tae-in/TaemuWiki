#!/usr/bin/env bash
# PostgreSQL 두 대(주 서버와 복제본)를 띄워, 복제 지연과 "복제본이 안 보일 때의 선택"을 봐요. 끝나면 컨테이너와 네트워크를 지워요.
set -euo pipefail
NET=rep13; P=rep13-primary; R=rep13-replica
clean() { docker rm -f $P $R >/dev/null 2>&1 || true; docker network rm $NET >/dev/null 2>&1 || true; }
trap clean EXIT; clean
docker network create $NET >/dev/null
docker run -d --name $P --network $NET -e POSTGRES_PASSWORD=lab -e POSTGRES_HOST_AUTH_METHOD=trust postgres:18 >/dev/null
sql() { docker exec "$1" psql -U postgres -Atq -c "$2" 2>&1; }
wait_for() { for _ in $(seq 100); do [ "$(sql "$1" "$2" 2>/dev/null || true)" = "$3" ] && return; sleep 0.2; done; echo "기다리다 포기: $2"; exit 1; }
wait_for $P "select 1" 1; sleep 1; wait_for $P "select 1" 1
docker exec $P bash -c 'echo "host replication all all trust" >> $PGDATA/pg_hba.conf'; sql $P "select pg_reload_conf()" >/dev/null
docker run -d --name $R --network $NET --entrypoint bash postgres:18 -c "
  mkdir -p /tmp/data && chown postgres /tmp/data && chmod 700 /tmp/data
  gosu postgres pg_basebackup -h $P -U postgres -D /tmp/data -R -X stream
  exec gosu postgres postgres -D /tmp/data -c cluster_name=replica" >/dev/null
wait_for $R "select pg_is_in_recovery()" t
wait_for $P "select count(*) from pg_stat_replication where state = 'streaming'" 1
sql $P "create table bike (bike_id text primary key, status text); insert into bike values ('B17', 'AVAILABLE')"
wait_for $R "select status from bike" AVAILABLE

echo "[복제 지연] 비동기 복제. 복제본이 따라오기를 잠시 멈추고, 주 서버에 승인"
sql $R "select pg_wal_replay_pause()" >/dev/null; wait_for $R "select pg_get_wal_replay_pause_state()" paused
sql $P "update bike set status = 'HELD'"
echo "  주 서버: $(sql $P "select status from bike")   복제본: $(sql $R "select status from bike")"
sql $R "select pg_wal_replay_resume()" >/dev/null; wait_for $R "select status from bike" HELD
echo "  따라온 뒤 복제본: $(sql $R "select status from bike")"

echo "[비동기로 끊김] 복제본과의 연결을 끊고 승인. 기다리지 않는 설정"
docker network disconnect $NET $R
echo "  $(sql $P "update bike set status = 'AVAILABLE' returning '커밋됨: ' || status")"
docker network connect $NET $R; wait_for $R "select status from bike" AVAILABLE

echo "[동기로 끊김] 연결을 끊고 승인. 복제본의 확인을 기다리는 설정"
sql $P "alter system set synchronous_standby_names = 'replica'" ; sql $P "select pg_reload_conf()" >/dev/null
wait_for $P "select sync_state from pg_stat_replication" sync
docker network disconnect $NET $R
docker exec -e PGAPPNAME=approve $P psql -U postgres -Atq -c "update bike set status = 'HELD'" > /tmp/rep13.out 2>&1 & waiting=$!
sleep 3
echo "  3초 뒤 승인하는 쪽의 상태: $(sql $P "select wait_event_type || '/' || wait_event from pg_stat_activity where application_name = 'approve'")"
echo "  그동안 다른 사람이 본 값: $(sql $P "select status from bike")"
sql $P "select pg_cancel_backend(pid) from pg_stat_activity where application_name = 'approve'" >/dev/null; wait $waiting || true
echo "  기다리다 취소하면:"; sed 's/^/    /' /tmp/rep13.out; rm -f /tmp/rep13.out
echo "  취소한 뒤의 값: $(sql $P "select status from bike")"
