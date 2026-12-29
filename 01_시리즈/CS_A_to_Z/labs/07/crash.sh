#!/bin/bash
# 커밋한 것과 커밋 안 한 것을 두고 DB를 강제로 죽인 뒤 다시 켜요. 전용 컨테이너를 만들고 끝나면 지워요
N=cs07-crash; trap 'docker rm -f $N >/dev/null 2>&1' EXIT
docker run -d --name $N -e POSTGRES_PASSWORD=lab postgres:18 >/dev/null
q() { docker exec $N psql -X -q -At -U postgres -c "$1"; }
until docker logs $N 2>&1 | grep -q "init process complete" && docker exec $N pg_isready -q -U postgres; do sleep 0.3; done
q "create table approval (id text primary key)"; q "checkpoint"
q "insert into approval values ('R1')"
echo "[1] R1을 커밋함"
docker exec -d $N psql -X -q -U postgres -c "begin; insert into approval values ('R2'); select pg_sleep(60);"
sleep 1
echo "[2] R2는 넣었지만 커밋 안 함. 실행 중인 트랜잭션: $(q "select count(*) from pg_stat_activity where state='active' and query like '%R2%' and pid <> pg_backend_pid()")개"
echo "[3] 표 파일에 아직 안 내려간 쪽(dirty) 수: $(q "create extension if not exists pg_buffercache; select count(*) from pg_buffercache where isdirty and relfilenode = pg_relation_filenode('approval')")"
docker kill -s KILL $N >/dev/null
echo "[4] 강제 종료(SIGKILL)"
T=$(date -u +%Y-%m-%dT%H:%M:%SZ); docker start $N >/dev/null
until docker exec $N pg_isready -q -U postgres; do sleep 0.3; done
echo "[5] 다시 켤 때의 로그"
docker logs --since "$T" $N 2>&1 | grep -E "not properly shut down|redo starts|redo done|ready to accept" | sed -E 's/^[^L]*LOG: */    /; s/system usage.*//'
echo "[6] 남아 있는 승인: $(q "select string_agg(id, ',') from approval")"
