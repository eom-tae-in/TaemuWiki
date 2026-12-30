# 25-06에서 더 쓰는 짧은 이름들.  cd _examples/25-06 && . ./more.sh && box
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../25-01/lib.sh"
# box [dockerd 옵션]    ufw가 깔린 상자를 켜고, 컨테이너 web(80)과 서버의 프로그램(9000)을 열어요. 회사 서버 192.0.2.80도 켜요
box() { docker image inspect netlab-d-ufw:1 > /dev/null 2>&1 || { docker image inspect netlab-d:1 > /dev/null 2>&1 || docker build -q -t netlab-d:1 "$S" > /dev/null; docker build -q -t netlab-d-ufw:1 "$S/../25-06" > /dev/null; }
  BOX=netlab-d-ufw:1 up "$@"; run web -p 80:8080; docker exec -d net2501 python3 -m http.server -b 0.0.0.0 9000
  guest ip addr add 192.0.2.77/32 dev lo; company 192.0.2.80; }
# wall                   ufw를 켜요. 들어오는 것은 22번만 허락해요
wall() { { server ufw default deny incoming; server ufw allow 22/tcp; server ufw --force enable; } > /dev/null; }
# visit 80 [주소]        바깥에서 서버의 포트를 불러요. 회사 사람은 203.0.113.10(기본), 모르는 사람은 192.0.2.77
visit() { local r; r=$(guest curl -s -o /dev/null -m 2 -w '%{http_code}' --interface "${2:-203.0.113.10}" "http://198.51.100.20:$1/"); case $? in 0) r="됨($r)";; 7) r="거절";; 28) r="시간 초과";; esac; echo "${2:-203.0.113.10} -> $1: $r"; }
# out                    컨테이너 web에서 바깥의 회사 서버를 불러요
out() { call web http://192.0.2.80/ 2 > /dev/null 2>&1 && echo "web -> 바깥: 됨" || echo "web -> 바깥: 시간 초과"; }
# rule ...               DOCKER-USER의 맨 앞에 규칙을 하나 넣어요.   rules 보기   unrule 모두 지우기
rule() { server iptables -I DOCKER-USER "$@"; }; rules() { server iptables -S DOCKER-USER; }; unrule() { server iptables -F DOCKER-USER; }
