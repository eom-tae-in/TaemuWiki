#!/usr/bin/env bash
# Database & SQL A to Z 실습 도우미
#   ./lab.sh up                     DB 두 개를 켜고 실습 데이터를 넣어요
#   ./lab.sh reset [lab|bike|perf|drill]  실습 데이터를 처음 상태로 되돌려요 (기본 lab)
#   ./lab.sh mysql [DB이름]         MySQL에 접속해요 (기본 dblab, 나갈 때 exit)
#   ./lab.sh psql  [DB이름]         PostgreSQL에 접속해요 (기본 dblab, 나갈 때 \q)
#   ./lab.sh as 계정 mysql|psql [DB이름]   27장에서 만든 계정으로 접속해요. 예: ./lab.sh as bike_app mysql
#   ./lab.sh run mysql|postgres 08  08장의 SQL을 처음 상태에서 한 번에 실행해요
#   ./lab.sh maria                  (16장 심화) MariaDB 11.4를 잠깐 켜고 성능 데이터에 접속해요
#   ./lab.sh check 04 내답.sql [pg]   연습문제를 채점해요 (pip install pymysql "psycopg[binary]" cryptography 필요)
#   ./lab.sh java-lib               (19, 23, 27, 30장) 자바 실습용 드라이버를 .lib/에 내려받아요
#   ./lab.sh java 파일이름 인자...  java/의 프로그램을 실행해요. 예: ./lab.sh java ApiLab mysql connect
#   ./lab.sh down                   DB를 꺼요 (데이터는 남아요)
#   ./lab.sh destroy                이 실습이 만든 컨테이너와 데이터를 지워요
set -euo pipefail
cd "$(dirname "$0")"
dc() { docker compose "$@"; }
my() { dc exec -T -e MYSQL_PWD=lab mysql mysql -uroot --default-character-set=utf8mb4 "$@"; }
pg() { dc exec -T postgres psql -U postgres -q "$@"; }

load() {  # load <lab|bike|perf|drill>
  local db my_sql pg_sql
  case "$1" in
    lab)  db=dblab;  my_sql=sql/base_a.sql;     pg_sql=sql/base_a.sql ;;
    bike) db=dbbike; my_sql=sql/base_b.sql;     pg_sql=sql/base_b.sql ;;
    perf) db=dbperf; my_sql=sql/perf.mysql.sql; pg_sql=sql/perf.postgres.sql ;;
    drill) load drill_base; load drill_variant; return ;;          # 연습문제의 기본 데이터와 변형 데이터
    drill_base)    db=dbdrill;  my_sql=sql/drill_base.sql;    pg_sql=$my_sql ;;
    drill_variant) db=dbdrillv; my_sql=sql/drill_variant.sql; pg_sql=$my_sql ;;
    *) echo "lab, bike, perf, drill 가운데 하나를 적어요"; exit 1 ;;
  esac
  my -e "DROP DATABASE IF EXISTS $db; CREATE DATABASE $db;"
  my "$db" < "$my_sql" > /dev/null
  pg -c "DROP DATABASE IF EXISTS $db WITH (FORCE)" -c "CREATE DATABASE $db" 2>/dev/null
  pg -v ON_ERROR_STOP=1 -d "$db" < "$pg_sql" > /dev/null
  echo "$db 준비 끝"
}

case "${1:-help}" in
  up)      dc up -d --wait; load lab; load bike; load perf; load drill ;;
  reset)   load "${2:-lab}" ;;
  mysql)   dc exec -e MYSQL_PWD=lab -e LANG=C.utf8 mysql mysql -uroot --default-character-set=utf8mb4 "${2:-dblab}" ;;
  psql)    dc exec -e LANG=C.utf8 postgres psql -U postgres -d "${2:-dblab}" ;;
  as)
    if [ "$3" = mysql ]; then dc exec -e MYSQL_PWD=lab -e LANG=C.utf8 mysql mysql -u"$2" --default-character-set=utf8mb4 "${4:-dblab}"
    else dc exec -e LANG=C.utf8 postgres psql -U "$2" -d "${4:-dblab}"; fi ;;
  run)
    f="chapters/$3.$2.sql"; [ -f "$f" ] || { echo "$f 파일이 없어요"; exit 1; }
    load lab
    if grep -q dbbike "$f"; then load bike; fi
    if grep -q dbperf "$f"; then load perf; fi
    if grep -q dbdrill "$f"; then load drill; fi
    if [ "$2" = mysql ]; then my --table --force --verbose dblab < "$f" 2>&1
    else pg -a -d dblab < "$f" 2>&1; fi ;;
  maria)
    m=dbatoz-maria
    if ! docker inspect $m >/dev/null 2>&1; then
      docker run -d --name $m -e MARIADB_ROOT_PASSWORD=lab mariadb:11.4 > /dev/null
      until docker exec $m mariadb -uroot -plab -h127.0.0.1 -e 'SELECT 1' > /dev/null 2>&1; do sleep 1; done
      docker exec $m mariadb -uroot -plab -e 'CREATE DATABASE dbperf CHARACTER SET utf8mb4'
      docker exec -i $m mariadb -uroot -plab --default-character-set=utf8mb4 dbperf < sql/perf.mysql.sql > /dev/null
    fi
    docker start $m > /dev/null
    docker exec -it $m mariadb -uroot -plab --default-character-set=utf8mb4 dbperf ;;
  check)   python3 tools/drill.py "${@:2}" ;;
  java-lib)
    mkdir -p .lib; base=https://repo1.maven.org/maven2
    for f in com/mysql/mysql-connector-j/26.10.0/mysql-connector-j-26.10.0.jar org/postgresql/postgresql/42.7.15/postgresql-42.7.15.jar \
             com/zaxxer/HikariCP/7.1.0/HikariCP-7.1.0.jar org/slf4j/slf4j-api/2.0.20/slf4j-api-2.0.20.jar org/slf4j/slf4j-nop/2.0.20/slf4j-nop-2.0.20.jar; do
      [ -f ".lib/${f##*/}" ] || curl -fsSL -o ".lib/${f##*/}" "$base/$f"
    done; ls .lib ;;
  java)    LC_ALL=C.UTF-8 java -cp ".lib/*" "java/$2.java" "${@:3}" ;;
  down)    dc stop; docker stop dbatoz-maria > /dev/null 2>&1 || true ;;
  destroy) dc down -v; docker rm -fv dbatoz-maria > /dev/null 2>&1 || true ;;
  *)       sed -n '2,15p' "$(basename "$0")" ;;
esac
