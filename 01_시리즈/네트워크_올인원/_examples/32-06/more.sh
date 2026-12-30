# 32-06의 실습에서만 쓰는 이름들.  cd _examples/32-06 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../32-01/lib.sh"
towns()  { sql "UPDATE bikes SET state = 'READY'"; me python3 /ex/32-06/towns.py "$1" "$2"; }       # towns 22 40    1초에 22번 빌리기, 40초. 5초에 3번 도시가 멈춰요
again()  { export "$@"; dc up -d rental; ready; load 20 5 > /dev/null; }       # again FEIGN_READ=1000    설정을 바꿔 대여 서비스를 다시 켜고 데워요
