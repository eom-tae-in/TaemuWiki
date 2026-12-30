# 31-07의 실습에서만 쓰는 이름들.  cd _examples/31-07 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../31-01/lib.sh"
Y="$D31/../31-07"
dc() { docker compose --progress quiet -f "$D31/compose.yaml" -f "$Y/gather.yaml" "$@"; }
ride()  { me python3 - "$@" < "$Y/ride.py"; }        # ride 1000        1,000번 빌려요. 100번에 한 번(7번 자전거)은 느려요
kept()  { me python3 - "$@" < "$Y/kept.py"; }        # kept             Jaeger에 남은 추적 수와 그 가운데 느린 것
last()  { docker logs --since 60s net31-front-1 2> /dev/null | grep rentals | tail -n 1 | sed -E 's/.*"trace":"([^"]*)".*/\1/'; }      # last      가장 최근에 빌린 요청의 추적 번호
agent() { dc() { docker compose --progress quiet -f "$D31/compose.yaml" -f "$Y/gather.yaml" -f "$Y/agent.yaml" "$@"; }; up; }           # 스프링의 추적을 끄고 자바 에이전트로 다시 켜요
