# 30-38에서 쓰는 짧은 이름들.  30-24의 lib.sh를 읽은 뒤에 읽어요
sql()    { $DC --profile db exec -T db mariadb -uroot -ppractice -t lab "$@"; }                              # sql -e "select 1"
shop()   { withdb; [ $# = 0 ] || export DB_URL="$DB_URL?$1"; export V1=2; codes 30-24 app1; sql -e "delete from orders; insert into orders values (1, '바다', 3000, 'PAID'), (2, '하늘', 5000, 'PAID')" >/dev/null; }      # shop [JDBC 옵션]   DB와 앱을 켜요
forget() { (echo "begin; update orders set price = 3500 where id = 1;"; sleep "${1:-60}") | sql >/dev/null 2>&1 & sleep 1; }      # 운영자가 고치고 커밋을 잊은 채 창을 열어 둬요
oldest() { sql -e "select trx_mysql_thread_id as id, trx_state as state, timestampdiff(second, trx_started, now()) as sec, ifnull(trx_query, '(없음)') as query from information_schema.innodb_trx order by trx_started limit ${1:-3}"; }      # 가장 오래된 트랜잭션부터
culprit() { sql -N -e "select trx_mysql_thread_id from information_schema.innodb_trx where trx_query is null order by trx_started limit 1" | tr -dc 0-9; }      # 아무 일도 안 하면서 잠금을 쥔 가장 오래된 연결의 번호
end38()  { end30; unset DB_URL DB_USER DB_PASSWORD V1; }
