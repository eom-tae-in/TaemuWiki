#!/bin/sh
# 사용: hold.sh <목적지 IP> <개수> [유지할 초]   TCP 연결을 한꺼번에 열고 붙잡고 있어요. 몇 개가 열렸는지 세요.
ip=$1; n=$2; sec=${3:-6}
for i in $(seq "$n"); do (sleep "$sec" | timeout "$sec" socat - "TCP4:$ip:7000,connect-timeout=2" 2>/dev/null) & done
sleep 3
echo "$ip: 요청 $n, 성공 $(ss -Htn state established "dst $ip and dport = :7000" | wc -l)"
wait
