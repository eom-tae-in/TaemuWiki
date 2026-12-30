# 31-08의 실습에서만 쓰는 이름들.  cd _examples/31-08 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../31-01/lib.sh"
X="$D31/../31-08"
dc()    { docker compose --progress quiet -f "$D31/compose.yaml" -f "$X/logs.yaml" "$@"; }
recent() { for a in front rental pay; do dc logs --no-log-prefix --since "${1:-20s}" "$a" 2> /dev/null | sed "s/^/$a /"; done; }     # 세 곳의 로그를 이름표를 붙여 모아요
where() { recent "${1:-20s}" | me python3 /x/where.py; }             # where 20s        모든 빌리기의 시간을 네 조각으로 나눠요
story() { recent 5m | me python3 /x/where.py "$1"; }                 # story 추적번호   그 요청의 일을 시각 차례로 적어요
crawl() { me python3 /x/crawl.py "$@"; }                             # crawl 5 1.0      손님 5명이 본문을 1초에 걸쳐 보내요
shaky() { in_app rental iptables -A INPUT -p tcp --dport 8080 --syn -m statistic --mode nth --every "$1" --packet 0 -j DROP; }     # shaky 10    연결을 여는 첫 패킷을 열 개에 하나 버려요
calm()  { in_app rental iptables -F INPUT; slow pay 0; }
