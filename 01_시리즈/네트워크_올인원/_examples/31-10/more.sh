# 31-10의 실습에서만 쓰는 이름들.  cd _examples/31-10 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../31-01/lib.sh"
A="$D31/../31-10"
dc()    { docker compose --progress quiet -f "$D31/compose.yaml" -f "$A/alert.yaml" "$@"; }
calls() { dc logs --no-log-prefix --since "${1:-60s}" page 2> /dev/null; }           # calls 60s     받은 알림을 봐요
# batch 40     밤에 도는 정리 작업처럼, 남는 CPU를 40초 동안 모두 써요. 앱이 쓸 때는 양보해요
batch() { docker run -d --rm --init --cpu-shares 2 python:3.13-alpine timeout "$1" sh -c 'for i in $(seq $(nproc)); do while :; do :; done & done; wait' > /dev/null; }
rang()  { q "max by (kind, alertname) (max_over_time(ALERTS{alertstate='firing'}[${1:-40s}]))" kind alertname | sed 's/^ *1 //; s/^symptom/증상/; s/^cause/원인/'; }     # rang 40s      그동안 울린 규칙
