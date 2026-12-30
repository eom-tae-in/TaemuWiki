# 32-07의 실습에서만 쓰는 이름들.  cd _examples/32-07 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../32-01/lib.sh"
again()   { export "$@"; dc up -d rental; ready; load 20 5 > /dev/null; }       # again PAY_WHEN=later    설정을 바꿔 대여 서비스를 다시 켜고 데워요
evening() { sql "UPDATE bikes SET state = 'READY'"; me python3 /ex/32-07/evening.py "$1" "$2"; }      # evening 22 20    1초에 22번씩 빌리고 반납해요. 5초에 결제가 1초 느려져요
fee()     { python3 "$D32/../32-07/fee.py" "$@"; }        # fee 40 60 61 83 140    몇 분에 얼마인지
owed()    { sql "SELECT state, count(*) AS n, sum(won) AS won FROM rentals WHERE state IN ('PAYING', 'PAID') GROUP BY state"; }     # 결제 중인 것과 끝난 것
