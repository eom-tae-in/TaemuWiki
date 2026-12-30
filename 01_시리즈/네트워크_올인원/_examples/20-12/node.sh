#!/bin/sh
# Docker가 붙인 주소를 떼고 공통 예시의 주소를 달아요. 사용: node.sh <이름>
put() { ip address flush dev "$1"; for a in $2; do ip address add "$a" dev "$1"; done; }
case "$1" in
  pc)   put eth0 192.168.0.10/24;                                     ip route add default via 192.168.0.1 ;;
  home) put eth0 192.168.0.1/24; put eth1 203.0.113.10/24;            ip route add default via 203.0.113.1; nft -f /w/home.nft ;;
  isp)  put eth0 203.0.113.1/24; put eth1 "198.51.100.1/25 192.0.2.1/24"; put eth2 198.51.100.129/25 ;;
  dns)  put eth0 192.0.2.53/24;                                       ip route add default via 192.0.2.1 ;;
  cdn)  put eth0 "198.51.100.20/25 198.51.100.21/25";                 ip route add default via 198.51.100.1 ;;
  lb)   put eth0 198.51.100.150/25; put eth1 10.0.0.50/16;            ip route add default via 198.51.100.129 ;;
  gw)   put eth0 10.0.10.30/16 ;;
  app)  put eth0 10.0.10.87/16 ;;
esac
exec sleep infinity
