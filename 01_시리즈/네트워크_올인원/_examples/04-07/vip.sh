#!/bin/bash
# 대표 주소(VIP) 172.28.20.100을 b에서 c로 옮기고 a가 언제 알아채는지 재요.
# 먼저 04-05/lan.sh를 실행해야 해요.
# 사용: vip.sh silent (알리지 않음, 약 50초)  또는  vip.sh notify (알림, 약 5초)
VIP=172.28.20.100
in_ns() { ip netns exec "$@"; }

# 처음 상태로: VIP는 b에
ip -n c addr del $VIP/24 dev eth0 2>/dev/null
ip -n c link set eth0 address 00:00:5e:00:53:0c
ip -n b addr replace $VIP/24 dev eth0
in_ns c sh -c 'echo 0 > /proc/sys/net/ipv4/conf/eth0/arp_notify'
ip -n a neigh flush all
in_ns a ping -c 1 $VIP > /dev/null
echo "옮기기 전: $(ip -n a neigh show $VIP)"

if [ "$1" = notify ]; then COUNT=20; GAP=0.2; else COUNT=100; GAP=0.5; fi
in_ns a ping -c $COUNT -i $GAP -W 1 $VIP > /tmp/ping.txt &
sleep 1

ip -n b addr del $VIP/24 dev eth0
ip -n c addr add $VIP/24 dev eth0
if [ "$1" = notify ]; then
  # 주소가 바뀌면 커널이 Gratuitous ARP를 보내게 하고, 새 MAC 주소를 줘요
  in_ns c sh -c 'echo 1 > /proc/sys/net/ipv4/conf/eth0/arp_notify'
  ip -n c link set eth0 address 00:00:5e:00:53:1c
fi

START=$(date +%s)
while [ -n "$(jobs -r)" ]; do
  LINE=$(ip -n a neigh show $VIP)
  [ "$LINE" != "$LAST" ] && echo "$(( $(date +%s) - START ))초: $LINE"
  LAST=$LINE; sleep 0.2
done
tail -2 /tmp/ping.txt | head -1
