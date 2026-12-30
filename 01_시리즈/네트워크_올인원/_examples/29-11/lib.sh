# 29-11 실습에서 쓰는 짧은 이름들.  cd _examples/29-11 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
L29="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
# up    가게 서버를 상자 안에서 켜요. 모든 도구가 그 상자의 localhost:8080만 불러요(바깥으로는 안 나가요)
up() { docker image inspect netlab-load:1 >/dev/null 2>&1 || docker build -q -t netlab-load:1 "$L29" >/dev/null
  down; docker run -d --init --name loadlab -v "$L29/..:/ex:ro" -w /tmp netlab-load:1 java /ex/29-01/Shop.java >/dev/null
  until box curl -s -o /dev/null localhost:8080/stat 2>/dev/null; do sleep 0.3; done; }
down() { docker rm -f loadlab >/dev/null 2>&1; true; }
box()  { docker exec -i loadlab "$@"; }                                   # box 명령              상자 안에서 실행해요
shop() { box curl -s "localhost:8080/set?$1"; }                           # shop "workers=50&work=fixed:50"
stall() { (sleep "$1"; box curl -s "localhost:8080/stall?ms=$2") & }      # stall 5 2000          5초 뒤에 서버를 2초 멈춰요
k6()   { docker run --rm -i --network container:loadlab -v "$L29:/s:ro" grafana/k6:latest run --quiet "$@" 2>&1; }   # k6 -e RATE=200 /s/open.js
jm()   { box sh -c "rm -f /tmp/r.jtl; jmeter -n -t /ex/29-11/$1 -l /tmp/r.jtl -j /tmp/jm.log -Jjmeterengine.force.system.exit=true 2>/dev/null" | grep '^summary =' | tail -1; }   # jm open.jmx
pct()  { box sh -c "tail -n +2 /tmp/r.jtl | cut -d, -f2 | sort -n" | awk '{v[NR]=$1} END {print "JMeter " NR "개: P50 " v[int(NR*.5+.5)] ", P90 " v[int(NR*.9+.5)] ", P99 " v[int(NR*.99+.5)] "ms"}'; }   # 마지막 jm의 백분위수
