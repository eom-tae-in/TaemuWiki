#!/bin/bash
# 공유기의 MAC을 바꾸고, 노트북의 ping이 얼마나 끊기는지 재요. 쓰는 법: bash moved.sh quiet|tell
L="ip netns exec laptop"; R="ip netns exec router"; new=00:00:5e:00:53:aa; old=00:00:5e:00:53:01
ip -n laptop neigh flush all; $L ping -c1 192.168.0.1 > /dev/null      # 방금 확인한 이웃에서 시작해요
$L ping -D -i 0.2 198.51.100.20 > /tmp/ping.txt & ping=$!
sleep 2; $R ip link set lan address $new
[ "$1" = tell ] && $R arping -q -c1 -U -I lan 192.168.0.1            # 새 주소를 모두에게 알려요(GARP)
for i in $(seq 0 60); do
  now=$(ip -n laptop neigh show 192.168.0.1 | awk '{print $5, $6}')
  [ "$now" = "$last" ] || echo "${i}초 $now"; last=$now
  case "$now" in *:aa*) break;; esac; sleep 1
done
sleep 1; pkill -INT -P $ping 2>/dev/null; kill -INT $ping 2>/dev/null; wait $ping
awk -F'[][ ]' '/icmp_seq/ { if (at && $2 - at > gap) gap = $2 - at; at = $2 } END { printf "답이 끊긴 가장 긴 시간 %.1f초\n", gap }' /tmp/ping.txt
$R ip link set lan address $old; $R arping -q -c1 -U -I lan 192.168.0.1
