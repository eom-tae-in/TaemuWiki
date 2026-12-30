#!/bin/bash
# 상자 하나 안에 컴퓨터 여덟 대를 만들어 공통 예시(00-03)의 주소 그대로 이어요
#   laptop 192.168.0.10 ┐
#   phone  192.168.0.11 ┴ router(공유기) 192.168.0.1 | 203.0.113.10 ── isp 203.0.113.1 ─┬─ dns 192.0.2.53
#                                                                                       └─(5ms)─ cloud ── lb 198.51.100.20 | 10.0.0.50 ── app 10.0.10.87
set -e
mount -o remount,rw /proc/sys      # 컴퓨터마다의 네트워크 설정(net.*)을 바꾸려고 써도 되게 해요
wire() { # wire 이름1 카드1 주소1 이름2 카드2 주소2      두 컴퓨터를 선 하나로 이어요
  ip link add "$2" netns "$1" type veth peer name "$5" netns "$4"
  [ "$3" = - ] || ip -n "$1" addr add "$3" dev "$2"; [ "$6" = - ] || ip -n "$4" addr add "$6" dev "$5"
  ip -n "$1" link set "$2" up; ip -n "$4" link set "$5" up; }
mac()  { ip -n "$1" link set "$2" address "00:00:5e:00:53:$3"; }

for n in laptop phone router isp sea dns cloud lb app; do ip netns add $n; ip -n $n link set lo up; mkdir -p /etc/netns/$n; echo "nameserver 192.0.2.53" > /etc/netns/$n/resolv.conf; done
for n in laptop phone dns app; do ip netns exec $n sysctl -qw net.ipv4.ip_forward=0; done; for n in router isp cloud lb; do ip netns exec $n sysctl -qw net.ipv4.ip_forward=1; done
# 공유기의 스위치가 옮기기만 하는 프레임은 주소 변환을 거치지 않게 해요(Docker가 켜 둔 br_netfilter 때문에 필요해요)
ip netns exec router sysctl -qw net.bridge.bridge-nf-call-iptables=0 2>/dev/null || true

# 집: 공유기 안의 스위치(lan)에 노트북과 휴대전화가 붙어요
ip -n router link add lan type bridge; ip -n router addr add 192.168.0.1/24 dev lan
wire laptop eth0 192.168.0.10/24 router port1 -; wire phone eth0 192.168.0.11/24 router port2 -
ip -n router link set port1 master lan; ip -n router link set port2 master lan; mac router lan 01; ip -n router link set lan up; mac laptop eth0 10; mac phone eth0 11
for n in laptop phone; do ip -n $n route add default via 192.168.0.1; done
# 공유기의 바깥쪽과 사업자
wire router wan 203.0.113.10/24 isp home0 203.0.113.1/24; mac router wan 02; ip -n router route add default via 203.0.113.1
ip netns exec router nft -f - <<'R'
table ip nat {
  chain out { type nat hook postrouting priority 100; oifname "wan" masquerade; }
}
R
wire dns eth0 192.0.2.53/24 isp dns0 192.0.2.1/24; ip -n dns route add default via 192.0.2.1
# 사업자와 클라우드 사이의 긴 선. sea가 양쪽으로 5ms씩 늦춰요
wire isp up0 192.0.2.201/30 sea west -; wire cloud edge0 192.0.2.202/30 sea east -
for x in "isp up0" "cloud edge0"; do set -- $x; ip netns exec $1 ethtool -K $2 tx off tso off gso off gro off >/dev/null 2>&1; done
ip -n isp route add default via 192.0.2.202; ip -n cloud route add default via 192.0.2.201
# 클라우드
wire lb eth0 198.51.100.20/24 cloud lb0 198.51.100.1/24; ip -n lb route add default via 198.51.100.1
wire app eth0 10.0.10.87/16 lb eth1 10.0.0.50/16; ip -n app route add default via 10.0.0.50
serve.sh
