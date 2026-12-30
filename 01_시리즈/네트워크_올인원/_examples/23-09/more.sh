# 23-09부터 23-11까지 함께 쓰는 짧은 이름들. 23-01/lib.sh를 먼저 읽어요
# db_on [--설정 값]   MariaDB를 10.0.20.40에 켜고 표를 만들어요. 사용자 app, 비밀번호 pw, 데이터베이스 shop
db_on() { box db mariadb:11.8 -e MARIADB_ROOT_PASSWORD=pw -e MARIADB_DATABASE=shop -e MARIADB_USER=app -e MARIADB_PASSWORD=pw -- --bind-address=10.0.20.40 --skip-name-resolve "$@"
  until sql -e 'SELECT 1' >/dev/null 2>&1; do sleep 0.5; done; }
sql()   { docker exec -i net2301-db mariadb -h 10.0.20.40 -uroot -ppw shop "$@"; }                 # sql -e 'SHOW PROCESSLIST'
jd()    { app java $JO -Dorg.slf4j.simpleLogger.defaultLogLevel=off -cp '/ex/23-09/jd/target/classes:/ex/23-09/jd/target/lib/*' "lab.$1" "${@:2}"; } # jd Db   앱에서 자바 프로그램을 돌려요. JO=-D… jd …로 자바 옵션을 더해요
# mysql_on            견주려고 MySQL 8.4를 같은 컴퓨터의 3307번에 켜요
mysql_on() { box mysql mysql:8.4 -e MYSQL_ROOT_PASSWORD=pw -e MYSQL_DATABASE=shop -- --bind-address=10.0.20.40 --port=3307 --mysqlx=OFF
  until docker exec net2301-mysql mysql -h10.0.20.40 -P3307 -uroot -ppw shop -e 'SELECT 1' >/dev/null 2>&1; do sleep 0.5; done; }
