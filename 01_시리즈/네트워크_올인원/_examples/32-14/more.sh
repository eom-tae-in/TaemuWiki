# 32-14의 실습에서만 쓰는 이름들.  cd _examples/32-14 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../32-01/lib.sh"
states() { sql "SELECT state AS '대여의 상태', count(*) AS '수' FROM rentals GROUP BY state"; }
ask()    { me wget -qO- --post-data= http://rental:8080/rentals/reconcile; echo; }        # '결제 중'으로 남은 것을 결제 회사에 물어 맞춰요
