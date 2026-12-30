# 31-11의 실습에서만 쓰는 이름들.  cd _examples/31-11 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../31-01/lib.sh"
V="$D31/../31-11"
marks() { me python3 - "$@" < "$V/marks.py"; }                   # marks 이름      최근 12초의 지표 여덟 개를 한 줄로
# squeeze 0.15    대여 앱이 쓸 CPU를 줄여요. squeeze만 치면 풀어요
squeeze() { docker update --cpus "${1:-$(docker info -f '{{.NCPU}}')}" net31-rental-1 > /dev/null; }
