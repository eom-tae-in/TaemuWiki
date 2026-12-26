# 53장: DB 비밀번호를 바꾸는 동안 새 연결이 몇 번 실패하나. 그 자리에서 바꾸기와 계정 둘을 번갈아 쓰기
. "$(dirname "$0")/../common.sh"; D=if-rotate-$$; docker run -d --rm --init --name $D -e POSTGRES_PASSWORD=lab-admin --tmpfs /var/lib/postgresql/data postgres:17 > /dev/null; undo "docker rm -fv $D"
until_ok 100 "docker exec -e PGPASSWORD=lab-admin $D psql -h 127.0.0.1 -U postgres -c 'select 1'"; sql() { docker exec -i -e PGPASSWORD=lab-admin $D psql -h 127.0.0.1 -U postgres -qAt; }
docker exec $D sh -c 'echo "host all all all scram-sha-256" > $PGDATA/pg_hba.conf'; echo "select pg_reload_conf()" | sql > /dev/null
#region two
sql <<'EOF'
create role app_rw;                                      -- 권한은 여기에만 줘요. 로그인은 못 해요
create role app_a login password 'old' in role app_rw;   -- 지금 쓰는 계정
EOF
#endregion two
echo "create table rides(id int); grant select, insert on rides to app_rw" | sql
cat > "$TMP/load.sh" <<'EOF'
end=$(($(date +%s) + $1)); while [ $(date +%s) -lt $end ]; do . /tmp/now; PGCONNECT_TIMEOUT=2 PGPASSWORD=$p psql -h 127.0.0.1 -U $u -d postgres -qAt -c 'select count(*) from rides' > /dev/null 2>&1 && echo ok || echo no; sleep 0.05; done
EOF
docker cp -q "$TMP/load.sh" $D:/tmp/load.sh; now() { docker exec $D sh -c "echo 'u=$1 p=$2' > /tmp/n && mv /tmp/n /tmp/now"; }
run() { docker exec $D bash /tmp/load.sh 9 > "$TMP/r" & local l=$!; sleep 2; "$1"; wait $l; printf '%s\t%s번 가운데 %s번\n' "$2" "$(wc -l < "$TMP/r")" "$(grep -c no "$TMP/r")"; }
place() { echo "alter role app_a password 'new'" | sql; sleep 3; now app_a new; }                                            # 앱이 새 값을 받기까지 3초
#region swap
turns() {
  echo "create role app_b login password 'new2' in role app_rw" | sql
  sleep 1; now app_b new2; sleep 1            # 만든 다음 앱을 옮기고
  echo "alter role app_a nologin" | sql       # 그다음 옛 계정을 닫아요
}
#endregion swap
now app_a old; docker exec -d -e PGPASSWORD=old $D psql -h 127.0.0.1 -U app_a -d postgres -c 'select pg_sleep(60)'
{ printf '바꾸는 방법\t실패한 새 연결\n'; run place "그 자리에서 비밀번호만"; run turns "계정 둘을 번갈아"; } | table
open() { echo "select count(*) from pg_stat_activity where usename = 'app_a' and state = 'active'" | sql; }
say; say "옛 비밀번호로 이미 이어 둔 연결: 비밀번호를 바꾸고 계정을 닫은 뒤에도 $(open)개"; echo "select pg_terminate_backend(pid) from pg_stat_activity where usename = 'app_a'" | sql > /dev/null; sleep 0.5; say "직접 끊은 뒤: $(open)개"
