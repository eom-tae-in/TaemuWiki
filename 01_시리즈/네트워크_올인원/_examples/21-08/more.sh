# 21-08에서 더 쓰는 짧은 이름들.  21-01/lib.sh 다음에 . ../21-08/more.sh
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
W="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
# db_on      MySQL을 켜고 대여 100만 건을 넣어요. 30초쯤 걸려요
db_on() { docker rm -f net2101-mysql >/dev/null 2>&1
  docker run -d --name net2101-mysql --network "container:$($DC ps -q srv-line)" -e MYSQL_ROOT_PASSWORD=lab -e MYSQL_DATABASE=shop mysql:8.4 --innodb-buffer-pool-size=1G --skip-log-bin >/dev/null
  until docker logs net2101-mysql 2>&1 | grep -q "port: 3306 "; do sleep 1; done; sql < "$W/rentals.sql" >/dev/null; }
sql() { docker exec -i -e MYSQL_PWD=lab net2101-mysql mysql -uroot shop --default-character-set=utf8mb4 "$@"; }     # sql -e 'SELECT …'
# cost 'SELECT …'   MySQL이 실제로 읽은 줄 수와 걸린 시간을 보여 줘요
cost() { sql -N -r -e "EXPLAIN ANALYZE $1" | grep -oE "(Limit|Index|Covering|Table|Count).*(actual[^)]*\))" | sed -E 's/\(cost[^)]*\) //'; }
db_off() { docker rm -f net2101-mysql >/dev/null 2>&1; }
