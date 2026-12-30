# 24-10 실습에서 쓰는 이름들.  cd _examples/24-01 && . ./lib.sh && . ../24-10/more.sh && up
. "$T/../24-09/more.sh"                                              # host 명령, net_all, web c1
ipt()  { host iptables "$@"; }                                       # ipt -nvL INPUT      앱 서버의 규칙을 다뤄요
try()  { local r; r=$(on lb curl -sS -m 1 -o /dev/null -w '%{http_code} %{time_total}초' "http://10.0.10.87:$1/bikes/123" 2>&1); echo "$1: ${r//$'\n'/ | }"; }   # try 8080   로드밸런서에서 불러 봐요
rules() { ipt -nvL "$1" --line-numbers | tail -n +3 | awk '{printf "%s번 규칙 %s: 맞은 패킷 %s\n", $1, $4, $2}'; }        # rules INPUT   규칙마다 몇 개가 맞았는지
# hold    이어 둔 연결 하나로 0.5초마다 여섯 번 불러요.   held  그 결과
hold() { docker exec -d net2401 sh -c 'ip netns exec lb python3 /ex/24-10/keep.py > /tmp/keep 2>&1'; sleep 0.8; }
held() { sleep 3; town cat /tmp/keep; }
# trace 8080   그 포트로 온 SYN이 어느 규칙에서 끝나는지 따라가요
trace() { host nft "add table inet watch; add chain inet watch w { type filter hook prerouting priority -350; }; add rule inet watch w tcp dport $1 tcp flags syn meta nftrace set 1"
  docker exec -d net2401 sh -c 'nsenter --net=/run/netns/app timeout 1.5 nft monitor trace > /tmp/trace 2>&1'; sleep 0.4; try "$1" > /dev/null; sleep 1.2
  town grep -E 'rule|policy' /tmp/trace | grep -v 'inet watch' | cut -d' ' -f4-; host nft delete table inet watch; }
