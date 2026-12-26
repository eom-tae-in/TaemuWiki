# 55장: 백업이 "성공"이라는데 살려 보니 비었어요. 진짜로 되살려 봐야 알아요
. "$(dirname "$0")/../common.sh"; D=if-silent-$$; docker run -d --rm --init --name $D -e POSTGRES_HOST_AUTH_METHOD=trust --tmpfs /var/lib/postgresql/data postgres:17 > /dev/null; undo "docker rm -fv $D"
q() { docker exec -i $D psql -h 127.0.0.1 -qAt -U postgres -d "${1:-moduta}" 2>&1; }; until_ok 100 "docker exec $D psql -h 127.0.0.1 -U postgres -c 'select 1'"
echo 'create database moduta' | q postgres > /dev/null; echo "create table rides(id int primary key, note text); insert into rides select g, md5(g::text) from generate_series(1, 20000) g; create role reader login;" | q
sh_in() { docker exec $D bash -c "$1" > /dev/null 2>&1; echo $?; }
back() { echo "drop database if exists again" | q postgres > /dev/null 2>&1; echo "create database again" | q postgres > /dev/null 2>&1; docker exec $D bash -c "gunzip -c $1 2>/dev/null | psql -h 127.0.0.1 -U postgres -q -d again" > /dev/null 2>&1; local n; n=$(echo "select count(*) from rides" | q again); case $n in *[!0-9]*|"") echo "표가 없어요";; *) echo "$n줄";; esac; }
row() { local c; c=$(sh_in "$2"); printf '%s\t%s\t%s\t%s\n' "$1" "$c" "$(docker exec $D sh -c "wc -c < $3" | awk '{printf "%\047d", $1}')바이트" "$(back $3)"; }
#region lie
dump='pg_dump -h 127.0.0.1 -U postgres moduta_prod'      # 이제는 없는 이름이에요
bad="$dump | gzip > /tmp/a.gz"
good="set -o pipefail; $dump | gzip > /tmp/b.gz"         # 앞의 실패도 실패로
#endregion lie
{ printf '백업한 방법\t끝낸 코드\t파일 크기\t되살려 보니\n'
  row "제대로" 'set -o pipefail; pg_dump -h 127.0.0.1 -U postgres moduta | gzip > /tmp/ok.gz' /tmp/ok.gz
  row "DB 이름이 틀림 | gzip" "$bad" /tmp/a.gz
  row "같은 잘못, pipefail" "$good" /tmp/b.gz
  row "읽을 권한이 없는 계정 | gzip" 'pg_dump -h 127.0.0.1 -U reader moduta | gzip > /tmp/c.gz' /tmp/c.gz
  row "뜨다가 끊긴 파일" 'gunzip -c /tmp/ok.gz | head -c 500020 | gzip > /tmp/d.gz' /tmp/d.gz; } | table
