#!/bin/bash
# gw와 pay 사이를 먼 길로 바꿔요
#   app ── gw ── isp 203.0.113.1 ──(road)── far 192.0.2.202 ── pay 198.51.100.77
set -e
ip -n gw link del pay
wire() { ip link add "$2" netns "$1" type veth peer name "$5" netns "$4"
  [ "$3" = - ] || ip -n "$1" addr add "$3" dev "$2"; [ "$6" = - ] || ip -n "$4" addr add "$6" dev "$5"
  ip -n "$1" link set "$2" up; ip -n "$4" link set "$5" up; }
for n in isp road far; do ip netns add $n; ip -n $n link set lo up; done
for n in isp far; do ip netns exec $n sysctl -qw net.ipv4.ip_forward=1; done
wire gw out0 203.0.113.10/24 isp eth0 203.0.113.1/24; wire isp up0 192.0.2.201/30 road near -; wire far eth0 192.0.2.202/30 road far -
wire far pay0 198.51.100.1/24 pay eth0 198.51.100.77/24
ip -n gw route add default via 203.0.113.1; ip -n isp route add default via 192.0.2.202; ip -n isp route add 10.0.0.0/16 via 203.0.113.10
ip -n far route add default via 192.0.2.201; ip -n pay route add default via 198.51.100.1
# 묶어 보내기와 검사 합 떠넘기기를 꺼서, 선 위의 패킷 하나하나를 그대로 보게 해요
for x in "app eth0" "gw app" "gw out0" "isp eth0" "isp up0" "far eth0" "far pay0" "pay eth0"; do set -- $x; ip netns exec $1 ethtool -K $2 tx off tso off gso off gro off >/dev/null 2>&1; done
# 혼잡 제어는 컴퓨터마다 기본값이 달라서 리눅스의 보통 값인 cubic으로 정해요
cc() { ip -n $1 route replace default via $2 congctl cubic; }; cc app 10.0.10.1; cc app2 10.0.11.1; cc pay 198.51.100.1
echo > /run/road; (ip netns exec road python3 -u /ex/30-16/road.py > /run/field/road.log 2>&1 &)
until ip netns exec app ping -c 1 -W 1 198.51.100.77 > /dev/null; do sleep 0.1; done
