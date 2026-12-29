# 서버 여러 대를 흉내 내는 도구. . ./cluster.sh로 불러 써요. 앱이 들어오는 길(sd-app)과 서버끼리 잇는 길(sd-db)이 따로 있어서, 뒤쪽만 끊을 수 있어요.
nets_up() { for n in sd-app sd-db; do docker network create --label sd-lab=cluster $n > /dev/null; done; }
cluster_down() { local c; c=$(docker ps -aq --filter label=sd-lab=cluster); [ -z "$c" ] || docker rm -f $c > /dev/null; docker network rm sd-app sd-db > /dev/null 2>&1; return 0; }
soon() { local i; for i in $(seq 150); do "$@" > /dev/null 2>&1 && return 0; sleep 0.2; done; echo "준비되지 않았어요: $*"; return 1; }
sq() { docker exec "$1" psql -X -A -t -q -U postgres -c "$2" 2>&1; }                  # 그 서버 안에서 SQL 한 줄
url() { echo "jdbc:postgresql://127.0.0.1:$(docker port "$1" 5432/tcp | head -1 | sed 's/.*://')/postgres?user=postgres"; }
primary_up() {      # primary_up 이름 [postgres 설정…]
  local n=$1; shift
  docker run -d --label sd-lab=cluster --name "$n" --network sd-app -p 127.0.0.1::5432 -e POSTGRES_HOST_AUTH_METHOD=trust postgres:17.12 postgres "$@" > /dev/null
  docker network connect sd-db "$n"; soon docker exec "$n" psql -h 127.0.0.1 -U postgres -c 'select 1'
  docker exec "$n" bash -c 'echo "host replication all all trust" >> $PGDATA/pg_hba.conf'; sq "$n" "select pg_reload_conf()" > /dev/null
}
replica_up() {      # replica_up 이름 원본주소 [postgres 설정…]. 원본을 통째로 베낀 뒤 변경 기록을 이어 받아요
  local n=$1 from=$2; shift 2
  docker run -d --label sd-lab=cluster --name "$n" --network sd-app -p 127.0.0.1::5432 --user postgres --entrypoint bash postgres:17.12 -c \
    "until pg_basebackup -d 'host=$from user=postgres application_name=$n' -D \$PGDATA -R -X stream -c fast; do sleep 0.3; done; chmod 700 \$PGDATA; exec postgres $*" > /dev/null
  docker network connect sd-db "$n"; soon docker exec "$n" psql -h 127.0.0.1 -U postgres -c 'select 1'
}
far_up() {          # far_up 이름 상대 밀리초: 바이트를 그만큼 늦게 넘기는 중계기. 먼 거리 흉내
  docker run -d --label sd-lab=cluster --name "$1" --network sd-db -v "$PWD/cluster_far.py:/far.py:ro" --entrypoint python3 nicolaka/netshoot:latest /far.py "$2" "$3" > /dev/null
}
cut()  { docker network disconnect sd-db "$1"; }                                         # 서버끼리의 길만 끊어요. 앱은 그대로 닿아요
heal() { docker network connect sd-db "$1"; }
