# 31-03의 실습에서만 쓰는 이름들.  cd _examples/31-03 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../31-01/lib.sh"
Y="$D31/../31-03"
from_rental() { in_app pay sh -c "iptables -C INPUT -p tcp --dport 9 -j DROP 2> /dev/null || iptables -A INPUT -p tcp --dport 9 -j DROP";
                in_app rental timeout "$1" python3 -u - "$2" "$1" < "$Y/client.py"; }      # from_rental 30 fresh      대여 서버에서 30초 동안 그 방식으로 결제를 불러요
# states      대여 서버의 연결을 상태마다 세고, 1초에 새로 연 연결의 수를 적어요
states() { q 'node_tcp_connection_states{state=~"established|time_wait|close_wait|syn_sent"}' state; echo "$(q 'rate(node_netstat_Tcp_ActiveOpens[20s])' | tr -d ' ')번/초 새로 엶"; }
