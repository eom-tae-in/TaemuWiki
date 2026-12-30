# 32-05의 실습에서만 쓰는 이름들.  cd _examples/32-05 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../32-01/lib.sh"
crowd()  { me python3 /ex/32-05/crowd.py people "$1" "$2"; sql "SELECT count(*) AS '$2번을 타고 있다고 적힌 대여' FROM rentals WHERE bike = $2 AND state = 'RIDING'"; }     # crowd 50 7
twice()  { me python3 /ex/32-05/crowd.py twice "$1"; }      # twice 8    같은 번호표로 두 번, 새 번호표로 한 번
again()  { export "$@"; dc up -d rental; ready; sleep 1; }       # again CARELESS=true    설정을 바꿔 대여 서비스를 다시 켜요
lock()   { me python3 /ex/32-05/lock.py; }                  # 자물쇠가 열쇠를 확인하는 흉내
# old_db    요즘 MariaDB는 겹쳐 고치는 것을 스스로 막아요(11.6.2부터의 기본값). 그 보호를 꺼서 MySQL이나 예전 MariaDB처럼 만들어요
old_db() { dc exec -T db mariadb -uroot "-p$(docker logs net32-db-1 2>&1 | sed -n 's/.*GENERATED ROOT PASSWORD: //p')" -e "SET GLOBAL innodb_snapshot_isolation = OFF" && dc restart -t 1 rental && ready; }
