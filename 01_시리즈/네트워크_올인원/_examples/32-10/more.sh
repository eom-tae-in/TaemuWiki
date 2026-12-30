# 32-10의 실습에서만 쓰는 이름들.  cd _examples/32-10 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../32-01/lib.sh"
again() { export "$@"; dc restart -t 1 outside; dc up -d station; ready; sleep 3; }        # again AI=ask     설정을 바꿔 대여소 서비스를 다시 켜요. 예측 서버의 밀린 줄도 비워요
look()  { me python3 /ex/32-10/look.py "$@"; }                     # look 200 10       1초에 200번씩 10초 대여소를 보고, 예상이 붙었는지 세요
