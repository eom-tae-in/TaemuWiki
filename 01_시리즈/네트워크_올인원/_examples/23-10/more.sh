# 23-10에서만 쓰는 짧은 이름들. 23-01/lib.sh와 23-09/more.sh를 먼저 읽어요
sql2()  { docker exec -i net2301-replica mariadb -h 10.0.20.41 -uroot -ppw shop "$@"; }              # sql2 -e 'SHOW SLAVE STATUS\G'   복제본에서 바로
# pair_on              주 서버(db, 10.0.20.40)와 복제본(replica, 10.0.20.41)을 켜고 이어요
pair_on() { db_on --server-id=1 --log-bin --max-connections=1000
  box replica mariadb:11.8 -e MARIADB_ROOT_PASSWORD=pw -e MARIADB_DATABASE=shop -e MARIADB_USER=app -e MARIADB_PASSWORD=pw -- --bind-address=10.0.20.41 --skip-name-resolve --server-id=2 --read-only --log-bin --max-connections=1000
  until sql2 -e 'SELECT 1' >/dev/null 2>&1; do sleep 0.5; done
  sql2 -e "SET GLOBAL gtid_slave_pos='$(sql -Ne 'SELECT @@gtid_binlog_pos')'; CHANGE MASTER TO MASTER_HOST='10.0.20.40', MASTER_USER='root', MASTER_PASSWORD='pw', MASTER_USE_GTID=slave_pos; START SLAVE"; }
# proxy_on             ProxySQL을 10.0.20.42:3306에 켜요. 쓰기는 주 서버로, 거래 밖의 SELECT는 복제본으로 보내요
proxy_on() { box proxy proxysql/proxysql:3.0.9 -v "$L/../23-10/proxysql.cnf:/etc/proxysql.cnf:ro" --; until docker exec net2301-proxy mysql --skip-ssl -h10.0.20.42 -P3306 -uapp -ppw shop -e 'SELECT 1' >/dev/null 2>&1; do sleep 0.5; done; }
admin() { docker exec -i net2301-proxy mysql --skip-ssl -h127.0.0.1 -P6032 -uadmin -padmin -t -e "$*" 2>/dev/null; }     # admin 'SELECT … FROM stats_mysql_connection_pool'   프록시의 상태
# point db 10.0.20.41  앱 컴퓨터에서 이름이 가리키는 주소를 바꿔요(DNS가 바뀐 셈)
point() { app sh -c "sed 's/^[0-9.]*\(\s$1\)\$/$2\1/' /etc/hosts > /tmp/h; cat /tmp/h > /etc/hosts"; }
# turnover 6           6초 뒤에 주 서버를 바꿔요. 옛 주 서버는 읽기 전용이 되고, 1초 뒤 복제본이 주 서버가 되고, 이름 db가 그 주소를 가리켜요
turnover() { sql -e "CREATE OR REPLACE TABLE log(id INT AUTO_INCREMENT PRIMARY KEY, at DATETIME(3))"; sleep "$1"; sql -e "SET GLOBAL read_only=1"; sleep 1
  sql2 -e "STOP SLAVE; RESET SLAVE ALL; SET GLOBAL read_only=0"; point db 10.0.20.41; }
