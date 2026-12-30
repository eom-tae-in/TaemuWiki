# 33-06 실습. VPN으로 망에 들어갈 때와, 중개소가 앱 하나만 열어 줄 때를 견줘요.  cd _examples/33-06 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch
E6="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"; KEY6=00112233445566778899aabbccddeeff01020304
up() { docker image inspect netlab-v:1 > /dev/null 2>&1 || docker build -q -t netlab-v:1 "$E6/../27-01" > /dev/null
  down; docker run -d --init --name net3306 --network none --cap-add NET_ADMIN --cap-add SYS_ADMIN --device /dev/net/tun --security-opt apparmor=unconfined \
    --security-opt seccomp=unconfined -v "$E6/..:/ex:ro" netlab-v:1 python3 /ex/33-06/places.py > /dev/null
  box bash -c 'for i in $(seq 60); do ip netns exec staff curl -s -m 1 -o /dev/null http://198.51.100.1:443/ && exit 0; sleep 0.2; done; exit 1' && echo "직원, 회사, 중개소가 켜졌어요"; }
box() { docker exec -i net3306 "$@"; }
on() { box ip netns exec "$@"; }
down() { docker rm -f net3306 > /dev/null 2>&1; }
off() { box pkill -f "$1"; sleep 0.5; }
# vpn office / vpn all    회사 것만 터널로, 또는 업무용 메일까지 모두 터널로
vpn() { local ways="10.0.10.0/24"; [ "$1" = all ] && ways="$ways 192.0.2.80/32"; off tunnel.py
  box sh -c "(echo 10.0.99.10/32; for w in $ways; do echo \$w; done) > /run/staff.ways; (echo 10.0.99.1/32; echo 10.0.99.10/32) > /run/hq.ways"
  docker exec -d net3306 ip netns exec staff python3 /ex/27-01/tunnel.py vpn 203.0.113.10 198.51.100.1 7 $KEY6 /run/staff.ways
  docker exec -d net3306 ip netns exec hq python3 /ex/27-01/tunnel.py vpn 198.51.100.1 203.0.113.10 7 $KEY6 /run/hq.ways; sleep 3; echo "VPN: $1"; }
# broker       VPN을 끄고 회사 안에서 연결기를 켠 뒤, 바깥에서 거는 새 연결을 모두 막아요
broker() { off tunnel.py; off office.py\ vpn; off "broker.py connector"; docker exec -d net3306 ip netns exec office python3 /ex/33-06/broker.py connector
  on hq nft -f /ex/33-06/closed.nft; sleep 1.5; echo "연결기를 켜고 들어오는 문을 모두 닫았어요"; }
look() { on "$1" python3 /ex/33-06/look.py "$2"; }                         # look staff office    직원의 노트북에서 회사 안의 문이 몇 개 열리나
badge() { box python3 /ex/33-06/broker.py badge "$@"; }                    # B=$(badge mina dev laptop-mina)
# visit http://10.0.10.20/  또는  visit wiki "$B" [edge-b]
visit() { local at=192.0.2.11; [ "${3:-}" = edge-b ] && at=192.0.2.12
  case $1 in http*) on staff curl -s -m 4 -w '%{http_code} %{time_total}초\n' "$1" ;; *) on staff curl -s -m 4 -w '%{http_code} %{time_total}초\n' -H "Host: $1.corp.example.com" -H "Authorization: ${2:-}" "http://$at/" ;; esac | paste -sd ' ' -; }
# work "$B" edge-a,edge-b   12초 동안 1초에 10번 위키를 열어요. 첫 중개소가 안 받으면 다음으로 가요
work() { on staff python3 /ex/33-06/work.py 12 "$1" "$2"; }
later() { (sleep "$1"; "${@:2}" > /dev/null 2>&1) & }
stop() { box sh -c "for c in \$(ip -n $1 -br link | grep -o '^to-[^@ ]*'); do ip -n $1 link set \$c down; done"; }       # stop edge-a    그 중개소를 멈춰요
start() { box sh -c "for c in \$(ip -n $1 -br link | grep -o '^to-[^@ ]*'); do ip -n $1 link set \$c up; done
  for r in staff:203.0.113.10 hq:198.51.100.1 saas:192.0.2.80; do ip -n $1 route replace \${r#*:}/32 dev to-\${r%%:*} src $([ "$1" = edge-a ] && echo 192.0.2.11 || echo 192.0.2.12) metric 50; done"; }
