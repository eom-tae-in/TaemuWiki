# 26-03에서 더 쓰는 짧은 이름들.  cd _examples/26-03 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../26-01/lib.sh"
near() { ip_of "$(pods 1 bikes | head -1)"; }     # near    정산과 같은 노드에 있는 대여 Pod의 주소
far()  { ip_of "$(pods 2 bikes | head -1)"; }     # far     다른 노드에 있는 대여 Pod의 주소
# wire 개수 명령...    명령을 돌리는 동안 노드 1의 진짜 카드(eth0)에서 Pod의 패킷이 어떤 모습으로 지나는지 떠요
wire() ( c=$1; shift; f=$(mktemp); node 1 timeout 4 tcpdump -U -l -nn -e -i eth0 -c "$c" 'udp port 8472 or net 10.42.0.0/16' 2> /dev/null > "$f" & p=$!; sleep 1; "$@" > /dev/null 2>&1; wait $p
  sed -E 's/^[0-9:.]+ //; s/ethertype IPv4 \(0x0800\), //; s/, flags \[I\] \(0x08\), overlay 0, instance / 번호 /; s/OTV/겉봉투/; s/, id [0-9]+//' "$f"; rm -f "$f" )
# speed 주소    정산 Pod의 자리에서 그 Pod의 자리로 2초 동안 보내서 초당 몇 기가비트인지 재요
speed() { local n=2 name; name=$(k get pods -o wide --no-headers | awk -v ip="$1" '$6 == ip {print $1}'); in_net "$name" iperf3 -s -1 -D; sleep 0.5; in_net pay iperf3 -c "$1" -t "$n" -f g | awk '/receiver/ {print "초당 " $7 "기가비트"}'; }
# shut / open    노드 2에서 겉봉투(UDP 8472)만 막고 다시 열어요
shut() { node 2 iptables -I INPUT -p udp --dport 8472 -j DROP; }
open() { node 2 iptables -D INPUT -p udp --dport 8472 -j DROP; }
# narrow / wide    노드 2로 가는 선이 1400바이트까지만 나르게 하고 되돌려요. 노드 1은 이 일을 몰라요
# (gso, tso를 끄는 까닭: 한 컴퓨터 안에서는 큰 덩어리를 안 나누고 건네서, 진짜 선처럼 조각이 하나씩 지나게 해요)
narrow() { node 1 ethtool -K eth0 gso off tso off; node 1 ethtool -K flannel.1 gso off tso off; node 2 ip link set eth0 mtu 1400; }
wide()   { node 2 ip link set eth0 mtu 1500; node 1 ethtool -K eth0 gso on tso on; node 1 ethtool -K flannel.1 gso on tso on; }
# take 크기    노드 2의 대여 Pod이 노드 1의 정산 Pod에서 그 크기의 파일을 3초 안에 받아 봐요
take() { in_net pay sh -c "mkdir -p /tmp/t; head -c $1 /dev/zero > /tmp/t/$1; ss -ltn | grep -q :9000 || { cd /tmp/t; nohup python3 -m http.server 9000 > /dev/null 2>&1 & sleep 1; }"
  in_net "$(pods 2 bikes | head -1)" curl -s -m 3 -o /dev/null -w '%{http_code}, 받은 바이트 %{size_download}\n' "http://$(ip_of pay):9000/$1"; }
# fits 크기 주소    정산 Pod에서 그 크기(IP 패킷)의 ping 하나가 다녀오는지 봐요
fits() { in_net pay ping -c 1 -W 1 -M do -s $(($1 - 28)) "$2" 2>&1 | awk -v n="$1" '/too long/ {print n ": 내 카드에서 거절", $NF; exit} / received/ {print n ": " ($4 ? "돼요" : "침묵")}'; }
