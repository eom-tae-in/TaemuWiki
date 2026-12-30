# 32-16의 실습에서만 쓰는 이름들.  cd _examples/32-16 && . ./more.sh && zones
D16="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"; export MORE32="$D16/zones.yaml"
. "$D16/../32-01/lib.sh"
APPS="gateway user station rental"                  # AZ 둘에 하나씩 두는 앱. 1번이 A, 2번이 C예요
root()  { dc exec -T "$1" mariadb -uroot -ppractice -Ne "$2"; }                          # root db2 'SELECT 1'
# zones     앱을 AZ마다 하나씩 켜고, C의 DB가 A의 DB를 따라 적게 해요
zones() { local a s=""; for a in $APPS; do s="$s --scale $a=2"; done
          certs; docker compose -p net32 down -v -t 1 --remove-orphans > /dev/null 2>&1; dc up -d db db2; until root db "SELECT 1 FROM bike.bikes LIMIT 1" > /dev/null 2>&1 && root db2 "SELECT 1 FROM bike.bikes LIMIT 1" > /dev/null 2>&1; do sleep 1; done; sleep 2
          root db "CREATE USER copy IDENTIFIED BY 'practice'; GRANT REPLICATION SLAVE ON *.* TO copy; SET GLOBAL rpl_semi_sync_master_timeout = 1000; SET GLOBAL rpl_semi_sync_master_enabled = ON"
          root db2 "SET GLOBAL gtid_slave_pos = '$(root db 'SELECT @@gtid_binlog_pos')'; CHANGE MASTER TO MASTER_HOST = 'db', MASTER_USER = 'copy', MASTER_PASSWORD = 'practice', MASTER_USE_GTID = slave_pos; START SLAVE"
          dc up -d $s; ready; echo "바로 따라 적는 대기 서버 $(root db "SELECT variable_value FROM information_schema.global_status WHERE variable_name = 'RPL_SEMI_SYNC_MASTER_CLIENTS'")대"; load 20 5 > /dev/null; }
# dark db rental-1 …     그 컨테이너들이 아무 말도 안 하게 해요. 전기가 나간 것과 같아요
dark()  { local c; for c in "$@"; do docker run --rm --network "container:net32-$c" --cap-add NET_ADMIN netlab-d:1 sh -c 'iptables -I INPUT -j DROP; iptables -I OUTPUT -j DROP' & done; wait; }
# switch     C의 DB를 주 서버로 올리고, db라는 이름이 그 주소를 가리키게 해요. RDS가 하는 일이에요
switch() { docker network disconnect net32_default net32-db-1; docker exec net32-db2-1 mariadb -uroot -ppractice -e "STOP SLAVE; SET GLOBAL read_only = OFF"
           docker network disconnect net32_default net32-db2-1; docker network connect --alias db net32_default net32-db2-1; echo "$(date +%T) C의 DB가 주 서버가 됐어요"; }
flow()  { me python3 /ex/32-16/flow.py "$@"; }                                           # flow 60    60초 동안 보고 빌리고 로그인하면서, 언제부터 언제까지 안 됐는지 재요
# kept      '빌렸어요'를 본 손님의 대여가 C의 DB에 모두 있는지 하나씩 맞춰 봐요
kept()  { root db2 "SELECT k FROM bike.rentals" | sort > /tmp/have16; echo "그 가운데 C의 DB에 없는 것 $(me sort /tmp/seen | comm -23 - /tmp/have16 | wc -l | tr -d ' ')"; }
# outage    A의 앱과 DB를 10초에 끄고 40초에 DB를 C로 옮겨요. 90초 동안 재요
outage() { ( sleep 10; dark db-1 gateway-1 user-1 station-1 rental-1; echo "$(date +%T) A가 꺼졌어요"; sleep 30; switch ) & flow 90; wait; kept; }
