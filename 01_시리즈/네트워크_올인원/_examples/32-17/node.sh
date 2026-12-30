#!/bin/sh
# Docker가 붙인 주소를 떼고 공통 예시의 주소를 달아요. 사용: node.sh <이름>
put() { ip address flush dev "$1"; for a in $2; do ip address add "$a" dev "$1"; done; }
# 쿠버네티스의 서비스가 하는 일: 서비스 주소로 가는 새 연결의 도착지를 Pod으로 바꿔요
service() { ip route replace 172.20.0.0/16 dev eth0; nft add table ip svc; nft 'add chain ip svc out { type nat hook output priority -100; }'; for s in "$@"; do nft add rule ip svc out ip daddr "${s%%=*}" tcp dport 80 dnat to "${s##*=}"; done; }
case "$1" in
  pc)   put eth0 192.168.0.10/24;                                     ip route add default via 192.168.0.1 ;;
  home) put eth0 192.168.0.1/24; put eth1 203.0.113.10/24;            ip route add default via 203.0.113.1; nft -f /home.nft ;;
  isp)  put eth0 203.0.113.1/24; put eth1 "198.51.100.1/25 192.0.2.1/24"; put eth2 198.51.100.129/25 ;;
  dns)  put eth0 192.0.2.53/24;                                       ip route add default via 192.0.2.1 ;;
  cdn)  put eth0 "198.51.100.20/25 198.51.100.21/25";                 ip route add default via 198.51.100.1 ;;
  lb)   put eth0 198.51.100.150/25; put eth1 10.0.0.50/16;            ip route add default via 198.51.100.129 ;;
  gw)      put eth0 10.0.10.60/16; service 172.20.15.8=10.0.10.87:8080 172.20.31.7=10.0.10.72:8080 ;;
  station) put eth0 10.0.10.87/16; service 172.20.44.6=10.0.10.98:8000 ;;
  user)    put eth0 10.0.10.72/16 ;;
  ai)      put eth0 10.0.10.98/16 ;;
  redis)   put eth0 10.0.20.30/16 ;;
  db)      put eth0 10.0.20.40/16 ;;
esac
exec sleep infinity
