#!/bin/sh
# 06-08: 이 실습망 안에서, 남의 주소의 절반(/25)을 내 것이라고 알리는 "잘못된 설정"을 흉내 내요. other에서 실행해요.
# 쓰는 법: sh /conf/hijack.sh on|off
if [ "$1" = on ]; then
  ip addr add 198.51.100.10/25 dev svc0 2>/dev/null
  vtysh -c 'conf t' -c 'router bgp 64500' -c 'address-family ipv4' -c 'network 198.51.100.0/25'
else
  vtysh -c 'conf t' -c 'router bgp 64500' -c 'address-family ipv4' -c 'no network 198.51.100.0/25'
  ip addr del 198.51.100.10/25 dev svc0 2>/dev/null
fi
