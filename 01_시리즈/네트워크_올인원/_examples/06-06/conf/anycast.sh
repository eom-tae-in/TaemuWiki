#!/bin/sh
# 06-11: 다른 곳(AS 64500)도 같은 서비스 주소 198.51.100.0/24를 알려요. 주인이 허락한 정상 구성이라고 생각해요. other에서 실행해요.
ip addr add 198.51.100.10/24 dev svc0 2>/dev/null
vtysh -c 'conf t' -c 'router bgp 64500' -c 'address-family ipv4' -c 'network 198.51.100.0/24'
